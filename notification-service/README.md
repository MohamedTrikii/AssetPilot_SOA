# Notification Service (gRPC + RabbitMQ)

Notifications des employés et du service IT d'AssetPilot (US-066, US-067).

- **Entrée asynchrone** : consomme les événements métier de l'exchange RabbitMQ `assetpilot.events` (file `notification-service.events`). Contrat : [docs/events/README.md](../docs/events/README.md).
- **Sortie gRPC** : consultation des notifications et flux temps réel ([`notification.proto`](src/main/proto/assetpilot/notification/v1/notification.proto)).
- **Base propre** : PostgreSQL `notificationdb` en Docker, H2 en mémoire en local et en test, schéma Flyway ([`V1__init_schema.sql`](src/main/resources/db/migration/V1__init_schema.sql)).

| Port | Rôle |
|---|---|
| 9092 | gRPC (réflexion activée pour grpcurl / Postman) |
| 8085 | HTTP d'administration : `/actuator/health`, `/actuator/prometheus` |

## Destinataires

| `recipient` | Qui |
|---|---|
| `it-service` | le service informatique |
| `employee:<id>` | un employé de l'Asset Service, par son identifiant (ex. `employee:1`) |

Quand l'authentification sera en place (US-065), la Gateway déduira le destinataire du compte connecté.

## API gRPC

| RPC | Type | Rôle |
|---|---|---|
| `ListNotifications` | unaire | notifications d'un destinataire, les plus récentes d'abord (`unread_only`, `limit` de 1 à 100, 20 par défaut) et nombre de non-lues |
| `CountUnread` | unaire | nombre de non-lues |
| `MarkAsRead` | unaire | marque une notification comme lue (idempotent) |
| `MarkAllAsRead` | unaire | marque toutes les notifications du destinataire comme lues |
| `StreamNotifications` | server streaming | chaque nouvelle notification du destinataire, en temps réel, jusqu'à l'annulation par le client |

Erreurs : `INVALID_ARGUMENT` (destinataire absent ou mal formé, `limit` hors bornes), `NOT_FOUND` (notification inconnue).

```bash
grpcurl -plaintext localhost:9092 list
grpcurl -plaintext -d '{"recipient":"it-service"}' \
  localhost:9092 assetpilot.notification.v1.NotificationService/ListNotifications
grpcurl -plaintext -d '{"recipient":"employee:1"}' \
  localhost:9092 assetpilot.notification.v1.NotificationService/StreamNotifications
grpcurl -plaintext -d '{"notification_id":"<id>"}' \
  localhost:9092 assetpilot.notification.v1.NotificationService/MarkAsRead
```

## Fiabilité de la consommation

- **Idempotence** : chaque `eventId` traité est enregistré (`processed_events`) ; un message redélivré ne crée pas de doublon.
- **Erreurs** : un message illisible ou incomplet part directement dans `notification-service.events.dlq` ; une erreur technique est retentée 3 fois avant la DLQ.
- **Panne** : si le service est arrêté, les événements restent dans sa file durable et sont traités au redémarrage. Une panne de RabbitMQ ne rend pas le service `DOWN` : les notifications restent consultables.

## Configuration

| Variable | Défaut | Rôle |
|---|---|---|
| `EVENTS_ENABLED` | `false` | consommation RabbitMQ (`true` dans Docker Compose) |
| `RABBITMQ_HOST`, `RABBITMQ_PORT` | `localhost`, `5672` | broker |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | `guest` | identifiants |
| `NOTIFICATION_DB_URL`, `_USERNAME`, `_PASSWORD` | H2 en mémoire | base de données |
| `NOTIFICATION_TIME_ZONE` | `Africa/Tunis` | fuseau des dates écrites dans les messages |
| `GRPC_PORT`, `SERVER_PORT` | `9092`, `8085` | ports |

## Tests

```bash
mvn verify
```

| Test | Ce qu'il vérifie |
|---|---|
| `NotificationServiceTest` | règles de notification, détenteur de l'équipement, idempotence, événements invalides, lecture |
| `NotificationGrpcIntegrationTest` | RPC unaires, statuts d'erreur, flux temps réel filtré par destinataire et annulation |
| `RabbitMqIntegrationTest` | bout en bout avec un vrai RabbitMQ (Testcontainers) : consommation, redélivrance, DLQ. Ignoré si Docker est absent. |
