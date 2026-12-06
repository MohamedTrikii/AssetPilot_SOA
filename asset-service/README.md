# Asset Service

L'Asset Service est l'API REST de gestion du parc informatique : équipements,
employés, affectations et restitutions. Il orchestre aussi les demandes de
maintenance et expose les informations de garantie, les notifications et le
portail employé.

Pour la vue d'ensemble du projet, voir le [README principal](../README.md).
Le [guide API frontend](docs/frontend-api-guide.md) décrit en détail les
paramètres, corps de requête, erreurs HTTP et scénarios d'utilisation.

## Architecture

Les principales responsabilités sont réparties dans les packages Java :

| Package | Rôle |
|---|---|
| `web` | Contrôleurs REST, gestion des erreurs et génération des ETag. |
| `service` | Règles métier, transactions et orchestration des appels inter-services. |
| `repository` | Accès aux données avec Spring Data JPA. |
| `domain` | Entités persistées et énumérations métier. |
| `dto` | Objets d'entrée et de sortie de l'API, distincts des entités. |
| `client` | Clients SOAP Warranty et gRPC Maintenance/Notification. |
| `config` | Configuration des clients, propriétés et documentation OpenAPI. |

Une requête HTTP est validée et traitée par `web`, puis transmise à `service`.
Celui-ci applique les règles métier et, si nécessaire, lit ou écrit les entités
via `repository` ; les résultats sont convertis en `dto` pour la réponse. Les
opérations inter-services passent par `client`, configuré dans `config`.
Les packages `events` et `resilience` gèrent respectivement les événements
RabbitMQ et la résilience des appels distants.

Les clients gRPC et SOAP sont générés à la compilation depuis les contrats
embarqués : [maintenance.proto](src/main/proto/assetpilot/maintenance/v1/maintenance.proto),
[notification.proto](src/main/proto/assetpilot/notification/v1/notification.proto)
et [warranty.xsd](src/main/resources/contracts/warranty.xsd). Les sources
générées sont placées dans `target/generated-sources/`. Pour régénérer et
compiler les clients : `.\mvnw.cmd clean compile` depuis `asset-service`.

## Configuration et lancement

### Prérequis

- **Java 17** pour le lancement Maven ; le Maven Wrapper du service est fourni,
  aucun Maven installé séparément n'est nécessaire.
- **Docker Engine et Docker Compose** pour le lancement conteneurisé.
- Un accès réseau aux dépendances Maven lors de la première compilation.

Node.js n'est pas nécessaire pour lancer ou tester ce service seul.

### Docker Compose

Depuis la racine du dépôt :

```powershell
docker compose up --build asset-service
```

Compose démarre également les dépendances déclarées du service. Pour démarrer
toute l'application, y compris l'API Gateway, lancer plutôt
`docker compose up --build`. L'API du service est alors disponible sur
`http://localhost:8081`.

### Maven, hors Docker

Depuis la racine du dépôt, se placer dans le dossier du service :

```powershell
Set-Location .\asset-service
.\mvnw.cmd spring-boot:run
```

Par défaut, ce mode utilise H2 en mémoire et écoute sur le port **8081**.
H2 est réinitialisée à l'arrêt du processus. Les appels Warranty et gRPC
nécessitent que les services distants soient joignables. Les événements
RabbitMQ sont désactivés par défaut en mode local.

### Variables principales et adresses

Les valeurs entre `${...}` ci-dessous sont configurables dans l'environnement.
Les variables de connexion ne contiennent aucun secret dans ce document.

| Variable | Rôle et valeur par défaut |
|---|---|
| `SERVER_PORT` | Port HTTP ; `8081` par défaut. |
| `ASSET_DB_URL` | URL JDBC ; H2 en mémoire par défaut, PostgreSQL dans Compose. |
| `ASSET_DB_USERNAME`, `ASSET_DB_PASSWORD` | Identifiants de la base configurés dans l'environnement. |
| `WARRANTY_SERVICE_URL` | Adresse SOAP ; `http://localhost:8082/ws` hors Docker. |
| `MAINTENANCE_GRPC_ADDRESS` | Adresse gRPC Maintenance ; `static://localhost:9090` hors Docker. |
| `NOTIFICATION_GRPC_ADDRESS` | Adresse gRPC Notification ; `static://localhost:9092` hors Docker. |
| `EVENTS_ENABLED` | Active RabbitMQ ; `false` par défaut, `true` dans Compose. |
| `RABBITMQ_HOST` | Hôte AMQP ; `localhost` hors Docker. |

Dans le réseau Compose, les conteneurs utilisent les noms DNS internes :
`asset-db:5432` pour PostgreSQL, `warranty-service:8082` pour SOAP,
`maintenance-service:9090` et `notification-service:9092` pour gRPC, et
`rabbitmq:5672` pour AMQP. Ils ne doivent pas être remplacés par `localhost`
depuis un conteneur. Depuis la machine hôte, les ports publiés sont notamment
PostgreSQL `localhost:5433` (avec `docker-compose.dev.yml`), Warranty `localhost:8082`, Maintenance gRPC
`localhost:9090`, Notification gRPC `localhost:9092` et RabbitMQ
`localhost:5672`. L'URL JDBC PostgreSQL utilisée en Compose est
`jdbc:postgresql://asset-db:5432/assetdb`.

