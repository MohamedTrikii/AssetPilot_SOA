# Notification Service (gRPC + RabbitMQ)

Notifications des employés et du service IT d'AssetPilot (US-066, US-067), messagerie des interventions (US-069), copies par email et préférences de chacun (US-072).

Responsable : Mohamed Triki

- **Entrée asynchrone** : consomme les événements métier de l'exchange RabbitMQ `assetpilot.events` (file `notification-service.events`). Contrat : [docs/events/README.md](../docs/events/README.md).
- **Sortie gRPC** : consultation des notifications, flux temps réel, messagerie et préférences ([`notification.proto`](src/main/proto/assetpilot/notification/v1/notification.proto)). Le navigateur ne parle pas gRPC : l'Asset Service relaie ces RPC en REST et en Server-Sent Events (`/api/v1/notifications/**`, `/api/v1/interventions/{id}/messages`).
- **Email** : copie de chaque notification, après le commit, vers l'adresse choisie. En Docker Compose, les emails partent vers MailHog (http://localhost:8025).
- **Base propre** : PostgreSQL `notificationdb` en Docker, H2 en mémoire en local et en test. Schéma Flyway : notifications, événements traités et détenteurs des équipements (`V1`), messages des interventions (`V2`), préférences (`V3`).

| Port | Rôle |
|---|---|
| 9092 | gRPC (réflexion activée pour grpcurl / Postman) |
| 8085 | HTTP d'administration : `/actuator/health`, `/actuator/prometheus` |

## Destinataires

| `recipient` | Qui |
|---|---|
| `it-service` | le service informatique : boîte lue par les agents IT et par l'administrateur |
| `employee:<id>` | un employé de l'Asset Service, par son identifiant (ex. `employee:1`) |

Avec Keycloak, l'Asset Service choisit la boîte à partir du compte connecté (en-têtes posés par la Gateway) : un client ne peut lire que la sienne.

| Événement | Service IT | Employé |
|---|---|---|
| Demande de maintenance créée | ✔ | détenteur de l'équipement |
| Intervention planifiée, terminée ou annulée | ✔ | détenteur |
| Intervention en cours ou autre statut | — | détenteur |
| Équipement affecté | — | l'employé affecté |
| Équipement rendu | ✔ | l'employé qui l'a rendu |
| Garantie renouvelée ou bientôt expirée | ✔ | détenteur |
| Demande non prise en charge (escalade) | ✔ | — |
| Nouveau message dans le fil d'une intervention | l'autre partie | l'autre partie |

Le détenteur de chaque équipement est déduit des événements `asset.equipment.assigned` et `returned` (table `asset_holders`) : le service n'interroge pas l'Asset Service.

## API gRPC

| RPC | Type | Rôle |
|---|---|---|
| `ListNotifications` | unaire | notifications d'un destinataire, les plus récentes d'abord (`unread_only`, `limit` de 1 à 100, 20 par défaut) et nombre de non-lues |
| `CountUnread` | unaire | nombre de non-lues |
| `MarkAsRead` | unaire | marque une notification comme lue (idempotent) ; avec `recipient`, refuse celle d'un autre destinataire |
| `MarkAllAsRead` | unaire | marque toutes les notifications du destinataire comme lues |
| `StreamNotifications` | server streaming | chaque nouvelle notification du destinataire, en temps réel, jusqu'à l'annulation par le client |
| `SendMessage` | unaire | ajoute un message au fil d'une intervention et notifie l'autre partie (US-069) |
| `ListMessages` | unaire | messages d'un fil, du plus ancien au plus récent |
| `GetPreferences` | unaire | canaux d'un destinataire (application, email), valeurs par défaut s'il n'a rien choisi (US-072) |
| `UpdatePreferences` | unaire | enregistre ses canaux et son adresse |

