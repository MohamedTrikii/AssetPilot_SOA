# Événements métier (RabbitMQ)

Les services publient leurs événements métier sur RabbitMQ. Ceux qui en ont besoin les consomment sans appel synchrone : le **Notification Service** prévient les employés et le service IT, et l'**Asset Service** apprend la fin d'une maintenance (US-042).

Les événements sont **activés dans Docker Compose** (`EVENTS_ENABLED=true`) et **désactivés par défaut** en local et dans les tests, où aucun broker n'est nécessaire.

## Topologie

```
                              exchange topic « assetpilot.events » (durable)
 maintenance-service ──maintenance.*──┐
                                      ├──► maintenance.#, asset.#  ──► notification-service.events ──► notification-service
                                      ├──► #  (tous les événements)  ──► audit-service.events ──► audit-service (US-076)
                                      ├──► asset.#, maintenance.#, license.#  ──► reporting-service.events ──► reporting-service (US-077)
 asset-service ───────asset.*─────────┘
                                      └──► maintenance.intervention.completed
                                           maintenance.intervention.cancelled ──► asset-service.maintenance-events ──► asset-service
                                      └──► maintenance.request.created ──► maintenance-service.escalation.wait (TTL, sans consommateur)
                                               message expiré ──► maintenance-service.escalation.due ──► maintenance-service (US-071)

 Message rejeté (illisible, incomplet, ou en échec après 3 tentatives) :
   ──► exchange direct « assetpilot.events.dlx » ──► <file>.dlq   (notification-service.events.dlq, audit-service.events.dlq, reporting-service.events.dlq, asset-service.maintenance-events.dlq)
```

- Chaque consommateur déclare **sa** file et ses liaisons au démarrage ; l'exchange est déclaré par tous (déclaration idempotente).
- Files et messages sont **persistants** : si un consommateur est arrêté, ses messages l'attendent dans sa file et sont livrés à son redémarrage.
- Un message illisible ou incomplet part directement dans la DLQ. Une erreur technique (base indisponible…) est retentée 3 fois (1 s puis 2 s) avant la DLQ.
- La publication a lieu **après le commit** : un consommateur ne reçoit jamais un état annulé. Si RabbitMQ est indisponible au moment de publier, l'opération métier reste validée et l'échec est journalisé (`Événement … non publié`).

## Enveloppe commune

Corps JSON (`content-type: application/json`) ; la routing key est égale à `type`.

```json
{
  "eventId": "6f1c2a0e-4b7d-4a55-9d1e-2f3b8c9a7e10",
  "type": "maintenance.intervention.completed",
  "source": "maintenance-service",
  "occurredAt": "2026-12-15T10:42:07.512Z",
  "data": { "...": "..." }
}
```

| Champ | Rôle |
|---|---|
| `eventId` | UUID unique ; les consommateurs ignorent un `eventId` déjà traité (redélivrance). Repris dans la propriété AMQP `message_id`. |
| `type` | Type de l'événement, utilisé comme routing key. Repris dans la propriété AMQP `type`. |
| `source` | Service émetteur. |
| `occurredAt` | Date UTC (ISO 8601) de l'événement. |
| `data` | Contenu propre au type (ci-dessous). `assetId` désigne toujours l'**assetTag** de l'équipement. |

Règle d'évolution : on peut **ajouter** des champs dans `data` (les consommateurs ignorent les champs inconnus) ; renommer ou supprimer un champ demande un nouveau type d'événement.

## Catalogue

