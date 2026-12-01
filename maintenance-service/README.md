# AssetPilot — Maintenance Service (gRPC)

Microservice d'AssetPilot chargé de la maintenance du parc informatique :

1. les **demandes de maintenance** des équipements (déclarations de panne) ;
2. la **planification des interventions** et le **suivi de leur statut**, y compris en temps réel ;
3. l'**escalade** des demandes que personne ne prend en charge (US-071).

Il ne parle qu'en **gRPC / Protocol Buffers**. Son client principal est l'Asset Service, qui crée et planifie les interventions après avoir vérifié la garantie auprès du Warranty Service (SOAP). Chaque changement est aussi publié sur **RabbitMQ** pour le Notification Service et l'Asset Service.

Responsable : Mohamed Triki

| Port | Rôle |
|---|---|
| 9090 | gRPC (réflexion activée pour grpcurl / Postman) |
| 8084 | HTTP d'administration : `/actuator/health`, `/actuator/prometheus` |

## Contrat gRPC

Fichier : [`src/main/proto/assetpilot/maintenance/v1/maintenance.proto`](src/main/proto/assetpilot/maintenance/v1/maintenance.proto) — package `assetpilot.maintenance.v1`. L'Asset Service en embarque une copie identique pour générer son client : toute modification doit être reportée dans `asset-service/src/main/proto`.

| RPC | Type | Rôle |
|---|---|---|
| `CreateMaintenanceRequest` | unaire | crée une demande pour un équipement ; `requested_by` facultatif (`employee:<id>`, portail employé) |
| `ScheduleIntervention` | unaire | planifie une intervention (date future) pour une demande ouverte |
| `GetIntervention` | unaire | consulte une intervention |
| `UpdateInterventionStatus` | unaire | fait évoluer le statut d'une intervention (transitions contrôlées) |
| `TrackInterventionStatus` | server streaming | statut courant, puis chaque changement ; le flux se termine à `COMPLETED` ou `CANCELLED` |
| `ListMaintenanceRequests` | unaire | demandes déclarées par un employé ou portant sur ses équipements, avec leur dernière intervention (US-070) |

Statuts :

- `MaintenanceRequestStatus` : `OPEN` → `SCHEDULED` → `RESOLVED`, ou `CANCELLED`. Une intervention annulée rouvre la demande (`OPEN`) pour qu'elle soit replanifiée.
- `InterventionStatus` : `SCHEDULED` → `IN_PROGRESS` → `COMPLETED`, ou `CANCELLED` depuis `SCHEDULED` / `IN_PROGRESS`.

Erreurs gRPC : `INVALID_ARGUMENT` (champ manquant ou mal formé, date passée, `limit` hors bornes), `NOT_FOUND` (demande ou intervention inconnue), `FAILED_PRECONDITION` (transition interdite, demande non ouverte). L'Asset Service les traduit en 400, 404 et 409. Les clients fixent un deadline (3 s pour l'Asset Service).

Règles d'évolution : ne jamais réutiliser ni renuméroter un numéro de champ, déclarer `reserved` un champ supprimé, créer un package `v2` en cas de rupture. Les ajouts de US-070 (`requested_by`, `ListMaintenanceRequests`) n'ajoutent que de nouveaux numéros : les anciens clients continuent de fonctionner.

```bash
grpcurl -plaintext localhost:9090 list
grpcurl -plaintext -d '{"asset_id":"AST-001","description":"Écran qui clignote"}' \
  localhost:9090 assetpilot.maintenance.v1.MaintenanceService/CreateMaintenanceRequest
grpcurl -plaintext -d '{"maintenance_request_id":"<id>","scheduled_at":"2026-12-20T08:30:00Z"}' \
  localhost:9090 assetpilot.maintenance.v1.MaintenanceService/ScheduleIntervention
grpcurl -plaintext -d '{"intervention_id":"<id>"}' \
  localhost:9090 assetpilot.maintenance.v1.MaintenanceService/TrackInterventionStatus
grpcurl -plaintext -d '{"intervention_id":"<id>","status":"INTERVENTION_STATUS_IN_PROGRESS"}' \
  localhost:9090 assetpilot.maintenance.v1.MaintenanceService/UpdateInterventionStatus
grpcurl -plaintext -d '{"requested_by":"employee:1","asset_ids":["AST-001"]}' \
  localhost:9090 assetpilot.maintenance.v1.MaintenanceService/ListMaintenanceRequests
```

## Événements RabbitMQ

Publiés sur l'exchange topic `assetpilot.events` (catalogue : [docs/events](../docs/events/README.md)) :