Erreurs : `INVALID_ARGUMENT` (destinataire absent ou mal formé, `limit` hors bornes, adresse invalide, email activé sans adresse), `NOT_FOUND` (notification inconnue).

```bash
grpcurl -plaintext localhost:9092 list
grpcurl -plaintext -d '{"recipient":"it-service"}' \
  localhost:9092 assetpilot.notification.v1.NotificationService/ListNotifications
grpcurl -plaintext -d '{"recipient":"employee:1"}' \
  localhost:9092 assetpilot.notification.v1.NotificationService/StreamNotifications
grpcurl -plaintext -d '{"notification_id":"<id>"}' \
  localhost:9092 assetpilot.notification.v1.NotificationService/MarkAsRead
grpcurl -plaintext -d '{"recipient":"employee:1","in_app":true,"email":true,"email_address":"amine@example.com"}' \
  localhost:9092 assetpilot.notification.v1.NotificationService/UpdatePreferences
```

## Préférences et emails

- Par défaut, tout le monde reçoit les notifications dans l'application. L'email n'est activé que pour le service IT, vers `MAIL_IT_SERVICE_ADDRESS`.
- Un destinataire peut couper la cloche, activer l'email, ou les deux. Dans le front-end : bouton ⚙ de la cloche. Sans adresse précisée, l'Asset Service utilise celle de la fiche employé.
- L'email part **après le commit** : un événement rejoué après un échec n'envoie pas de doublon. Un échec SMTP est journalisé mais ne bloque jamais la notification.

## Fiabilité de la consommation

- **Idempotence** : chaque `eventId` traité est enregistré (`processed_events`) ; un message redélivré ne crée pas de doublon.
- **Erreurs** : un message illisible ou incomplet part directement dans `notification-service.events.dlq` ; une erreur technique est retentée 3 fois (1 s puis 2 s) avant la DLQ.
- **Panne** : si le service est arrêté, les événements restent dans sa file durable et sont traités au redémarrage (démonstration : `scripts/demo-notifications.sh`, US-073). Une panne de RabbitMQ ne rend pas le service `DOWN` : les notifications restent consultables.

## Configuration

| Variable | Défaut | Rôle |
|---|---|---|
| `EVENTS_ENABLED` | `false` | consommation RabbitMQ (`true` dans Docker Compose) |
| `RABBITMQ_HOST`, `RABBITMQ_PORT` | `localhost`, `5672` | broker |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | `guest` | identifiants |
| `NOTIFICATION_DB_URL`, `_USERNAME`, `_PASSWORD` | H2 en mémoire | base de données |
| `NOTIFICATION_TIME_ZONE` | `Africa/Tunis` | fuseau des dates écrites dans les messages |
| `MAIL_ENABLED` | `false` | copie par email (`true` dans Docker Compose) |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` | — | serveur SMTP (`mailhog`, `1025` dans Docker Compose) |
| `MAIL_FROM` | `notifications@assetpilot.local` | expéditeur |
| `MAIL_IT_SERVICE_ADDRESS` | vide | adresse du service IT tant qu'il n'en a pas choisi une |
| `GRPC_PORT`, `SERVER_PORT` | `9092`, `8085` | ports |

## Tests

```bash
mvn verify
```

| Test | Ce qu'il vérifie |
|---|---|
| `NotificationServiceTest` | règles de notification, détenteur de l'équipement, escalade, idempotence, événements invalides, lecture |
| `WarrantyExpiryNotificationTest` | alerte d'expiration de garantie, canaux choisis par chaque destinataire, copie par email, validation des préférences |
| `MessagingServiceTest` | fil d'une intervention, notification de l'autre partie |
| `NotificationGrpcIntegrationTest` | RPC unaires, statuts d'erreur, flux temps réel filtré par destinataire et annulation |
| `RabbitMqIntegrationTest` | bout en bout avec un vrai RabbitMQ (Testcontainers) : consommation, redélivrance, DLQ. Ignoré si Docker est absent. |