Les migrations Flyway versionnent le schéma dans
[`src/main/resources/db/migration`](src/main/resources/db/migration).
La console H2 (`/h2-console`) est activée par défaut en configuration locale
et désactivée dans Compose.

## API REST

L'API est préfixée par `/api/v1`. La spécification dynamique et Swagger sont
exposés par le service et par la Gateway :

| Ressource | URL |
|---|---|
| Swagger UI direct | [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html) |
| OpenAPI JSON direct | [http://localhost:8081/v3/api-docs](http://localhost:8081/v3/api-docs) |
| OpenAPI YAML direct | [http://localhost:8081/v3/api-docs.yaml](http://localhost:8081/v3/api-docs.yaml) |
| Swagger UI via Gateway | [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html) |
| Export OpenAPI JSON versionné | [openapi.json](../docs/openapi/openapi.json) |
| Export OpenAPI YAML versionné | [openapi.yaml](../docs/openapi/openapi.yaml) |
| Instructions de génération des exports | [docs/openapi/README.md](../docs/openapi/README.md) |
| Guide d'utilisation frontend | [docs/frontend-api-guide.md](docs/frontend-api-guide.md) |

La Gateway est le point d'entrée recommandé pour le frontend. Les exports
versionnés sont des fichiers du dépôt ; les URLs ci-dessus interrogent un
service en cours d'exécution.

| Méthode | Route | Usage |
|---|---|---|
| `GET` | `/api/v1/equipments` | Liste, recherche et filtres d'équipements. |
| `GET` | `/api/v1/equipments/{id}` | Détail et ETag de l'équipement. |
| `POST` | `/api/v1/equipments` | Créer un équipement. |
| `PUT`, `DELETE` | `/api/v1/equipments/{id}` | Modifier ou supprimer un équipement (`If-Match` requis). |
| `GET` | `/api/v1/equipments/recommendations?type=LAPTOP` | Suggestions d'équipements disponibles. |
| `GET` | `/api/v1/employees`, `/api/v1/employees/{id}` | Lister ou consulter les employés. |
| `POST` | `/api/v1/employees` | Créer un employé. |
| `PUT`, `DELETE` | `/api/v1/employees/{id}` | Modifier ou supprimer un employé. |
| `GET` | `/api/v1/assignments` | Lister les affectations ; filtres `employeeId`, `equipmentId`, `status`. |
| `GET` | `/api/v1/assignments/{id}` | Consulter une affectation. |
| `POST` | `/api/v1/assignments` | Créer une affectation. |
| `PATCH` | `/api/v1/assignments/{id}/return` | Restituer un équipement. |
| `DELETE` | `/api/v1/assignments/{id}` | Supprimer une affectation clôturée. |
| `GET` | `/api/v1/equipments/{id}/warranty`, `/api/v1/equipments/{id}/warranty/details` | Vérification de garantie et détails du contrat. |
| `GET` | `/api/v1/equipments/warranty-expiring?days=30` | Garanties expirées ou proches de l'expiration. |
| `POST` | `/api/v1/equipments/{id}/maintenance-requests` | Ouvrir une demande de maintenance. |
| `POST` | `/api/v1/maintenance-requests/{requestId}/interventions` | Planifier une intervention. |
| `GET` | `/api/v1/interventions/{interventionId}` | Consulter une intervention. |
| `PATCH` | `/api/v1/interventions/{interventionId}/status` | Modifier le statut d'une intervention. |
| `GET` | `/api/v1/interventions/{interventionId}/status-stream` | Suivre les statuts en temps réel (SSE). |
| `GET` | `/api/v1/notifications` et `/api/v1/notifications/stream` | Notifications et flux temps réel (SSE). |

### Exemples PowerShell avec `curl.exe`

Ces exemples interrogent directement l'Asset Service. `curl.exe` est utilisé
pour éviter l'alias PowerShell `curl`.

```powershell
$api = 'http://localhost:8081/api/v1'

curl.exe --fail --silent --show-error "$api/equipments?status=AVAILABLE"

curl.exe --fail --silent --show-error `
  --request POST "$api/equipments" `
  --header 'Content-Type: application/json' `
  --data-raw '{"assetTag":"DOC-001","name":"Portable de démonstration","type":"LAPTOP","serialNumber":"DOC-SN-001"}'

curl.exe --fail --silent --show-error "$api/assignments?equipmentId=1"
```

Pour modifier ou supprimer un équipement, récupérez d'abord son ETag fort avec
un `GET` individuel. Conservez exactement sa valeur, guillemets compris, puis
transmettez-la dans `If-Match`. Remplacez ici `1` par l'identifiant visé et
adaptez le corps du `PUT` aux valeurs de cet équipement :

```powershell
$headers = curl.exe --silent --show-error --dump-header - --output NUL "$api/equipments/1"
$etag = ($headers | Where-Object { $_ -match '(?i)^ETag:' } | Select-Object -First 1) `
  -replace '^[^:]+:\s*', ''
$etag = $etag.Trim()
if (-not $etag) { throw 'Aucun ETag reçu : ne pas envoyer la modification.' }

curl.exe --fail --silent --show-error `
  --request PUT "$api/equipments/1" `
  --header 'Content-Type: application/json' `
  --header "If-Match: $etag" `
  --data-raw '{"assetTag":"DOC-001","name":"Portable mis à jour","type":"LAPTOP","serialNumber":"DOC-SN-001"}'
```

`PUT` et `DELETE /api/v1/equipments/{id}` exigent `If-Match` : l'absence
renvoie `428`, une version dépassée `412`. Le `PUT` réussi retourne un nouvel
ETag à utiliser pour une prochaine écriture. `If-Match: *` vérifie uniquement
que la ressource existe ; il ne protège pas contre l'écrasement d'une version
plus récente. Les autres écritures de l'API ne requièrent pas actuellement cet
en-tête. Les détails des formats, paramètres et erreurs sont dans le
[guide frontend](docs/frontend-api-guide.md).

## Fonctionnalités et limites

- **Concurrence des équipements** : le verrouillage optimiste JPA (`@Version`)
  empêche l'écrasement silencieux des mises à jour concurrentes. L'API expose
  un ETag fort pour un équipement lu ou créé ; `PUT` et `DELETE` le vérifient
  via `If-Match`. Cette précondition HTTP n'est pas exposée pour les employés
  et les affectations.
- **Historique des affectations** : `GET /api/v1/assignments?equipmentId={id}`
  inclut les affectations `ACTIVE` et `RETURNED` (sauf filtre de statut).
  Une restitution clôt l'affectation et rend l'équipement à nouveau
  disponible. Une affectation supprimée ne figure plus dans l'historique.
- **Recommandations** : le type est obligatoire ; seuls les équipements
  `AVAILABLE` de ce type sont retenus, classés par date d'achat connue la plus
  ancienne, puis par identifiant ; les dates absentes viennent ensuite. La
  limite vaut 10 par défaut et doit être comprise entre 1 et 50. Ce classement
  consultatif favorise la rotation, sans évaluer l'état ou la qualité. Il ne
  réserve rien : la création d'une affectation vérifie à nouveau la
  disponibilité.
- **Garanties proches de l'expiration** : `GET
  /api/v1/equipments/warranty-expiring?days=30` accepte `days` de 1 à 365,
  trie par date de fin et inclut les garanties déjà expirées ainsi que celles
  dans la fenêtre. Si l'`assetId` de Warranty ne correspond à aucun `assetTag`
  local, les champs d'enrichissement `equipmentName` et `equipmentType` sont
  `null`. L'alerte planifiée est distincte : elle cible les garanties `ACTIVE`
  non échues dans la fenêtre configurée (30 jours par défaut), une seule fois
  par garantie et date de fin.

## Intégration avec les autres services

- **Warranty Service (SOAP)** : vérification, enregistrement/renouvellement,
  lecture des détails et liste des garanties expirées ou prochainement échues.
  Les appels utilisent `WebServiceTemplate` et les classes JAXB générées depuis
  le XSD.
- **Maintenance Service (gRPC)** : création des demandes, planification et
  consultation/mise à jour des interventions ; son flux de statuts est relayé
  vers le client HTTP en SSE.
- **Notification Service (gRPC)** : les routes REST et SSE de notifications
  relayent les opérations de notification et de messagerie.
- **RabbitMQ** est également utilisé quand `EVENTS_ENABLED=true` : l'Asset
  Service publie notamment les événements métier et consomme les événements
  de fin ou d'annulation d'intervention. Dans la configuration locale par
  défaut, aucun broker n'est requis.

## Tests

Depuis le dossier `asset-service`, les sélecteurs ciblés suivants sont
disponibles :

```powershell
# Tests unitaires de service, sans démarrer le contexte Spring
.\mvnw.cmd "-Dtest=EquipmentRecommendationServiceTest,EquipmentSearchPatternTest" test

# Tests de tranche web (contrôleurs, MockMvc, services remplacés par des mocks)
.\mvnw.cmd "-Dtest=*WebMvcTest" test

# Tests du contexte/API avec H2 et tests inter-services équipés de doubles
.\mvnw.cmd "-Dtest=AssetRestApiTest,InterServiceFlowTest,WarrantyExpiringIntegrationTest" test

# Suite complète et vérifications Maven
.\mvnw.cmd clean verify
```

Les tests unitaires ciblent une classe métier avec des dépendances simulées.
Les `@WebMvcTest` vérifient la couche HTTP sans base ni service métier réel.
Les tests `@SpringBootTest` de l'API démarrent le contexte et utilisent H2 ;
les tests inter-services remplacent SOAP par `MockWebServiceServer` et gRPC
par un serveur en mémoire. `EquipmentConcurrencyTest` exerce aussi des
transactions concurrentes dans le contexte Spring. Ces tests ne sont pas des
tests réseau contre les services réellement lancés : la suite actuelle de
l'Asset Service n'en déclare pas.