| Routing key | Quand |
|---|---|
| `maintenance.request.created` | demande créée (`requestedBy` si un employé l'a déclarée) |
| `maintenance.intervention.scheduled` | intervention planifiée |
| `maintenance.intervention.status-changed` | intervention passée à `IN_PROGRESS` |
| `maintenance.intervention.completed` / `cancelled` | fin d'intervention, consommée aussi par l'Asset Service (l'équipement sort de maintenance) |
| `maintenance.request.escalated` | demande restée sans prise en charge (US-071) |

- **Outbox transactionnelle (US-075).** L'événement est écrit dans la table `outbox_event`, dans la même transaction que la donnée métier. `OutboxRelay` le publie ensuite toutes les secondes, avec confirmation du broker. Si RabbitMQ est indisponible, rien n'est perdu : la publication reprend dès son retour.
- **Escalade (US-071).** La file `maintenance-service.escalation.wait` reçoit une copie de chaque `maintenance.request.created`, sans consommateur, avec un TTL égal à `ESCALATION_DELAY`. À l'expiration, le message arrive dans `maintenance-service.escalation.due`. Le service escalade alors la demande seulement si elle est toujours `OPEN`, qu'aucune intervention n'a été planifiée (même annulée depuis) et qu'elle n'a pas déjà été escaladée (`escalated_at`). Pour changer le délai sur un broker existant, supprimer d'abord la file d'attente : RabbitMQ refuse de redéclarer une file avec un autre TTL.

## Structure

| Package | Rôle |
|---|---|
| `grpc` | implémentation du service gRPC, conversion proto ↔ modèle (`ProtoMapper`), erreurs → statuts gRPC (`GrpcExceptionAdvice`), métriques et traces |
| `service` | règles métier (`MaintenanceBusinessService`), lecture pour le portail (`MaintenanceQueryService`), escalade (`EscalationService`), diffusion des changements de statut au flux (`InterventionStatusPublisher`) |
| `model` | entités JPA et énumérations métier, indépendantes de protobuf (`InterventionStatus` porte les transitions autorisées) |
| `repository` | Spring Data JPA |
| `events` | événements, outbox et relais RabbitMQ, topologie de l'escalade |
| `proto.v1` | **classes générées** depuis le `.proto` (dans `target/`, ne jamais modifier) |

Base de données : PostgreSQL `maintenancedb` en Docker, H2 en mémoire en local et en test. Schéma versionné par Flyway :

| Migration | Contenu |
|---|---|
| `V1__init_schema.sql` | demandes et interventions |
| `V2__create_outbox_event.sql` | outbox des événements |
| `V3__request_escalation.sql` | date d'escalade |
| `V4__request_requested_by.sql` | auteur de la demande |

## Configuration

| Variable | Défaut | Rôle |
|---|---|---|
| `GRPC_PORT`, `SERVER_PORT` | `9090`, `8084` | ports |
| `MAINTENANCE_DB_URL`, `_USERNAME`, `_PASSWORD` | H2 en mémoire | base de données |
| `EVENTS_ENABLED` | `false` | publication RabbitMQ et escalade (`true` dans Docker Compose) |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | `localhost`, `5672`, `guest` | broker |
| `ESCALATION_ENABLED`, `ESCALATION_DELAY` | `true`, `30m` | escalade des demandes non prises en charge |
| `MANAGEMENT_OTLP_TRACING_ENDPOINT` | — | envoi des traces à Jaeger (Docker Compose) |

## Build et tests

```bash
mvn clean verify
```

Le code est compilé avec `--release 17` (JDK 17 à 21). Le `.proto` est compilé à chaque build par `protobuf-maven-plugin` : messages dans `target/generated-sources/protobuf/java`, stubs gRPC dans `target/generated-sources/protobuf/grpc-java`. Le binaire `protoc` adapté à l'OS est téléchargé automatiquement.

| Test | Ce qu'il vérifie |
|---|---|
| `MaintenanceGrpcIntegrationTest` | RPC unaires et streaming en in-process, statuts d'erreur, deadline |
| `InterventionStatusTest` | transitions de statut autorisées et interdites |
| `MaintenanceEventsTest` | un événement par changement, routing key et contenu |
| `EscalationServiceTest` | escalade unique d'une demande ouverte ; pas d'escalade si planifiée, annulée puis rouverte, ou inconnue |
| `EscalationTopologyTest` | file à TTL, dead-letter vers la file d'échéance, listener enregistré |
| `MaintenanceQueryServiceTest` | tickets d'un employé, dernière intervention, validation des critères |
