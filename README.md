# AssetPilot

[![CI](https://github.com/MohamedTrikii/AssetPilot_SOA/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/MohamedTrikii/AssetPilot_SOA/actions/workflows/ci.yml)

Plateforme de gestion du parc informatique — Mini-projet Architecture SOA et Services Web.

**Encadrante :** Dr. Ing. Ghada Feki
**Classe :** 3 GLID G1 — 2026/2027

## Équipe

| Membre | Service | Technologie |
|---|---|---|
| Yessine Koubaa | Asset Service | REST / OpenAPI |
| Mohamed Triki | Maintenance Service, Notification Service | gRPC / Protocol Buffers, RabbitMQ |
| Ibrahim Ben Abdallah | Warranty Service | SOAP / XSD / WSDL |
| Omar Ezzeddine | API Gateway | Spring Cloud Gateway |

## Architecture

```
                 Front-end / Postman / Swagger UI
                              │  HTTP (CORS)
                              ▼
                ┌───────────────────────────┐
                │  API Gateway  :8083       │  /api/v1/**, /swagger-ui/**, /v3/api-docs/** → Asset
                │  Spring Cloud Gateway MVC │  /ws/**                                     → Warranty
                └─────────────┬─────────────┘
                              ▼
                ┌───────────────────────────┐   SOAP (CheckWarranty,      ┌──────────────────────┐
                │  Asset Service  :8081     │──── GetWarrantyDetails) ───▶│ Warranty Service     │
                │  REST /api/v1 + OpenAPI   │                             │ :8082  SOAP/XSD/WSDL │
                │  PostgreSQL assetdb       │   gRPC (unaire + stream)    └──────────────────────┘
                │                           │────────────────────────────▶┌──────────────────────┐
                └─────────────┬─────────────┘                             │ Maintenance Service  │
                              │                                           │ :9090 gRPC  :8084 HC │
                              │ asset.*                                   └──────────┬───────────┘
                              ▼                                                      │ maintenance.*
                ┌───────────────────────────────────────────────────────────────────┴──┐
                │  RabbitMQ :5672 — exchange topic « assetpilot.events »                │
                └──────────────┬────────────────────────────────────┬──────────────────┘
                               │ maintenance.#, asset.#             │ intervention completed / cancelled
                               ▼                                    ▼
                ┌───────────────────────────┐              (retour vers l'Asset Service)
                │  Notification Service     │
                │  :9092 gRPC  :8085 HC     │  notifications des employés et du service IT
                └───────────────────────────┘
```

- **Asset Service** : équipements, employés, affectations ; orchestre les appels vers Warranty et Maintenance.
- **Maintenance Service** : demandes de maintenance, planification et suivi des interventions (streaming).
- **Warranty Service** : vérification et consultation des garanties (système partenaire simulé).
- **Notification Service** : notifications des employés et du service IT, créées à partir des événements RabbitMQ et exposées en gRPC (consultation et flux temps réel) — voir [notification-service](notification-service/README.md).
- **API Gateway** : point d'entrée unique, routage, CORS.

Les services publient leurs événements métier sur **RabbitMQ** (affectations, demandes et interventions de maintenance). Contrat, topologie et démonstration : [docs/events/README.md](docs/events/README.md).

Détail complet de l'architecture et de la configuration : [docs/architecture-configuration.md](docs/architecture-configuration.md).

Chaque service possède sa propre base de données (PostgreSQL en Docker, H2 en mémoire en local et en test), dont le schéma est versionné par Flyway — voir [Bases de données](docs/architecture-configuration.md#29-bases-de-données). Les contrats sont regroupés dans [docs/contracts](docs/contracts) pour être consultés sans lancer les services : [OpenAPI](docs/contracts/openapi.yaml), [gRPC](docs/contracts/maintenance.proto), [XSD](docs/contracts/warranty.xsd) et [WSDL](docs/contracts/warranty.wsdl). Les sources maintenues sont [OpenAPI](docs/openapi/openapi.yaml), [proto](maintenance-service/src/main/proto/assetpilot/maintenance/v1/maintenance.proto) et [XSD](warranty-service/src/main/resources/xsd/warranty.xsd) ; les copies proto et XSD embarquées dans l'Asset Service doivent rester synchronisées avec ces originaux.

### Flux principal : déclarer une panne

`POST /api/v1/equipments/{id}/maintenance-requests`

1. **Asset → Warranty (SOAP `CheckWarranty`)** : vérification de la couverture. SOAP Fault `WARRANTY_NOT_FOUND` → `covered=false, status=NOT_FOUND`. Service injoignable ou trop lent → 3 tentatives (retry), puis repli `status=UNKNOWN, verified=false` (la demande est quand même créée).
2. **Asset → Maintenance (gRPC `CreateMaintenanceRequest`)**, puis `ScheduleIntervention` si `scheduledAt` est fourni. Deadline de 3 s par appel.
3. L'équipement passe à `IN_MAINTENANCE` ; il redevient `ASSIGNED`/`AVAILABLE` quand l'intervention est `COMPLETED` ou `CANCELLED`. Cette fin de maintenance arrive aussi par l'événement RabbitMQ `maintenance.intervention.completed` / `cancelled` : elle est donc prise en compte même si l'intervention est clôturée directement sur le Maintenance Service.
4. Chaque étape publie un événement : le service IT et l'employé qui détient l'équipement sont notifiés (Notification Service).
5. Dans le front-end, la cloche affiche les notifications de l'utilisateur connecté, en temps réel. L'Asset Service les relaie depuis le Notification Service : `GET /api/v1/notifications`, `GET /api/v1/notifications/unread-count`, `PATCH /api/v1/notifications/{id}/read`, `POST /api/v1/notifications/read-all`, et le flux SSE `GET /api/v1/notifications/stream`. La boîte est déduite du compte : service IT pour `IT_AGENT` / `ADMIN`, `employee:<id>` pour un employé. Sans sécurité, c'est celle du service IT.
6. Sur la page d'une intervention, l'employé qui détient l'équipement et le service IT échangent des messages (US-069) : `GET` et `POST /api/v1/interventions/{id}/messages`. L'Asset Service vérifie que l'appelant est le service IT ou le détenteur de l'équipement, puis relaie vers le Notification Service (RPC `SendMessage` / `ListMessages`). Chaque message notifie l'autre partie dans sa cloche, en temps réel.

### Résilience (Resilience4j)

Les appels de l'Asset Service vers les deux autres services sont protégés en couches : `Retry( CircuitBreaker( appel avec timeout ) )`.

| Mécanisme | Warranty (SOAP) | Maintenance (gRPC) |
|---|---|---|
| Timeout | connexion 2 s, lecture 3 s (`WebServiceTemplate`) | deadline 3 s par appel unaire |
| Retry avec backoff | 3 tentatives, attente 300 ms puis 600 ms | idem, **uniquement** `GetIntervention` (lecture idempotente) |
| Circuit breaker | ouverture à ≥ 50 % d'échecs sur 10 appels (5 minimum), fermé à nouveau après 15 s et 2 appels d'essai | idem |
| Repli | `CheckWarranty` avant intervention → couverture `UNKNOWN`, la demande est créée | — (réponse 503 immédiate) |

- Seules les pannes techniques (service injoignable → 503, délai dépassé → 504) sont rejouées et comptées par le circuit breaker. Un SOAP Fault `WARRANTY_NOT_FOUND` ou un statut gRPC `NOT_FOUND` prouve que le service distant répond : il n'est ni rejoué ni compté ([`TransientRemoteFailure`](asset-service/src/main/java/com/assetpilot/asset_service/resilience/TransientRemoteFailure.java)).
- La création d'une demande et le changement de statut ne sont pas rejoués : si seule la réponse est perdue, un deuxième appel les appliquerait deux fois.
- Circuit ouvert : le service distant n'est plus appelé. Les appels directs répondent `503` avec `remoteCode: CIRCUIT_OPEN`.
- Supervision : `/actuator/circuitbreakers`, `/actuator/circuitbreakerevents`, `/actuator/retries`, `/actuator/health` (le circuit est visible, mais son ouverture ne rend pas le service `DOWN`). Les transitions d'état et les nouvelles tentatives sont journalisées sur la sortie standard.

**Démonstration d'une panne simulée** (après `docker compose up --build`) :

Un script automatisé est fourni pour rejouer l'ensemble du scénario de panne et de rétablissement :
- Linux / macOS / Git Bash : `./scripts/demo-resilience.sh`
- Windows PowerShell : `.\scripts\demo-resilience.ps1`

Ou manuellement :

```bash
docker compose stop warranty-service                       # panne du service SOAP

# Déclarer des pannes : 201, warranty.status = UNKNOWN (repli). Le circuit s'ouvre au 2e appel.
curl -s -X POST localhost:8083/api/v1/equipments/3/maintenance-requests \
  -H 'Content-Type: application/json' -d '{"description":"Clavier HS"}'
curl -s -X POST localhost:8083/api/v1/equipments/4/maintenance-requests \
  -H 'Content-Type: application/json' -d '{"description":"Écran HS"}'

curl -s localhost:8081/actuator/circuitbreakers             # warranty : OPEN
curl -s localhost:8083/api/v1/equipments/2/warranty         # 503 immédiat, remoteCode CIRCUIT_OPEN
docker compose logs asset-service | grep -E "Retry|Circuit" # tentatives et CLOSED -> OPEN

docker compose start warranty-service                      # rétablissement
# après 15 s : HALF_OPEN, puis CLOSED dès que 2 appels d'essai réussissent
curl -s localhost:8083/api/v1/equipments/1/warranty
```

### Supervision (Prometheus et Grafana)

Chaque service expose ses métriques Micrometer sur `/actuator/prometheus`. Prometheus les collecte toutes les 5 s ([`monitoring/prometheus/prometheus.yml`](monitoring/prometheus/prometheus.yml)). Grafana démarre avec sa source de données et le tableau de bord **AssetPilot — Vue d'ensemble des services** déjà provisionnés ([`monitoring/grafana`](monitoring/grafana)).

| Panneau | Ce qu'il montre |
|---|---|
| État des services | `UP` / `DOWN` de chacun des 4 services (dernière collecte) |
| Requêtes et erreurs par seconde | HTTP (REST, SOAP, Gateway) et gRPC, erreurs HTTP 5xx et statuts gRPC autres que `OK` |
| Latence p95 | 95e centile du temps de réponse HTTP et gRPC (histogrammes Micrometer) |
| Circuit breakers | état courant et historique `CLOSED` / `OPEN` / `HALF_OPEN`, taux d'échec, retries et appels servis par le repli |
| RabbitMQ — messages en attente par file | messages prêts et non acquittés de chaque file (`notification-service.events`, sa DLQ…), collectés par file sur `/metrics/per-object` |
| RabbitMQ — débit et consommateurs | messages publiés et livrés par seconde, nombre de consommateurs de chaque file |

**Démonstration de la résilience des notifications (US-073).** Le script arrête le Notification Service, déclare des pannes (elles réussissent quand même), montre les événements qui s'accumulent dans `notification-service.events`, redémarre le service puis vérifie que la file se vide et que les notifications du service IT sont bien arrivées. Aucun message n'est perdu : la file est durable et les services publient via l'outbox. Le contexte de trace (`traceparent`) voyage dans les en-têtes des messages, ce qui relie chaque notification à la requête d'origine dans Jaeger.

- Linux / macOS / Git Bash : `./scripts/demo-notifications.sh` (`COUNT=5` pour déclarer 5 pannes)
- Windows PowerShell : `.\scripts\demo-notifications.ps1 -Count 5`

### Alertes d'expiration de garantie et emails (US-072)

Chaque jour à 8 h, l'Asset Service appelle l'opération SOAP `ListExpiringWarranties` et publie `asset.warranty.expiring` pour chaque garantie active qui expire sous 30 jours. Chaque garantie n'est signalée qu'une fois par date de fin. Le service IT et le détenteur de l'équipement sont notifiés. Le service IT reçoit aussi un email, visible dans MailHog : http://localhost:8025. Chacun choisit ses canaux (application, email) depuis la cloche, bouton ⚙ « Préférences de notification » (API : `GET` / `PUT /api/v1/notifications/preferences`). Détails : [docs/events](docs/events/README.md#alerte-dexpiration-de-garantie-et-emails-us-072).

```bash
# Lancer la tâche tout de suite (au lieu d'attendre 8 h), puis ouvrir MailHog
curl -X POST http://localhost:8081/api/v1/equipments/warranty-expiring/alerts
# Un employé reçoit aussi les emails, sur l'adresse de sa fiche
curl -X PUT "http://localhost:8081/api/v1/notifications/preferences?recipient=employee:1" \
  -H "Content-Type: application/json" -d '{"inApp":true,"email":true}'
```

### Escalade des demandes non prises en charge (US-071)

Une demande de maintenance encore `OPEN` après `ESCALATION_DELAY` (30 min par défaut), sans aucune intervention planifiée, est escaladée au service IT et à l'administrateur : notification « Demande non prise en charge » et email. Le délai repose sur un message différé RabbitMQ (file à TTL + dead-letter exchange), sans tâche planifiée. Une demande n'est escaladée qu'une fois. Pour la démo, mettre `ESCALATION_DELAY=1m` dans `.env`, déclarer une panne puis attendre une minute. Détails : [docs/events](docs/events/README.md#escalade-des-demandes-non-prises-en-charge-us-071).

### Portail employé (US-070)

Un employé connecté voit deux pages dans le menu :
- **Mes équipements** (`GET /api/v1/me/equipments`) : ses affectations en cours, avec un bouton « Déclarer une panne ». Un employé ne peut déclarer une panne que sur un équipement qui lui est affecté (403 sinon). La demande garde son auteur (`requested_by`) et le service IT est notifié.
- **Mes tickets** (`GET /api/v1/me/tickets`) : ses demandes et celles qui portent sur ses équipements, avec le statut de la demande, la dernière intervention et l'accès au fil de messages. L'Asset Service les obtient du Maintenance Service par la RPC gRPC `ListMaintenanceRequests`.

L'employé vient du jeton Keycloak (en-tête `X-Employee-Id` posé par la Gateway). Sans sécurité, la page propose de choisir l'employé et l'API prend `?employeeId=`.

Grafana est seul sur le réseau `monitoring-net` : il interroge Prometheus et n'a accès ni aux services ni aux bases. Prometheus est sur les deux réseaux. Pendant la démonstration de panne ci-dessus, ouvrir http://localhost:3001 (`admin` / `admin`, modifiable dans `.env`) : `warranty-service` passe à `DOWN`, puis le circuit `warranty` passe à `OPEN` (rouge) et revient à `CLOSED` après le rétablissement.

### Authentification (Keycloak)

Les comptes employé et service IT sont gérés par **Keycloak** (realm `assetpilot`, importé au démarrage depuis [`keycloak/assetpilot-realm.json`](keycloak/assetpilot-realm.json)). La sécurité est **désactivée par défaut** : Postman, Newman et les scripts de démonstration fonctionnent sans jeton. Pour l'activer, mettre `SECURITY_ENABLED=true` dans `.env`, puis `docker compose up -d gateway`. Le front-end lit `GET /auth/config` sur la Gateway et affiche alors l'écran de connexion (OIDC, *authorization code* + PKCE).

| Compte | Mot de passe | Rôle | Remarque |
|---|---|---|---|
| `amine.gharbi` | `amine` | `EMPLOYEE` | employé n° 1 de l'Asset Service (claim `employee_id`) |
| `sarra.bensalah` | `sarra` | `EMPLOYEE` | employée n° 2 |
| `it.agent` | `it` | `IT_AGENT` | service IT |
| `admin` | `admin` | `ADMIN`, `IT_AGENT` | console Keycloak : http://localhost:8180 (`admin` / `admin`) |
| `mohamed.triki`, `omar.ezzeddine`, `ibrahim.benabdallah`, `yessine.koubaa` | prénom en minuscules (ex. `mohamed`) | `ADMIN`, `IT_AGENT` | comptes de l'équipe |

Ces mots de passe sont des valeurs de développement : à changer (console Keycloak) avant toute démonstration publique.

Droits appliqués par la Gateway (seul point d'entrée) :

| Requête | Accès |
|---|---|
| `/actuator/health`, `/actuator/prometheus`, documentation OpenAPI, `/auth/config` | public |
| `GET /api/v1/**`, déclarer une panne (`POST /api/v1/equipments/{id}/maintenance-requests`) | tout compte connecté |
| autres écritures `/api/v1/**`, SOAP `/ws/**` | `IT_AGENT`, `ADMIN` |
| `DELETE /api/v1/**`, autres endpoints Actuator | `ADMIN` |

- Sans jeton (ou jeton expiré, mal signé, d'un autre émetteur ou d'un autre client) : `401` ; rôle insuffisant : `403`. Les deux sont au format Problem Details.
- La Gateway transmet l'identité aux services dans `X-User-Id`, `X-User-Name`, `X-User-Roles` et `X-Employee-Id`. Ces en-têtes sont toujours **retirés de la requête du client**, sécurité activée ou non : un client ne peut pas se faire passer pour un autre.
- Flux SSE : l'`EventSource` du navigateur ne peut pas envoyer d'en-tête, le jeton y passe donc en paramètre `access_token`. La Gateway ne l'accepte que sur les URL `…-stream`.
- Menu du front-end : un employé ne voit ni la liste des employés ni les affectations.

Obtenir un jeton en ligne de commande (tests, Postman) :

```bash
curl -s -d grant_type=password -d client_id=assetpilot-frontend \
  -d username=it.agent -d password=it \
  http://localhost:8180/realms/assetpilot/protocol/openid-connect/token
# puis : curl -H "Authorization: Bearer <access_token>" http://localhost:8083/api/v1/equipments
```

## Lancement

### Tests API automatisés (Newman)

Pour exécuter les collections Postman automatiquement en intégration continue ou en local :

- **Linux / macOS / Git Bash** :
  ```bash
  ./scripts/run-api-tests.sh
  ./scripts/run-api-tests.sh --base-url http://localhost:8083 --export
  ```
- **Windows PowerShell** :
  ```powershell
  .\scripts\run-api-tests.ps1
  .\scripts\run-api-tests.ps1 -BaseUrl http://localhost:8083 -Export
  ```

L'option `--export` / `-Export` génère un rapport JUnit XML dans `target/newman/results.xml`.

### Scripts de lancement (le plus simple)

| Système | Démarrer | Arrêter |
|---|---|---|
| Windows | double-clic sur `start.bat` (menu Docker / local) | `stop.bat` (`stop.bat reset` efface aussi les données Docker) |
| Windows (ligne de commande) | `start.bat docker` ou `start.bat local` | `stop.bat` |
| Linux / macOS / Git Bash | `./scripts/start.sh docker` ou `./scripts/start.sh local` | `./scripts/start.sh stop` |

Le script vérifie les prérequis et les ports, démarre le backend dans le bon ordre en attendant les healthchecks, lance le frontend Vite, puis ouvre l'application sur http://localhost:5173. Node.js, npm et les dépendances du frontend (`cd frontend && npm ci`) sont nécessaires dans les deux modes. En mode Docker, le backend et les bases démarrent avec Docker Compose ; le frontend tourne localement. En mode local sous Windows, chaque service s'ouvre dans sa propre fenêtre où l'on voit ses logs.

### Option 1 — Docker Compose (recommandé)

```bash
docker compose up --build
```

L'ordre de démarrage est géré par les healthchecks (bases PostgreSQL et RabbitMQ → Warranty + Maintenance + Notification → Asset → Gateway). Les données sont conservées dans les volumes `asset-db-data`, `warranty-db-data`, `maintenance-db-data`, `notification-db-data` et `rabbitmq-data` (`docker compose down -v` pour repartir de zéro). Les identifiants des bases se changent dans un fichier `.env` (modèle : [`.env.example`](.env.example)).

### Option 2 — En local avec Maven (Java 17+ et Node.js)

```bash
cd warranty-service    && mvn spring-boot:run
cd maintenance-service  && mvn spring-boot:run
cd notification-service && mvn spring-boot:run
cd asset-service        && mvn spring-boot:run
cd gateway              && mvn spring-boot:run
```

Sans Docker, il n'y a pas de RabbitMQ : les événements sont désactivés et aucune notification n'est créée. Pour les activer, lancer un broker (`docker compose up -d rabbitmq`) et démarrer les services avec `EVENTS_ENABLED=true`.

Le frontend peut être lancé séparément avec `cd frontend && npm ci && npm run dev` ; l'application est disponible sur http://localhost:5173.

### Tests

```bash
mvn verify   # dans chaque dossier de service
```

| Service | Tests |
|---|---|
| asset-service | REST (CRUD, validation, règles métier, OpenAPI) + flux inter-services (mock SOAP, serveur gRPC in-process) + résilience (retry, ouverture du circuit, repli) + événements d'affectation et fin de maintenance reçue |
| maintenance-service | gRPC unaire, streaming, statuts d'erreur, deadline + événements publiés |
| notification-service | règles de notification, idempotence, gRPC unaire et streaming, bout en bout avec un vrai RabbitMQ (Testcontainers, ignoré sans Docker) |
| warranty-service | Endpoint SOAP, validation XSD, SOAP Fault |
| gateway | Chargement du contexte |

## Ports et URLs

| Composant | URL |
|---|---|
| **API Gateway (front-end)** | http://localhost:8083 |
| Swagger UI (via Gateway) | http://localhost:8083/swagger-ui.html |
| OpenAPI JSON | http://localhost:8083/v3/api-docs |
| WSDL (via Gateway) | http://localhost:8083/ws/warranties.wsdl |
| Asset Service direct | http://localhost:8081 (Swagger : `/swagger-ui.html` ; console H2 `/h2-console` en mode local uniquement) |
| Warranty Service direct | http://localhost:8082/ws |
| Maintenance Service gRPC | localhost:9090 (réflexion activée) |
| Notification Service gRPC | localhost:9092 (réflexion activée) |
| RabbitMQ (Docker) | localhost:5672 (AMQP), http://localhost:15672 (console, `guest` / `guest`) |
| Keycloak (Docker) | http://localhost:8180 (console `admin` / `admin`, realm `assetpilot`) |
| Healthchecks | `/actuator/health` sur 8081, 8082, 8083, 8084, 8085 |
| Métriques Prometheus | `/actuator/prometheus` sur 8081, 8082, 8083, 8084, 8085 ; RabbitMQ sur 15692 |
| Prometheus (Docker) | http://localhost:9091 (cibles : `/targets`) |
| Grafana (Docker) | http://localhost:3001 (`admin` / `admin`) |
| MailHog (Docker) | http://localhost:8025 (emails envoyés par le Notification Service) |

## Tester

- **Swagger UI** : http://localhost:8083/swagger-ui.html (choisir le serveur « Via l'API Gateway »).
- **Postman** : importer [`postman/AssetPilot.postman_collection.json`](postman/AssetPilot.postman_collection.json). Les dossiers s'exécutent dans l'ordre avec le Runner ; les IDs créés sont chaînés automatiquement.
- **gRPC direct** (grpcurl ou Postman > New > gRPC, réflexion serveur) :

```bash
grpcurl -plaintext localhost:9090 list
grpcurl -plaintext -d '{"asset_id":"AST-001","description":"Test"}' \
  localhost:9090 assetpilot.maintenance.v1.MaintenanceService/CreateMaintenanceRequest
grpcurl -plaintext -d '{"intervention_id":"<id>"}' \
  localhost:9090 assetpilot.maintenance.v1.MaintenanceService/TrackInterventionStatus

# Notifications du service IT, puis flux temps réel d'un employé
grpcurl -plaintext -d '{"recipient":"it-service"}' \
  localhost:9092 assetpilot.notification.v1.NotificationService/ListNotifications
grpcurl -plaintext -d '{"recipient":"employee:1"}' \
  localhost:9092 assetpilot.notification.v1.NotificationService/StreamNotifications
```

### Données de démonstration

| id | assetTag | Garantie (Warranty Service) |
|---|---|---|
| 1 | AST-001 | ACTIVE / PREMIUM — affecté à l'employé 1 |
| 2 | AST-002 | EXPIRED |
| 3 | AST-003 | ACTIVE / EXTENDED |
| 4 | AST-004 | VOIDED |
| 5 | AST-005 | aucune → SOAP Fault `WARRANTY_NOT_FOUND` |

## API pour le front-end

Base URL : `http://localhost:8083/api/v1` — JSON. Le CORS est configuré sur la Gateway pour `http://localhost:3000`, `:4200` et `:5173` (variable `CORS_ALLOWED_ORIGINS`).

| Méthode | Endpoint | Description |
|---|---|---|
| GET / POST | `/equipments` (`?status=&type=&q=&page=&size=&sort=`) | Liste filtrée, recherche, tri et pagination (total dans `X-Total-Count`) / création |
| GET / PUT / DELETE | `/equipments/{id}` | Détail / mise à jour / suppression |
| GET / POST | `/employees` | Liste / création |
| GET / PUT / DELETE | `/employees/{id}` | Détail / mise à jour / suppression |
| GET / POST | `/assignments` (`?employeeId=&equipmentId=&status=`) | Liste / affectation |
| PATCH | `/assignments/{id}/return` | Restitution |
| GET | `/equipments/{id}/warranty` | Couverture de garantie (SOAP) |
| GET | `/equipments/{id}/warranty/details` | Contrat de garantie (SOAP) |
| POST | `/equipments/{id}/maintenance-requests` | Déclarer une panne (SOAP + gRPC) |
| POST | `/maintenance-requests/{requestId}/interventions` | Planifier une intervention |
| GET | `/interventions/{id}` | Détail d'une intervention |
| PATCH | `/interventions/{id}/status` | `IN_PROGRESS`, `COMPLETED`, `CANCELLED` |
| GET | `/interventions/{id}/status-stream` | Suivi en temps réel (Server-Sent Events) |

Énumérations : `EquipmentType` = LAPTOP, DESKTOP, MONITOR, PRINTER, SERVER, PHONE, TABLET, NETWORK, OTHER · `EquipmentStatus` = AVAILABLE, ASSIGNED, IN_MAINTENANCE, RETIRED (seuls AVAILABLE et RETIRED se positionnent à la main).

Les erreurs suivent le format Problem Details (RFC 7807) :

```json
{ "status": 409, "title": "Erreur du service maintenance-service",
  "detail": "Transition interdite : SCHEDULED -> COMPLETED (autorisées : [IN_PROGRESS, CANCELLED])",
  "service": "maintenance-service", "remoteCode": "FAILED_PRECONDITION" }
```

Erreurs de validation (400) : champ `errors` = `{ "<champ>": "<message>" }`. Statuts gRPC traduits en HTTP : NOT_FOUND→404, INVALID_ARGUMENT→400, FAILED_PRECONDITION→409, UNAVAILABLE→503, DEADLINE_EXCEEDED→504.

**Modifications concurrentes (verrouillage optimiste)** : `GET`, `POST` et `PUT` sur un équipement renvoient un en-tête `ETag` (exemple `"equipment-42-v3"`, lisible par le navigateur via la Gateway). `PUT` et `DELETE /equipments/{id}` exigent de le renvoyer dans `If-Match` :

| Cas | Réponse |
|---|---|
| `If-Match` absent | `428 Precondition Required` |
| `If-Match` mal formé | `400` |
| ETag périmé (quelqu'un a modifié l'équipement entre-temps) | `412 Precondition Failed` : relire l'équipement puis réessayer |
| Écriture simultanée sur un employé ou une affectation | `409 Conflit de concurrence` |

```js
const res = await fetch(`${api}/equipments/${id}`);
const etag = res.headers.get('ETag');
await fetch(`${api}/equipments/${id}`, {
  method: 'PUT', body: JSON.stringify(equipment),
  headers: { 'Content-Type': 'application/json', 'If-Match': etag },
});
```

Suivi temps réel côté navigateur :

```js
const es = new EventSource(`http://localhost:8083/api/v1/interventions/${id}/status-stream`);
es.addEventListener('status', e => console.log(JSON.parse(e.data))); // { previousStatus, currentStatus, changedAt }
```

## Technologies

Java 17, Spring Boot 3.3.x (Gateway : Spring Boot 4.1 / Spring Cloud 2025.1), Maven, Spring Cloud Gateway, REST/OpenAPI (springdoc), gRPC (net.devh grpc-spring-boot-starter), Spring Web Services, Resilience4j, PostgreSQL 16, H2, Flyway, Docker Compose.

## Branches

- `main` : version stable
- `develop` : intégration
- `feature/*` : une branche par service
