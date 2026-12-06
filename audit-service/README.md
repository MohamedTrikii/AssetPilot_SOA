# Audit Service (Event Sourcing, gRPC, SOAP signé)

Journal d'audit infalsifiable d'AssetPilot (US-076) : qui a fait quoi, quand, sur quel équipement. Chaque événement métier est conservé pour toujours, dans l'ordre, et toute modification après coup est détectable.

Responsable : Mohamed Triki

- **Entrée asynchrone** : consomme **tous** les événements de l'exchange RabbitMQ `assetpilot.events` (file `audit-service.events`, clé `#`). Un événement reçu deux fois (même `eventId`) n'est journalisé qu'une fois. Contrat des événements : [docs/events/README.md](../docs/events/README.md).
- **Event Store** : table PostgreSQL `audit_events` en ajout seul. Un trigger refuse `UPDATE`, `DELETE` et `TRUNCATE`, quel que soit le client (le service, psql, un outil d'administration).
- **Chaîne de hachage** : chaque entrée contient le SHA-256 de l'entrée précédente. Modifier, supprimer ou insérer une entrée casse la chaîne ; `VerifyChain` indique la première entrée touchée.
- **Sortie gRPC** : recherche, replay en streaming (pour reconstruire des projections, US-077) et vérification ([`audit.proto`](src/main/proto/assetpilot/audit/v1/audit.proto)).
- **Sortie SOAP** : export d'une période pour un auditeur externe, **réponse signée WS-Security** ([`audit.xsd`](src/main/resources/xsd/audit.xsd), WSDL `/ws/audit.wsdl`).
- **Base propre** : PostgreSQL `auditdb` en Docker, H2 en mémoire en local et en test (même trigger, écrit en Java pour H2).

| Port | Rôle |
|---|---|
| 9093 | gRPC (réflexion activée pour grpcurl / Postman) |
| 8086 | SOAP (`/ws`, WSDL `/ws/audit.wsdl`) et Actuator (`/actuator/health`, `/actuator/prometheus`) |

## Une entrée du journal

| Champ | Contenu |
|---|---|
| `sequence` | position dans la chaîne : 1, 2, 3… sans trou |
| `event_id`, `type`, `source` | enveloppe de l'événement d'origine |
| `actor` | qui a agi : `actor`, `requestedBy`, `performedBy`, `technician` ou `employeeId` des données, sinon vide |
| `subject` | équipement concerné (`assetId`), sinon vide |
| `occurred_at` / `recorded_at` | date de l'action / date d'enregistrement dans le journal (UTC, microsecondes) |
| `payload` | données de l'événement, JSON aux clés triées |
| `previous_hash` | hash de l'entrée précédente (64 zéros pour la première) |
| `hash` | SHA-256 de tous les champs ci-dessus |

Calcul du hash ([`HashChain`](src/main/java/com/assetpilot/audit/store/HashChain.java)) : les champs dans l'ordre du tableau, chacun écrit `longueur:valeur|` (`-1:|` si absent), dates au format ISO-8601 UTC, puis SHA-256 en hexadécimal. Un auditeur peut le refaire avec n'importe quel outil à partir d'un export SOAP.

### Pourquoi c'est infalsifiable

| Attaque | Ce qui l'arrête |
|---|---|
| `UPDATE` / `DELETE` / `TRUNCATE` sur la table | trigger : l'ordre est refusé par PostgreSQL |
| Désactiver le trigger puis modifier une entrée | son hash recalculé ne correspond plus : `VerifyChain` signale l'entrée |
| Recalculer aussi le hash de l'entrée modifiée | l'entrée suivante pointe vers l'ancien hash : la chaîne casse juste après |
| Supprimer une entrée | trou dans `sequence` : signalé comme entrée manquante |
| Insérer une entrée en double ou une fourche | contraintes d'unicité sur `sequence`, `event_id` et `previous_hash` |
| Modifier un export SOAP en transit | la signature XML ne se vérifie plus |

Pour aller plus loin, un auditeur conserve le `head_hash` de chaque export : il suffit à prouver plus tard qu'aucune entrée antérieure n'a changé, même si toute la table était réécrite.

## API gRPC

| RPC | Type | Rôle |
|---|---|---|
| `QueryAuditTrail` | unaire | entrées filtrées par préfixe de type, source, acteur, équipement et période (`from` inclus, `to` exclu), pagination (`page_size` de 1 à 200, 50 par défaut) |
| `ReplayEvents` | server streaming | toutes les entrées à partir de `from_sequence`, dans l'ordre de la chaîne, éventuellement filtrées par préfixes de type ; s'arrête si le client annule |
| `VerifyChain` | unaire | recalcule toute la chaîne : `valid`, nombre d'entrées vérifiées, première entrée falsifiée et raison, `head_hash` |

Erreurs : `INVALID_ARGUMENT` (pagination hors bornes, `from` après `to`, `from_sequence` négatif).

```bash
grpcurl -plaintext localhost:9093 list
grpcurl -plaintext -d '{"subject":"PC-0001"}' \
  localhost:9093 assetpilot.audit.v1.AuditService/QueryAuditTrail
grpcurl -plaintext -d '{"type_prefixes":["maintenance."]}' \
  localhost:9093 assetpilot.audit.v1.AuditService/ReplayEvents
grpcurl -plaintext localhost:9093 assetpilot.audit.v1.AuditService/VerifyChain
```

## API SOAP : ExportAuditTrail

```bash
curl -s http://localhost:8086/ws -H 'Content-Type: text/xml' -d '
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:a="http://assetpilot.com/audit/v1">
  <soapenv:Body>
    <a:ExportAuditTrailRequest>
      <a:from>2026-12-01T00:00:00Z</a:from>
      <a:to>2027-01-01T00:00:00Z</a:to>
      <!-- facultatif : <a:typePrefix>maintenance.</a:typePrefix> -->
    </a:ExportAuditTrailRequest>
  </soapenv:Body>
</soapenv:Envelope>'
```

La réponse contient les entrées de la période, leur nombre, `chainValid` (vérification de toute la chaîne au moment de l'export) et `headHash`. Période inversée ou plus de `AUDIT_EXPORT_MAX_ENTRIES` entrées (5 000 par défaut) : SOAP Fault `Client`.

**Signature WS-Security.** L'en-tête `wsse:Security` de chaque réponse contient un horodatage (validité 5 min), le certificat du service (`BinarySecurityToken`) et une signature XML RSA-SHA256 couvrant le `Body` et l'horodatage. L'auditeur vérifie que le certificat est bien [`audit-signing.crt`](src/main/resources/security/audit-signing.crt) puis valide la signature (SoapUI, WSS4J, xmlsec…) : le moindre caractère modifié dans l'export la rend invalide.

La clé fournie (`security/audit-signing.p12`, mot de passe `audit-demo`) sert **uniquement à la démonstration**. En production, monter un autre keystore PKCS12 et le désigner par `AUDIT_KEYSTORE` (ex. `file:/run/secrets/audit-signing.p12`), `AUDIT_KEYSTORE_PASSWORD` et `AUDIT_KEY_ALIAS`.

## Configuration

| Variable | Défaut | Rôle |
|---|---|---|
| `AUDIT_DB_URL`, `AUDIT_DB_USERNAME`, `AUDIT_DB_PASSWORD` | H2 en mémoire | base de l'Event Store |
| `EVENTS_ENABLED` | `false` | consommation RabbitMQ (activée en Docker Compose) |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | `localhost`, `5672`, `guest`, `guest` | broker |
| `AUDIT_EXPORT_MAX_ENTRIES` | `5000` | taille maximale d'un export SOAP |
| `AUDIT_KEYSTORE`, `AUDIT_KEYSTORE_PASSWORD`, `AUDIT_KEY_ALIAS` | keystore de démonstration | clé de signature WS-Security |
| `SERVER_PORT`, `GRPC_PORT` | `8086`, `9093` | ports |

Un seul consommateur RabbitMQ écrit dans la chaîne : les entrées sont ajoutées dans l'ordre de réception. Une erreur technique (base indisponible) est retentée trois fois puis le message part dans `audit-service.events.dlq` ; un message illisible ou sans `eventId` / `type` / `source` / `occurredAt` y part directement.

## Supervision

- Traces Jaeger : un span par message RabbitMQ consommé et par appel gRPC, rattaché à la trace de la requête d'origine.
- Métriques Prometheus : `audit_events_appended_total`, `audit_events_duplicates_total`, durées gRPC (`grpc_server_processing_duration`), file `audit-service.events` dans le tableau RabbitMQ.

## Lancer et tester

```bash
cd audit-service && mvn spring-boot:run          # H2, sans RabbitMQ
EVENTS_ENABLED=true mvn spring-boot:run          # avec le broker de Docker Compose
mvn test
```

| Test | Vérifie |
|---|---|
| `HashChainTest` | hash déterministe, toute modification change le hash, frontières de champs |
| `AuditLedgerTest` (H2) | chaînage, idempotence, refus d'`UPDATE`/`DELETE`, falsification détectée (contenu, hash recalculé, entrée supprimée), replay |
| `AuditGrpcIntegrationTest` | `QueryAuditTrail`, `ReplayEvents` en streaming, `VerifyChain`, erreurs |
| `AuditSoapSignatureTest` | export signé, signature vérifiée avec le certificat, export modifié rejeté, SOAP Fault |
| `AuditPostgresRabbitIntegrationTest` (Testcontainers, ignoré sans Docker) | PostgreSQL + RabbitMQ réels : tous les événements journalisés une fois, DLQ, trigger plpgsql, replay, falsification derrière le trigger détectée |