| Type | Émetteur | `data` | Consommateurs |
|---|---|---|---|
| `maintenance.request.created` | maintenance-service | `maintenanceRequestId`, `assetId`, `description`, `requestedBy` (`employee:<id>`, si un employé l'a déclarée) | notification, escalade (US-071), audit, reporting |
| `maintenance.intervention.scheduled` | maintenance-service | `interventionId`, `maintenanceRequestId`, `assetId`, `scheduledAt` | notification, audit, reporting |
| `maintenance.intervention.status-changed` | maintenance-service | `interventionId`, `maintenanceRequestId`, `assetId`, `previousStatus`, `status` (ex. `IN_PROGRESS`) | notification, audit, reporting |
| `maintenance.intervention.completed` | maintenance-service | idem, `status` = `COMPLETED` | notification, **asset**, audit, reporting |
| `maintenance.intervention.cancelled` | maintenance-service | idem, `status` = `CANCELLED` | notification, **asset**, audit, reporting |
| `maintenance.request.escalated` | maintenance-service (US-071) | `maintenanceRequestId`, `assetId`, `description`, `createdAt`, `waitedMinutes`, `delayMinutes` | notification, audit, reporting |
| `asset.equipment.assigned` | asset-service | `assignmentId`, `equipmentId`, `assetId`, `equipmentName`, `employeeId`, `employeeName` | notification, audit, reporting |
| `asset.equipment.returned` | asset-service | idem | notification, audit, reporting |
| `asset.warranty.renewed` | asset-service | `assetId`, `equipmentId`, `equipmentName`, `contractNumber`, `provider`, `startDate`, `endDate`, `coverageType` | notification, audit, reporting |
| `asset.warranty.expiring` | asset-service (tâche planifiée, US-072) | `assetId`, `equipmentId`, `equipmentName`, `warrantyId`, `contractNumber`, `provider`, `coverageType`, `endDate`, `daysLeft` | notification, audit, reporting |

## Qui est notifié

| Événement | Service IT (`it-service`) | Employé (`employee:<id>`) |
|---|---|---|
| Demande de maintenance créée | ✔ | détenteur de l'équipement |
| Intervention planifiée | ✔ | détenteur |
| Intervention en cours / autre statut | — | détenteur |
| Intervention terminée ou annulée | ✔ | détenteur |
| Équipement affecté | — | l'employé affecté |
| Équipement rendu | ✔ | l'employé qui l'a rendu |
| Garantie renouvelée | ✔ | détenteur |
| Garantie bientôt expirée | ✔ | détenteur |
| Demande non prise en charge (escalade) | ✔ (agents IT et administrateur) | — |

### Escalade des demandes non prises en charge (US-071)

- **Message différé.** La file `maintenance-service.escalation.wait` reçoit une copie de chaque `maintenance.request.created`. Elle n'a pas de consommateur et son TTL vaut le délai d'escalade (`ESCALATION_DELAY`, 30 min par défaut). À l'expiration, RabbitMQ envoie le message (dead-letter) vers `maintenance-service.escalation.due`, consommée par le Maintenance Service.
- **Vérification.** La demande est escaladée seulement si elle est toujours `OPEN`, si aucune intervention n'a été planifiée entre-temps (même annulée depuis) et si elle n'a pas déjà été escaladée (colonne `escalated_at`). Le service publie alors `maintenance.request.escalated` via l'outbox. Un message livré deux fois ne produit qu'une escalade.
- **Notification.** Le service IT est prévenu : dans l'application, la boîte `it-service` est lue par les agents IT et par l'administrateur ; il reçoit aussi un email (US-072).
- **Changer le délai.** Le TTL est un argument de la file. Sur un broker existant, supprimer d'abord `maintenance-service.escalation.wait` dans la console RabbitMQ, sinon RabbitMQ refuse la nouvelle déclaration. Pour la démo : `ESCALATION_DELAY=1m` dans `.env`.

### Alerte d'expiration de garantie et emails (US-072)

- **Détection.** Chaque jour à 8 h (`assetpilot.warranty-alerts.cron`), l'Asset Service appelle l'opération SOAP `ListExpiringWarranties` (fenêtre `assetpilot.warranty-alerts.days`, 30 jours par défaut). Il publie `asset.warranty.expiring` pour chaque garantie `ACTIVE` qui n'a pas encore expiré. La table `warranty_alert` garantit **une seule alerte par garantie et par date de fin** : relancer la tâche ne renvoie rien, mais une garantie renouvelée pourra être signalée à nouveau. Pour la démo : `POST /api/v1/equipments/warranty-expiring/alerts` (IT ou admin) lance la tâche tout de suite.
- **Canaux.** Chaque destinataire choisit ses canaux : application (cloche) et/ou email, via `GET` / `PUT /api/v1/notifications/preferences` (gRPC `GetPreferences` / `UpdatePreferences`). Par défaut, tout le monde reçoit les notifications dans l'application. L'email est activé seulement pour le service IT, vers `MAIL_IT_SERVICE_ADDRESS`. Sans adresse précisée, un employé reçoit les emails sur l'adresse de sa fiche.
- **Email.** Le Notification Service envoie la copie après le commit (pas de doublon si le message est rejoué). Un échec SMTP est journalisé mais ne bloque pas la notification. En Docker Compose, les emails partent vers **MailHog** : http://localhost:8025.

Le Notification Service connaît le détenteur de chaque équipement grâce aux événements `asset.equipment.assigned` et `returned` (table `asset_holders`). Il n'interroge donc pas l'Asset Service. Les affectations du jeu de démonstration produisent ces événements au premier démarrage.

## Observer et démontrer

- Console RabbitMQ : http://localhost:15672 (`guest` / `guest`, modifiable dans `.env`) ; onglet *Queues* pour les files, les messages en attente et les DLQ.
- Métriques du broker dans Prometheus : job `rabbitmq` (port 15692).
- **Démonstration de résilience** :
  ```bash
  docker compose stop notification-service
  # déclarer une panne, changer le statut d'une intervention… : les messages s'accumulent
  docker compose exec rabbitmq rabbitmqctl list_queues name messages
  docker compose start notification-service
  # la file se vide, les notifications sont créées (aucune n'est perdue ni dupliquée)
  ```
