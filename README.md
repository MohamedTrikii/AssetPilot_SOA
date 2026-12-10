<div align="center">

# AssetPilot

**Gestion du parc informatique d'une entreprise, en architecture orientée services.**
Un employé déclare une panne en un clic : le service IT la reçoit en direct, la planifie et la suit jusqu'à la réparation.

[![CI](https://github.com/MohamedTrikii/AssetPilot_SOA/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/MohamedTrikii/AssetPilot_SOA/actions/workflows/ci.yml)
[![Licence MIT](https://img.shields.io/badge/licence-MIT-green.svg)](LICENSE)
![Java 17](https://img.shields.io/badge/Java-17-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?logo=springboot&logoColor=white)
![React 19](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![Docker Compose](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

![REST](https://img.shields.io/badge/REST-OpenAPI-85EA2D?logo=swagger&logoColor=black)
![SOAP](https://img.shields.io/badge/SOAP-XSD%20%2F%20WSDL-555)
![gRPC](https://img.shields.io/badge/gRPC-streaming-244c5a)
![GraphQL](https://img.shields.io/badge/GraphQL-CQRS-E10098?logo=graphql&logoColor=white)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ-événements-FF6600?logo=rabbitmq&logoColor=white)
![Keycloak](https://img.shields.io/badge/Keycloak-OIDC%20%2F%20JWT-4D4D4D?logo=keycloak)

[Rapport final (PDF)](docs/rapport/RAPPORT.pdf) · [Scénario de démonstration](docs/soutenance/SCENARIO_DEMO.md) · [Lancer en une commande](#lancement) · [Captures](#en-images)

<img src="docs/rapport/captures/rt-messagerie.png" alt="Intervention suivie en temps réel, avec la discussion entre l'employé et le service IT" width="900">

*Une intervention suivie en direct (streaming gRPC relayé en SSE) et la discussion avec le service IT.*

</div>

## En bref

| | |
|---|---|
| 🧩 **7 microservices** | Gateway, Asset, Warranty, Maintenance, Notification, Audit, Reporting : chacun dans son conteneur, avec **sa propre base PostgreSQL** |
| 🔌 **5 styles d'échange** | REST, SOAP, gRPC (avec streaming), GraphQL et événements RabbitMQ, chacun là où il a du sens |
| 🛡️ **Résistant aux pannes** | Circuit breaker, retry, timeout, outbox transactionnelle : un service qui tombe ne bloque pas les autres |
| ⚡ **Temps réel** | Suivi d'intervention, notifications et messagerie poussés au navigateur sans recharger la page |
| 🔐 **Sécurisé** | Keycloak (OIDC, JWT), trois rôles vérifiés par la Gateway à chaque requête |
| 📈 **Observable** | Prometheus, Grafana et traces distribuées Jaeger ; journal d'audit infalsifiable (chaîne SHA-256) |
| 🚀 **Une commande** | `docker compose up -d --build` démarre toute la plateforme ; CI GitHub Actions sur chaque Pull Request |

**Contexte :** mini-projet *Architecture SOA et Services Web*, IIT, classe 3 GLID G1 (2026/2027), encadré par Dr. Ing. Ghada Feki. Réalisé en Scrum par quatre étudiants, en six sprints (S0 à S5), tous clôturés.

## Vue d'ensemble

```mermaid
flowchart LR
    classDef client fill:#eef2ff,stroke:#4f46e5,color:#1e1b4b
    classDef edge fill:#fef3c7,stroke:#d97706,color:#451a03
    classDef svc fill:#ecfdf5,stroke:#059669,color:#022c22
    classDef infra fill:#fdf2f8,stroke:#db2777,color:#500724

    FE["🖥️ Navigateur<br/>React"]:::client
    KC["🔐 Keycloak<br/>connexion"]:::edge
    GW["🚪 API Gateway<br/>porte d'entrée unique"]:::edge

    AS["📦 Asset<br/>équipements"]:::svc
    WS["🛡️ Warranty<br/>garanties"]:::svc
    MS["🔧 Maintenance<br/>pannes"]:::svc
    NS["🔔 Notification<br/>alertes"]:::svc
    RS["📊 Reporting<br/>tableau de bord"]:::svc
    AU["📜 Audit<br/>journal"]:::svc

    MQ{{"🐇 RabbitMQ<br/>événements"}}:::infra

    FE --> GW
    FE -.-> KC
    GW -- REST --> AS
    GW -- GraphQL --> RS
    AS -- SOAP --> WS
    AS -- gRPC --> MS
    AS -- gRPC --> NS
    RS -- gRPC --> AU
    AS -. événement .-> MQ
    MS -. événement .-> MQ
    MQ -.-> NS
    MQ -.-> AU
    MQ -.-> RS
```

*Flèches pleines : appels directs ; pointillés : événements. Schéma détaillé (ports, bases, observabilité) : [Architecture](#architecture).*

### Une panne, de bout en bout

```mermaid
sequenceDiagram
    autonumber
    actor E as Employée
    participant GW as Gateway
    participant AS as Asset (REST)
    participant WS as Warranty (SOAP)
    participant MS as Maintenance (gRPC)
    participant MQ as RabbitMQ
    participant NS as Notification
    actor IT as Service IT

    E->>GW: POST /equipments/{id}/maintenance-requests (JWT)
    GW->>AS: requête authentifiée
    AS->>WS: CheckWarranty
    WS-->>AS: couverte (ou repli « inconnue » si Warranty est en panne)
    AS->>MS: CreateMaintenanceRequest
    MS-->>AS: demande créée
    AS-->>E: 201 Created
    MS--)MQ: maintenance.request.created (outbox)
    MQ--)NS: événement
    NS--)IT: 🔔 notification en direct (gRPC → SSE) et email
    IT->>MS: planifier, démarrer, terminer
    MS--)E: statut en direct (streaming gRPC → SSE)
```

## En images

| | |
|:---:|:---:|
| <img src="docs/soutenance/captures/03-front-tableau-de-bord.png" alt="Tableau de bord" width="420"><br/>**Tableau de bord** du service IT | <img src="docs/soutenance/captures/09-front-declarer-panne.png" alt="Déclarer une panne" width="420"><br/>**Déclarer une panne** : REST → SOAP → gRPC |
| <img src="docs/soutenance/captures/07-front-garantie-soap.png" alt="Garantie lue en SOAP" width="420"><br/>**Garantie** lue chez le fournisseur en SOAP | <img src="docs/soutenance/captures/18-portail-mes-equipements.png" alt="Portail employé" width="420"><br/>**Portail employé** : il ne voit que son matériel |
| <img src="docs/rapport/captures/rt-notifications.png" alt="Notifications en temps réel" width="420"><br/>**Notifications** en temps réel | <img src="docs/soutenance/captures/32-graphiql-dashboard.png" alt="GraphQL" width="420"><br/>**Tableau de bord GraphQL** (CQRS) |
| <img src="docs/soutenance/captures/37-grafana-tableau.png" alt="Grafana" width="420"><br/>**Supervision** Grafana : services et circuits | <img src="docs/soutenance/captures/39-jaeger-trace.png" alt="Jaeger" width="420"><br/>**Trace distribuée** Jaeger, de service en service |

Toutes les captures viennent de l'application réelle lancée avec Docker. Plus de 40 captures, service par service : [démonstration en captures](docs/soutenance/CAPTURES.md).

## Le problème

Le besoin a été rencontré pendant un stage, dans une société répartie sur plusieurs sites, avec de nombreux équipements informatiques à suivre. Les données de l'application (sites, employés, équipements) sont fictives.

| Problème constaté | Ce qu'AssetPilot apporte |
|---|---|
| On ne sait pas qui détient quel portable | L'inventaire et l'historique des affectations |
| Une garantie expire sans que personne ne le voie | La garantie vérifiée chez le fournisseur, et une alerte 30 jours avant |
| Une panne signalée par téléphone se perd | La déclaration en un clic, et l'intervention suivie en direct |

**Contrainte :** la panne d'un composant ne doit jamais bloquer les autres. Si le fournisseur de garanties ne répond plus, on doit quand même pouvoir déclarer une panne.

Un employé déclare une panne sur son équipement. Le service IT la voit arriver, planifie l'intervention et suit son avancement en temps réel. Tout le monde est prévenu à chaque étape.

## Un protocole là où il a du sens

| Service | Ce qu'il fait | Protocole | Pourquoi ce protocole |
|---|---|---|---|
| API Gateway | Porte d'entrée, sécurité | REST | Une seule adresse ; sécurité et erreurs gérées au même endroit |
| Asset | Équipements, employés, affectations ; appelle les autres services | REST / OpenAPI | C'est ce que parle un navigateur ; documenté dans Swagger |
| Warranty | Garanties (simule le fournisseur) | SOAP / XSD / WSDL | Partenaire externe : contrat strict et erreurs normalisées |
| Maintenance | Pannes et interventions | gRPC / Protocol Buffers | Appels internes rapides ; streaming pour le suivi en direct |
| Notification | Alertes, messagerie et emails | RabbitMQ + gRPC | Une alerte ne doit jamais bloquer l'utilisateur |
| Audit | Journal infalsifiable | RabbitMQ + gRPC + SOAP signé | Garder la trace de chaque événement, sans modification possible |
| Reporting | Chiffres du tableau de bord | GraphQL (CQRS) | Une requête rend exactement les chiffres affichés |

## Équipe

| Membre | Responsable de | Principales réalisations |
|---|---|---|
| **Mohamed Triki** | Maintenance (gRPC) et intégration | Contrat `.proto` et streaming · résilience · Docker, CI, supervision · RabbitMQ, Notification, Audit, Reporting · Keycloak · front-end React |
| **Omar Ezzeddine** | API Gateway | Routes REST et SOAP · circuit breaker · erreurs Problem Details · correctif de la panne en cascade · tests d'intégration, Postman · test de lancement sur machine neuve |
| **Ibrahim Ben Abdallah** | Warranty (SOAP) | XSD et WSDL · 5 opérations · SOAP Faults · intercepteurs · Newman en CI · Testcontainers · notifications temps réel dans le front-end |
| **Yessine Koubaa** | Asset (REST) | Équipements, employés, affectations · orchestration REST → SOAP → gRPC · ETag · OpenAPI · recommandation d'équipements · tests WebMvc |

Chaque tâche a sa branche, sa Pull Request et ses commits : voir le [backlog](docs/backlog/README.md) et l'annexe B du [rapport](docs/rapport/ANNEXES.md).

## Fonctionnalités

| Fonctionnalité | Ce que fait l'utilisateur | Service et protocole |
|---|---|---|
| Inventaire | Chercher et filtrer les équipements, en créer, les modifier, les mettre hors service | Asset, REST |
| Affectations | Demander une suggestion d'équipement, l'affecter à un employé, enregistrer sa restitution | Asset, REST |
| Garanties | Lire la garantie et le contrat d'un équipement, voir celles qui expirent, les renouveler | Asset → Warranty, SOAP |
| Alerte de garantie | Chaque matin à 8 h, alerte pour chaque garantie qui expire dans les 30 jours | Asset (SOAP) → RabbitMQ → Notification |
| Déclaration de panne | Déclarer une panne en un clic, avec planification immédiate si besoin | Asset (REST) → Warranty (SOAP) → Maintenance (gRPC) |
| Suivi d'intervention | Planifier, démarrer, terminer ou annuler ; le statut s'affiche en direct | Maintenance, gRPC streaming → SSE |
| Discussion | Échanger des messages entre l'employé et le service IT, dans l'intervention | Asset → Notification, gRPC → SSE |
| Notifications et emails | Cloche en direct, marquer comme lu, choisir ses canaux (application, email) | RabbitMQ → Notification, gRPC → SSE ; SMTP |
| Escalade | Une demande sans intervention après 30 minutes est signalée aux agents et à l'administrateur | Maintenance, message RabbitMQ différé |
| Tableau de bord | État du parc, affectations en cours ; chiffres consolidés en GraphQL | Asset (REST), Reporting (GraphQL) |
| Portail employé | « Mes équipements » et « Mes tickets », filtrés par l'`employee_id` du jeton | Asset (REST), Maintenance (gRPC) |
| Journal d'audit | Chaque événement est enregistré, chaîné par SHA-256 ; consulté par export SOAP signé | Audit, RabbitMQ, gRPC, SOAP |

## Architecture

```mermaid
flowchart TB
    classDef client fill:#eef2ff,stroke:#4f46e5,color:#1e1b4b
    classDef edge fill:#fef3c7,stroke:#d97706,color:#451a03
    classDef svc fill:#ecfdf5,stroke:#059669,color:#022c22
    classDef db fill:#f1f5f9,stroke:#475569,color:#0f172a
    classDef infra fill:#fdf2f8,stroke:#db2777,color:#500724
    classDef obs fill:#f8fafc,stroke:#94a3b8,color:#334155,stroke-dasharray: 4 3

    FE["Front-end React :5173<br/>Postman · Swagger UI · app mobile"]:::client
    KC["Keycloak :8180<br/>OIDC, rôles ADMIN / IT_AGENT / EMPLOYEE"]:::edge
    GW["API Gateway :8083<br/>Spring Cloud Gateway<br/>routage · CORS · JWT · circuit breaker → 503"]:::edge

    subgraph SERVICES["Services métier (un conteneur et une base chacun)"]
        direction TB
        AS["Asset Service :8081<br/>REST /api/v1 + OpenAPI<br/>équipements · employés · affectations"]:::svc
        WS["Warranty Service :8082<br/>SOAP contract-first (XSD / WSDL)"]:::svc
        MS["Maintenance Service :9090<br/>gRPC unaire + streaming"]:::svc
        NS["Notification Service :9092<br/>gRPC unaire + streaming"]:::svc
        AU["Audit Service :9093 / :8086<br/>Event Sourcing · gRPC · SOAP signé"]:::svc
        RS["Reporting Service :8087<br/>GraphQL · read models CQRS"]:::svc
    end

    subgraph DATA["PostgreSQL 16 — database per service"]
        direction LR
        ADB[("assetdb")]:::db
        WDB[("warrantydb")]:::db
        MDB[("maintenancedb")]:::db
        NDB[("notificationdb")]:::db
        AUDB[("auditdb<br/>ajout seul")]:::db
        RDB[("reportingdb")]:::db
    end

    MQ{{"RabbitMQ :5672<br/>exchange topic « assetpilot.events »<br/>outbox · DLQ · file à TTL (escalade)"}}:::infra
    MH["MailHog :8025<br/>SMTP de démonstration"]:::infra

    subgraph OBS["Observabilité"]
        direction LR
        PR["Prometheus :9091"]:::obs
        GF["Grafana :3001"]:::obs
        JG["Jaeger :16686"]:::obs
    end

    FE -- "HTTP REST · SSE · GraphQL + JWT" --> GW
    FE -. "connexion OIDC" .-> KC
    GW -- "clés JWK (validation du jeton)" --> KC
    GW -- "REST /api/v1/**" --> AS
    GW -- "SOAP /ws/**" --> WS
    GW -- "GraphQL /graphql" --> RS

    AS -- "SOAP CheckWarranty · RegisterWarranty · ListExpiringWarranties" --> WS
    AS -- "gRPC CreateMaintenanceRequest · TrackInterventionStatus (stream)" --> MS
    AS -- "gRPC notifications · messages · préférences" --> NS
    RS -- "gRPC ReplayEvents (stream)" --> AU

    AS -. "asset.* (outbox)" .-> MQ
    MS -. "maintenance.* (outbox)" .-> MQ
    MQ -. "maintenance.intervention.completed · cancelled" .-> AS
    MQ -. "maintenance.request.created → escalade (TTL)" .-> MS
    MQ -. "notifications : asset.# · maintenance.#" .-> NS
    MQ -. "# (tous les événements)" .-> AU
    MQ -. "projections CQRS" .-> RS

    NS -- "SMTP" --> MH

    AS === ADB
    WS === WDB
    MS === MDB
    NS === NDB
    AU === AUDB
    RS === RDB

    PR -. "scrape /actuator/prometheus" .-> SERVICES
    GF --> PR
    SERVICES -. "traces OTLP" .-> JG
```

*Flèches pleines : appels synchrones (protocole indiqué) ; pointillés : événements RabbitMQ ; traits épais : accès à la base du service. Source : [docs/architecture/architecture.mmd](docs/architecture/architecture.mmd).*

Chaque service possède sa propre base de données : PostgreSQL 16 en Docker, H2 en mémoire en local et en test. Leur schéma est versionné par Flyway. Détail complet de l'architecture et de la configuration : [docs/architecture-configuration.md](docs/architecture-configuration.md).

| Service | Rôle | Documentation |
|---|---|---|
| **API Gateway** | point d'entrée unique : routage, CORS, authentification Keycloak et rôles, circuit breaker et repli, erreurs homogènes | [gateway/README.md](gateway/README.md) |
| **Asset Service** | équipements, employés, affectations, portail employé ; orchestre les appels vers Warranty, Maintenance et Notification | [asset-service/README.md](asset-service/README.md) |
| **Warranty Service** | garanties (système partenaire simulé) : vérification, contrat, enregistrement, renouvellement, garanties qui expirent | [warranty-service/README.md](warranty-service/README.md) |
| **Maintenance Service** | demandes de maintenance, planification et suivi des interventions (streaming), escalade | [maintenance-service/README.md](maintenance-service/README.md) |
| **Notification Service** | notifications des employés et du service IT à partir des événements, messagerie des interventions, emails, préférences | [notification-service/README.md](notification-service/README.md) |
| **Audit Service** | journal d'audit infalsifiable de tous les événements (Event Sourcing, chaîne SHA-256), recherche et replay gRPC, export SOAP signé WS-Security | [audit-service/README.md](audit-service/README.md) |
| **Reporting Service** | tableau de bord du parc en **GraphQL** (CQRS) : projections alimentées par les événements, reconstruites par replay gRPC du journal d'audit | [reporting-service/README.md](reporting-service/README.md) |
| **Front-end** | application React pour les employés et le service IT | [frontend/README.md](frontend/README.md) |

### Contrats

| Style | Contrat | Consulté par |
|---|---|---|
| REST | OpenAPI 3 généré par springdoc, export versionné : [`docs/openapi/openapi.yaml`](docs/openapi/openapi.yaml) / [`.json`](docs/openapi/openapi.json) ([régénérer](docs/openapi/README.md)) ; servi sur http://localhost:8083/v3/api-docs | front-end, Postman |
| SOAP | XSD *contract-first* : [`warranty.xsd`](warranty-service/src/main/resources/xsd/warranty.xsd) ; WSDL publié sur http://localhost:8083/ws/warranties.wsdl | Asset Service |
| SOAP signé | [`audit.xsd`](audit-service/src/main/resources/xsd/audit.xsd) ; WSDL sur http://localhost:8086/ws/audit.wsdl, réponses signées WS-Security | auditeur externe |
| gRPC | [`maintenance.proto`](maintenance-service/src/main/proto/assetpilot/maintenance/v1/maintenance.proto), [`notification.proto`](notification-service/src/main/proto/assetpilot/notification/v1/notification.proto) (package `v1`) | Asset Service |
| gRPC | [`audit.proto`](audit-service/src/main/proto/assetpilot/audit/v1/audit.proto) (package `v1`) | reporting (replay), grpcurl |
| GraphQL | [`reporting.graphqls`](reporting-service/src/main/resources/graphql/reporting.graphqls) ; `POST /graphql` via la Gateway, éditeur http://localhost:8087/graphiql | front-end, application mobile |
| Événements | enveloppe JSON, routing keys et topologie : [docs/events/README.md](docs/events/README.md) | Notification, Asset, Maintenance, Audit |

L'Asset Service embarque une copie de `warranty.xsd`, `maintenance.proto` et `notification.proto` pour générer ses clients. Toute modification d'un contrat doit être reportée dans `asset-service/src/main/resources/contracts` ou `asset-service/src/main/proto`.

### Bonnes pratiques d'architecture

| Pratique | Où | Pourquoi |
|---|---|---|
| Une base par service | Tous les services | Une base qui tombe ne touche qu'un service |
| API Gateway | Gateway | Une seule porte d'entrée ; sécurité et erreurs au même endroit |
| Contrat d'abord | Warranty (XSD), Maintenance et Notification (`.proto`) | Client et serveur partagent le même contrat, écrit avant le code |
| Outbox transactionnelle | Asset, Maintenance | L'événement est enregistré avec la donnée : rien n'est perdu |
| Consommateur idempotent | Notification, Audit, Reporting | Un événement reçu deux fois n'est appliqué qu'une fois |
| CQRS | Reporting | Une copie des chiffres, faite pour être lue vite |
| Event Sourcing, chaîne SHA-256 | Audit | Un historique qu'on ne peut pas modifier en cachette |
| Circuit breaker, timeout, retry | Asset, Gateway | Un service en panne ne bloque pas les autres |
| Traçage distribué | Tous les services, Jaeger | Suivre une requête de service en service |

**Temps réel.** Le navigateur ne parle pas gRPC : l'Asset Service garde un flux gRPC ouvert vers le service concerné et le relaie au navigateur en **SSE** (Server-Sent Events).

| Ce qui s'affiche en direct | Chemin |
|---|---|
| Statut d'une intervention | Maintenance → streaming gRPC `TrackInterventionStatus` → Asset → SSE `/interventions/{id}/status-stream` |
| Notification (cloche) | Événement RabbitMQ → Notification → streaming gRPC `StreamNotifications` → Asset → SSE `/notifications/stream` |
| Message de la discussion | REST → Asset → gRPC `SendMessage` → Notification, puis le même flux que la cloche |

## Prérequis

| Outil | Version | Pour |
|---|---|---|
| Docker Desktop (ou Docker Engine + Compose v2) | récent, ~6 Go de mémoire libre | lancement complet (recommandé) |
| JDK | 17 à 21 | build et tests des services, mode local |
| Maven | 3.9+ | build des services |
| Node.js et npm | 20+ | front-end, Newman |
| grpcurl | facultatif | appels gRPC en ligne de commande |

Ports utilisés : 3001, 4318, 5173, 5672, 8025, 8081-8087, 8180, 9090-9093, 15672, 16686. Le script de lancement vérifie qu'ils sont libres. Les bases PostgreSQL ne sont pas publiées sur l'hôte ; pour y accéder (ports 5433-5438) : `docker compose -f docker-compose.yml -f docker-compose.dev.yml up --build`.

## Lancement

### Scripts de lancement (le plus simple)

| Système | Démarrer | Arrêter |
|---|---|---|
| Windows | double-clic sur `start.bat` (menu Docker / local) | `stop.bat` (`stop.bat reset` efface aussi les données Docker) |
| Windows (ligne de commande) | `start.bat docker` ou `start.bat local` | `stop.bat` |
| Linux / macOS / Git Bash | `./scripts/start.sh docker` ou `./scripts/start.sh local` | `./scripts/start.sh stop` |

Le script vérifie les prérequis et les ports, démarre le backend dans le bon ordre en attendant les healthchecks, lance le frontend Vite, puis ouvre l'application sur http://localhost:5173. Node.js, npm et les dépendances du frontend (`cd frontend && npm ci`) sont nécessaires dans les deux modes. En mode Docker, le backend et les bases démarrent avec Docker Compose ; le frontend tourne localement. En mode local sous Windows, chaque service s'ouvre dans sa propre fenêtre où l'on voit ses logs.

### Option 1 — Docker Compose (recommandé)

```bash
cp .env.example .env      # facultatif : identifiants, SECURITY_ENABLED, ESCALATION_DELAY…
docker compose up --build -d
cd frontend && npm ci && npm run dev
```

L'ordre de démarrage est géré par les healthchecks (bases PostgreSQL et RabbitMQ → Warranty + Maintenance + Notification + Audit → Asset et Reporting → Gateway). Les données sont conservées dans des volumes Docker (`docker compose down -v` pour repartir de zéro). Les identifiants et options se changent dans `.env` (modèle : [`.env.example`](.env.example)).

### Option 2 — En local avec Maven (Java 17+ et Node.js)

```bash
cd warranty-service     && mvn spring-boot:run
cd maintenance-service  && mvn spring-boot:run
cd notification-service && mvn spring-boot:run
cd audit-service        && mvn spring-boot:run
cd reporting-service    && mvn spring-boot:run
cd asset-service        && mvn spring-boot:run
cd gateway              && mvn spring-boot:run
cd frontend             && npm ci && npm run dev
```

Sans Docker, il n'y a pas de RabbitMQ : les événements sont désactivés et aucune notification n'est créée. Pour les activer, lancer un broker (`docker compose up -d rabbitmq`) et démarrer les services avec `EVENTS_ENABLED=true`.

## Dépannage

Premier lancement : `docker compose up --build` télécharge les images de base et les dépendances Maven, puis construit les sept services. Comptez **10 à 20 minutes** la première fois (selon la connexion), puis moins d'une minute aux lancements suivants. Pour suivre le démarrage : `docker compose ps` (colonne `STATUS`, attendre `healthy`) et `docker compose logs -f <service>`.

| Symptôme | Cause probable | Solution |
|---|---|---|
| `Bind for 0.0.0.0:8083 failed: port is already allocated` | Un autre programme (ou une ancienne stack) utilise le port | Trouver le processus : `netstat -ano \| findstr :8083` (Windows) ou `lsof -i :8083` (Linux / macOS), l'arrêter ; ou arrêter l'ancienne stack avec `docker compose down`. Liste des ports dans [Prérequis](#prérequis) |
| `dependency failed to start` avec `reporting-db`, `rabbitmq` ou `keycloak` `unhealthy` au premier démarrage | Initialisation à froid plus lente que la disponibilité des services, surtout pendant la première augmentation Quarkus de Keycloak | Les healthchecks accordent maintenant une période de démarrage plus longue. Vérifier les logs avec `docker compose logs --tail=100 reporting-db rabbitmq keycloak`, puis relancer `docker compose up -d --build`. Ne pas supprimer les volumes sauf si les logs indiquent un volume ou un schéma corrompu |
| Un service reste `starting` / `unhealthy`, ou redémarre en boucle ; `docker inspect <conteneur>` indique `OOMKilled: true` | Mémoire de Docker insuffisante (la stack complète utilise environ 3,5 Go) | Donner au moins **6 Go** à Docker : Docker Desktop → *Settings* → *Resources*, ou, avec WSL 2, un fichier `%UserProfile%\.wslconfig` contenant `[wsl2]` puis `memory=8GB`, suivi de `wsl --shutdown`. Vérifier avec `docker stats` |
| Pendant le premier `docker compose up --build`, Docker s'arrête (`500 Internal Server Error`, `error reading from server: EOF`) | Les sept builds Maven tournent en parallèle et épuisent la mémoire de la machine (constaté sur un PC de 16 Go déjà chargé) | Construire les services un par un, puis démarrer : `for s in warranty-service maintenance-service notification-service audit-service reporting-service asset-service gateway; do docker compose build $s; done` puis `docker compose up -d` (PowerShell : `foreach ($s in 'warranty-service','maintenance-service','notification-service','audit-service','reporting-service','asset-service','gateway') { docker compose build $s }`). Fermer les applications gourmandes et relancer Docker (`wsl --shutdown`) si besoin |
| Une base PostgreSQL redémarre en boucle (`initdb: directory "/var/lib/postgresql/data" exists but is not empty`) ou Flyway refuse de démarrer (`checksum mismatch`) | Volume laissé à moitié initialisé (arrêt brutal de Docker) ou créé par une autre version du schéma | Repartir de volumes neufs : `docker compose down -v` (ou `stop.bat reset`), puis `docker compose up -d`. Les données de démonstration sont rechargées automatiquement |
| `PRECONDITION_FAILED - inequivalent arg 'x-message-ttl'` dans les logs du Maintenance Service | `ESCALATION_DELAY` modifié alors que la file d'attente d'escalade existe déjà | Supprimer la file `maintenance-service.escalation.wait` dans la console RabbitMQ (http://localhost:15672), ou `docker compose down -v` |
| Docker Desktop reste sur *Starting the Docker Engine*, ou les commandes renvoient `500 Internal Server Error` / `cannot find the file specified` (Windows) | Moteur WSL 2 bloqué | `wsl --shutdown`, puis relancer Docker Desktop. Si le problème revient, mettre Docker Desktop à jour (les anciennes versions ne démarrent plus avec les WSL récents) |
| `authentication required - incorrect username or password` pendant le téléchargement des images | Identifiants Docker Hub périmés, ou trop de téléchargements en parallèle | `docker logout`, puis `docker compose pull` (télécharge les images une à une) avant `docker compose up --build` |
| La Gateway répond `401 Unauthorized` | Authentification Keycloak activée par défaut | Se connecter par le front-end, ou obtenir un jeton (voir [Authentification](#authentification-keycloak)) ; pour une démonstration sans connexion : `SECURITY_ENABLED=false` dans `.env`, puis `docker compose up -d` |
| Premier appel après le démarrage : `504` / `DEADLINE_EXCEEDED` | Services encore « à froid » : le premier appel gRPC dépasse la deadline de 3 s | Normal une seule fois ; relancer l'appel (les suivants répondent en quelques millisecondes) |
| `Connection refused` sur `localhost:5433` à `5438` | Les bases ne sont pas publiées sur l'hôte | Lancer avec le fichier de développement : `docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d`, ou `docker exec -it assetpilot-asset-db psql -U asset -d assetdb` |
| Le front-end affiche une erreur réseau / CORS | Gateway pas encore `healthy`, ou front-end servi sur un autre port | Attendre `healthy` pour `gateway` ; le front-end doit tourner sur 5173, 3000 ou 4200 (`CORS_ALLOWED_ORIGINS`) |

Tout remettre à zéro (conteneurs, volumes, images construites) : `docker compose down -v --rmi local`, puis `docker compose up --build -d`.

## Ports et URLs

| Composant | URL |
|---|---|
| **Front-end** | http://localhost:5173 |
| **API Gateway** | http://localhost:8083 |
| Swagger UI (via Gateway) | http://localhost:8083/swagger-ui.html |
| OpenAPI JSON | http://localhost:8083/v3/api-docs |
| WSDL (via Gateway) | http://localhost:8083/ws/warranties.wsdl |
| Asset Service direct | http://localhost:8081 (Swagger : `/swagger-ui.html` ; console H2 `/h2-console` en mode local uniquement) |
| Warranty Service direct | http://localhost:8082/ws |
| Maintenance Service gRPC | localhost:9090 (réflexion activée) |
| Notification Service gRPC | localhost:9092 (réflexion activée) |
| Audit Service | localhost:9093 gRPC (réflexion activée), http://localhost:8086/ws/audit.wsdl (SOAP) |
| Reporting Service | http://localhost:8083/graphql (via la Gateway), http://localhost:8087/graphiql (éditeur GraphQL) |
| RabbitMQ (Docker) | localhost:5672 (AMQP), http://localhost:15672 (console, `guest` / `guest`) |
| Keycloak (Docker) | http://localhost:8180 (console `admin` / `admin`, realm `assetpilot`) |
| MailHog (Docker) | http://localhost:8025 (emails envoyés par le Notification Service) |
| Jaeger (Docker) | http://localhost:16686 (traces distribuées) |
| Prometheus (Docker) | http://localhost:9091 (cibles : `/targets`) |
| Grafana (Docker) | http://localhost:3001 (`admin` / `admin`) |
| Healthchecks | `/actuator/health` sur 8081 à 8087 |
| Métriques Prometheus | `/actuator/prometheus` sur 8081 à 8087 ; RabbitMQ sur 15692 |

Chaque service possède sa propre base de données (PostgreSQL en Docker, H2 en mémoire en local et en test), dont le schéma est versionné par Flyway — voir [Bases de données](docs/architecture-configuration.md#29-bases-de-données). Les contrats sont regroupés dans [docs/contracts](docs/contracts) pour être consultés sans lancer les services : [OpenAPI](docs/contracts/openapi.yaml), [gRPC](docs/contracts/maintenance.proto), [XSD](docs/contracts/warranty.xsd) et [WSDL](docs/contracts/warranty.wsdl). Les sources maintenues sont [OpenAPI](docs/openapi/openapi.yaml), [proto](maintenance-service/src/main/proto/assetpilot/maintenance/v1/maintenance.proto) et [XSD](warranty-service/src/main/resources/xsd/warranty.xsd) ; les copies proto et XSD embarquées dans l'Asset Service doivent rester synchronisées avec ces originaux.

### Flux principal : déclarer une panne

`POST /api/v1/equipments/{id}/maintenance-requests`

1. **Asset → Warranty (SOAP `CheckWarranty`)** : vérification de la couverture. SOAP Fault `WARRANTY_NOT_FOUND` → `covered=false, status=NOT_FOUND`. Service injoignable ou trop lent → 3 tentatives (retry), puis repli `status=UNKNOWN, verified=false` (la demande est quand même créée).
2. **Asset → Maintenance (gRPC `CreateMaintenanceRequest`)**, puis `ScheduleIntervention` si `scheduledAt` est fourni. Deadline de 3 s par appel.
3. L'équipement passe à `IN_MAINTENANCE` ; il redevient `ASSIGNED`/`AVAILABLE` quand l'intervention est `COMPLETED` ou `CANCELLED`. Cette fin de maintenance arrive aussi par l'événement RabbitMQ `maintenance.intervention.completed` / `cancelled` : elle est donc prise en compte même si l'intervention est clôturée directement sur le Maintenance Service.
4. Chaque étape publie un événement : le service IT et l'employé qui détient l'équipement sont notifiés (Notification Service).
5. Dans le front-end, la cloche affiche les notifications de l'utilisateur connecté, en temps réel (gRPC streaming relayé en Server-Sent Events). La boîte est déduite du compte : service IT pour `IT_AGENT` / `ADMIN`, `employee:<id>` pour un employé. Sans sécurité, c'est celle du service IT.
6. Sur la page d'une intervention, l'employé qui détient l'équipement et le service IT échangent des messages (US-069). L'Asset Service vérifie que l'appelant est le service IT ou le détenteur de l'équipement, puis relaie vers le Notification Service. Chaque message notifie l'autre partie.

### Portail employé (US-070)

Un employé connecté voit deux pages dans le menu :
- **Mes équipements** (`GET /api/v1/me/equipments`) : ses affectations en cours, avec un bouton « Déclarer une panne ». Un employé ne peut déclarer une panne que sur un équipement qui lui est affecté (403 sinon). La demande garde son auteur (`requested_by`) et le service IT est notifié.
- **Mes tickets** (`GET /api/v1/me/tickets`) : ses demandes et celles qui portent sur ses équipements, avec le statut de la demande, la dernière intervention et l'accès au fil de messages. L'Asset Service les obtient du Maintenance Service par la RPC gRPC `ListMaintenanceRequests`.

L'employé vient du jeton Keycloak (en-tête `X-Employee-Id` posé par la Gateway). Sans sécurité, la page propose de choisir l'employé et l'API prend `?employeeId=`.

### Alertes d'expiration de garantie, emails et préférences (US-072)

Chaque jour à 8 h, l'Asset Service appelle l'opération SOAP `ListExpiringWarranties` et publie `asset.warranty.expiring` pour chaque garantie active qui expire sous 30 jours. Chaque garantie n'est signalée qu'une fois par date de fin. Le service IT et le détenteur de l'équipement sont notifiés. Le service IT reçoit aussi un email, visible dans MailHog : http://localhost:8025.

Chacun choisit ses canaux (application, email) depuis la cloche, bouton ⚙ « Préférences de notification » (API : `GET` / `PUT /api/v1/notifications/preferences`). Détails : [docs/events](docs/events/README.md#alerte-dexpiration-de-garantie-et-emails-us-072).

```bash
# Lancer la tâche tout de suite (au lieu d'attendre 8 h), puis ouvrir MailHog
curl -X POST http://localhost:8081/api/v1/equipments/warranty-expiring/alerts
# Un employé reçoit aussi les emails, sur l'adresse de sa fiche
curl -X PUT "http://localhost:8081/api/v1/notifications/preferences?recipient=employee:1" \
  -H "Content-Type: application/json" -d '{"inApp":true,"email":true}'
```

### Escalade des demandes non prises en charge (US-071)

Une demande de maintenance encore `OPEN` après `ESCALATION_DELAY` (30 min par défaut), sans aucune intervention planifiée, est escaladée au service IT et à l'administrateur : notification « Demande non prise en charge » et email. Le délai repose sur un message différé RabbitMQ (file à TTL + dead-letter exchange), sans tâche planifiée. Une demande n'est escaladée qu'une fois. Pour la démo, mettre `ESCALATION_DELAY=1m` dans `.env`, déclarer une panne puis attendre une minute. Détails : [docs/events](docs/events/README.md#escalade-des-demandes-non-prises-en-charge-us-071).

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
- La Gateway a aussi son propre circuit breaker vers l'Asset Service et le Warranty Service, avec un repli 503 au format Problem Details ([`gateway/src/main/resources/application.yaml`](gateway/src/main/resources/application.yaml)).
- Supervision : `/actuator/circuitbreakers`, `/actuator/circuitbreakerevents`, `/actuator/retries`, `/actuator/health` (le circuit est visible, mais son ouverture ne rend pas le service `DOWN`). Les transitions d'état et les nouvelles tentatives sont journalisées sur la sortie standard.

**Démonstration d'une panne du Warranty Service** (après `docker compose up --build`) :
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

**Démonstration d'une panne du Notification Service (US-073).** Le script arrête le Notification Service, déclare des pannes (elles réussissent quand même), montre les événements qui s'accumulent dans `notification-service.events`, redémarre le service puis vérifie que la file se vide et que les notifications du service IT sont bien arrivées. Aucun message n'est perdu : la file est durable et les services publient via l'outbox.

- Linux / macOS / Git Bash : `./scripts/demo-notifications.sh` (`COUNT=5` pour déclarer 5 pannes)
- Windows PowerShell : `.\scripts\demo-notifications.ps1 -Count 5`

### Supervision et traçage

Chaque service expose ses métriques Micrometer sur `/actuator/prometheus`. Prometheus les collecte toutes les 5 s ([`monitoring/prometheus/prometheus.yml`](monitoring/prometheus/prometheus.yml)), ainsi que celles de RabbitMQ. Grafana démarre avec sa source de données et le tableau de bord **AssetPilot — Vue d'ensemble des services** déjà provisionnés ([`monitoring/grafana`](monitoring/grafana)).

| Panneau | Ce qu'il montre |
|---|---|
| État des services | `UP` / `DOWN` de chaque service (dernière collecte) |
| Requêtes et erreurs par seconde | HTTP (REST, SOAP, Gateway) et gRPC, erreurs HTTP 5xx et statuts gRPC autres que `OK` |
| Latence p95 | 95e centile du temps de réponse HTTP et gRPC (histogrammes Micrometer) |
| Circuit breakers | état courant et historique `CLOSED` / `OPEN` / `HALF_OPEN`, taux d'échec, retries et appels servis par le repli |
| RabbitMQ — messages en attente par file | messages prêts et non acquittés de chaque file (`notification-service.events`, DLQ, files d'escalade…) |
| RabbitMQ — débit et consommateurs | messages publiés et livrés par seconde, nombre de consommateurs de chaque file |

Grafana est seul sur le réseau `monitoring-net` : il interroge Prometheus et n'a accès ni aux services ni aux bases. Pendant la démonstration de panne, ouvrir http://localhost:3001 : `warranty-service` passe à `DOWN`, puis le circuit `warranty` passe à `OPEN` (rouge) et revient à `CLOSED` après le rétablissement.

**Traçage distribué (US-043).** Chaque requête reçoit un identifiant de trace, renvoyé dans les erreurs. Les spans des appels REST, SOAP, gRPC et RabbitMQ sont envoyés à Jaeger (http://localhost:16686). Le contexte (`traceparent`) voyage aussi dans les en-têtes des messages, ce qui relie chaque notification à la requête d'origine.

### Authentification (Keycloak)

Les comptes employé et service IT sont gérés par **Keycloak** (realm `assetpilot`, importé au démarrage depuis [`keycloak/assetpilot-realm.json`](keycloak/assetpilot-realm.json)). La sécurité est **activée par défaut**. Postman, Newman et les scripts de démonstration obtiennent eux-mêmes un jeton Keycloak (compte `mohamed.triki`, modifiable : variables `keycloakUser` / `keycloakPassword` de la collection, `AP_USER` / `AP_PASSWORD` des scripts, voir [`scripts/lib/auth.sh`](scripts/lib/auth.sh)). Pour la couper, mettre `SECURITY_ENABLED=false` dans `.env`, puis `docker compose up -d gateway`. Le front-end lit `GET /auth/config` sur la Gateway et affiche alors l'écran de connexion (OIDC, *authorization code* + PKCE).

| Compte | Mot de passe | Rôle | Remarque |
|---|---|---|---|
| `mohamed.triki`, `omar.ezzeddine`, `ibrahim.benabdallah`, `yessine.koubaa` | prénom en minuscules (ex. `mohamed`) | `ADMIN`, `IT_AGENT` | l'équipe projet, administrateurs du parc (employés n° 2 à 5) |
| `demo` | `demo` | `EMPLOYEE` | compte de démonstration du portail employé : Salma Ben Ammar, employée n° 1 (claim `employee_id`) |
| `admin` | `admin` | `ADMIN` | test du rôle administrateur seul : tout, y compris les suppressions |
| `agent` | `agent` | `IT_AGENT` | test du rôle agent IT seul : gestion du parc, suppressions refusées (403) |
| `employe` | `employe` | `EMPLOYEE` | test du rôle employé : Rania Trabelsi, employée n° 7, qui a le laptop AST-006 |

Console d'administration Keycloak : http://localhost:8180 (`admin` / `admin` par défaut, variables `KEYCLOAK_ADMIN_*`).

Ces mots de passe sont des valeurs de développement : à changer (console Keycloak) avant toute démonstration publique.

Droits appliqués par la Gateway (seul point d'entrée) :

| Requête | Accès |
|---|---|
| `/actuator/health`, `/actuator/prometheus`, documentation OpenAPI, `/auth/config` | public |
| `GET /api/v1/**`, déclarer une panne, notifications et préférences, messages d'une intervention | tout compte connecté (l'Asset Service vérifie ensuite le destinataire ou le détenteur) |
| autres écritures `/api/v1/**`, SOAP `/ws/**`, GraphQL `/graphql` | `IT_AGENT`, `ADMIN` |
| `DELETE /api/v1/**`, autres endpoints Actuator | `ADMIN` |

- Sans jeton (ou jeton expiré, mal signé, d'un autre émetteur ou d'un autre client) : `401` ; rôle insuffisant : `403`. Les deux sont au format Problem Details.
- La Gateway transmet l'identité aux services dans `X-User-Id`, `X-User-Name`, `X-User-Roles` et `X-Employee-Id`. Ces en-têtes sont toujours **retirés de la requête du client**, sécurité activée ou non : un client ne peut pas se faire passer pour un autre.
- Flux SSE : l'`EventSource` du navigateur ne peut pas envoyer d'en-tête, le jeton y passe donc en paramètre `access_token`. La Gateway ne l'accepte que sur les URL `…-stream`.
- Front-end : un employé ne voit que son portail (« Mes équipements », « Mes tickets » et le détail de ses interventions) ; toute autre page le renvoie vers son portail. Un compte IT sans fiche employé ne voit pas le portail ; la supervision Grafana n'apparaît qu'au service IT.

En résumé, par rôle :

| Rôle (compte de test) | Peut | Ne peut pas |
|---|---|---|
| Employé (`employe`) | Voir ses équipements et ses tickets, déclarer une panne, écrire au service IT | Voir tout le parc, le modifier |
| Agent IT (`agent`) | En plus : gérer équipements, affectations, interventions ; garanties SOAP ; tableau GraphQL | Supprimer |
| Administrateur (`admin`) | Tout, y compris supprimer et la supervision Actuator | — |

Obtenir un jeton en ligne de commande (tests, Postman) :

```bash
curl -s -d grant_type=password -d client_id=assetpilot-frontend \
  -d username=mohamed.triki -d password=mohamed \
  http://localhost:8180/realms/assetpilot/protocol/openid-connect/token
# puis : curl -H "Authorization: Bearer <access_token>" http://localhost:8083/api/v1/equipments
```

## Tester à la main

- **Front-end** : http://localhost:5173.
- **Swagger UI** : http://localhost:8083/swagger-ui.html (choisir le serveur « Via l'API Gateway »).
- **Postman** : importer [`postman/AssetPilot.postman_collection.json`](postman/AssetPilot.postman_collection.json). Les dossiers s'exécutent dans l'ordre avec le Runner ; les IDs créés sont chaînés automatiquement.
- **Newman** (la même collection, en ligne de commande) : `./scripts/run-api-tests.sh` ou `.\scripts\run-api-tests.ps1`. L'option `--export` / `-Export` produit un rapport JUnit XML dans `target/newman/results.xml`.
- **Jeton Keycloak** : l'authentification est activée par défaut, la Gateway répond `401` sans jeton. Dans Git Bash, `source scripts/lib/auth.sh` ajoute automatiquement le jeton à chaque `curl` vers la Gateway (ou `SECURITY_ENABLED=false` dans `.env`).
- **REST** avec curl :

```bash
curl -s localhost:8083/api/v1/equipments
curl -s -X POST localhost:8083/api/v1/equipments/1/maintenance-requests \
  -H 'Content-Type: application/json' -d '{"description":"Écran qui clignote","scheduledAt":"2026-12-20T08:30:00Z"}'
curl -s "localhost:8083/api/v1/equipments/warranty-expiring?days=60"
```

- **SOAP** avec curl (via la Gateway) :

```bash
curl -s -X POST localhost:8083/ws -H 'Content-Type: text/xml' -d '
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:v1="http://assetpilot.com/warranty/v1">
  <soapenv:Body><v1:CheckWarrantyRequest><v1:assetId>AST-001</v1:assetId></v1:CheckWarrantyRequest></soapenv:Body>
</soapenv:Envelope>'
# AST-005 n'a pas de garantie : SOAP Fault WARRANTY_NOT_FOUND
```

- **gRPC** (grpcurl ou Postman > New > gRPC, réflexion serveur) :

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

Sur une base vide (premier lancement, ou après `docker compose down -v`), les services chargent le parc d'une PME tunisienne fictive : siège aux Berges du Lac 2 (Tunis), agences de Sfax et de Sousse, dépôt de Radès.

- **25 équipements** (portables Dell, HP, Lenovo, Asus et Apple ; imprimantes ; écrans ; serveur Dell PowerEdge et NAS ; pare-feu FortiGate, switch Cisco, borne Wi-Fi ; smartphones, tablette, onduleur, vidéoprojecteur) et leurs **contrats de garantie** dans le Warranty Service. AST-008, AST-012 et AST-019 expirent dans moins de 30 jours (alertes US-072).
- **15 employés** : le compte de démonstration (n° 1), l'équipe projet à la DSI (n° 2 à 5) et dix collaborateurs (direction, finance, RH, marketing, juridique, logistique, commercial).
- **13 affectations**, dont une restituée (historique). En Docker, **4 tickets de maintenance** passent aussi par le vrai parcours SOAP → gRPC → RabbitMQ : un terminé, un planifié, un en cours et un ouvert (`SEED_MAINTENANCE_TICKETS`). Le journal d'audit, le tableau de bord GraphQL et les notifications démarrent donc avec des données.

Les cinq premiers équipements sont réservés à la collection Postman (ne pas changer leur garantie) :

| id | assetTag | Garantie (Warranty Service) |
|---|---|---|
| 1 | AST-001 | ACTIVE / PREMIUM — affecté au compte `demo` (employée n° 1) |
| 2 | AST-002 | EXPIRED |
| 3 | AST-003 | ACTIVE / EXTENDED |
| 4 | AST-004 | VOIDED |
| 5 | AST-005 | aucune → SOAP Fault `WARRANTY_NOT_FOUND` |

## Tests automatisés

```bash
mvn verify                 # dans chaque dossier de service (JDK 17 à 21)
cd frontend && npm test    # front-end (Vitest) ; npm run lint, npm run typecheck, npm run build
```

La CI GitHub Actions ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) lance tout cela à chaque pull request, puis construit les images Docker des sept services (Gateway comprise).

| Composant | Tests |
|---|---|
| asset-service | REST (CRUD, validation, règles métier, verrouillage optimiste, OpenAPI comparé à l'export) + flux inter-services (mock SOAP, serveur gRPC in-process) + résilience (retry, ouverture du circuit, repli) + événements et outbox + notifications, messagerie, portail employé, alertes de garantie |
| maintenance-service | gRPC unaire et streaming, statuts d'erreur, deadline, transitions + événements publiés + escalade et sa topologie RabbitMQ + tickets d'un employé |
| notification-service | règles de notification, idempotence, préférences et emails, messagerie, gRPC unaire et streaming, bout en bout avec un vrai RabbitMQ (Testcontainers, ignoré sans Docker) |
| warranty-service | endpoints SOAP, validation XSD, intercepteurs, SOAP Fault, garanties qui expirent |
| gateway | routes, CORS, sécurité activée et désactivée, circuit breaker et repli, propagation de l'identifiant de trace |
| frontend | composants et pages (Vitest + Testing Library, API simulée par MSW), menu selon le rôle |

## API pour le front-end

Base URL : `http://localhost:8083/api/v1` — JSON. Le CORS est configuré sur la Gateway pour `http://localhost:3000`, `:4200` et `:5173` (variable `CORS_ALLOWED_ORIGINS`). Référence complète : Swagger UI.

| Méthode | Endpoint | Description |
|---|---|---|
| GET / POST | `/equipments` (`?status=&type=`) | Liste / création |
| GET / PUT / DELETE | `/equipments/{id}` | Détail / mise à jour / suppression (`If-Match`) |
| GET | `/equipments/recommendations` | Équipements recommandés pour une affectation |
| GET / POST | `/employees` | Liste / création |
| GET / PUT / DELETE | `/employees/{id}` | Détail / mise à jour / suppression |
| GET / POST | `/assignments` (`?employeeId=&equipmentId=&status=`) | Liste / affectation |
| PATCH | `/assignments/{id}/return` | Restitution |
| GET | `/equipments/{id}/warranty` | Couverture de garantie (SOAP) |
| GET | `/equipments/{id}/warranty/details` | Contrat de garantie (SOAP) |
| POST | `/equipments/{id}/warranty`, `/equipments/warranty-renew` | Enregistrer / renouveler une garantie (SOAP) |
| GET | `/equipments/warranty-expiring` (`?days=`) | Garanties expirées ou qui expirent bientôt (SOAP) |
| POST | `/equipments/warranty-expiring/alerts` | Envoyer maintenant les alertes d'expiration |
| POST | `/equipments/{id}/maintenance-requests` | Déclarer une panne (SOAP + gRPC) |
| POST | `/maintenance-requests/{requestId}/interventions` | Planifier une intervention |
| GET | `/interventions/{id}` | Détail d'une intervention |
| PATCH | `/interventions/{id}/status` | `IN_PROGRESS`, `COMPLETED`, `CANCELLED` |
| GET | `/interventions/{id}/status-stream` | Suivi en temps réel (Server-Sent Events) |
| GET / POST | `/interventions/{id}/messages` | Fil de messages employé ↔ service IT |
| GET | `/notifications`, `/notifications/unread-count` | Mes notifications |
| PATCH / POST | `/notifications/{id}/read`, `/notifications/read-all` | Marquer comme lue(s) |
| GET | `/notifications/stream` | Mes nouvelles notifications en temps réel (Server-Sent Events) |
| GET / PUT | `/notifications/preferences` | Mes canaux de notification (application, email) |
| GET | `/me/equipments`, `/me/tickets` | Portail employé |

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

| Domaine | Technologies |
|---|---|
| Services | Java 17, Spring Boot 3.3 (Gateway : Spring Boot 4.1 / Spring Cloud 2025.1), Maven |
| REST | Spring Web, springdoc-openapi, Bean Validation, Problem Details |
| SOAP | Spring Web Services, JAXB (XSD *contract-first*), WSDL 1.1 |
| gRPC | grpc-java, Protocol Buffers 3, grpc-spring-boot-starter (net.devh) |
| Messagerie | RabbitMQ 3.13 (Spring AMQP), outbox transactionnelle, DLQ, message différé (TTL) |
| Données | PostgreSQL 16, H2, Spring Data JPA, Flyway |
| Résilience | Resilience4j (retry, circuit breaker), Spring Cloud Gateway (circuit breaker et repli) |
| Sécurité | Keycloak 26 (OIDC, JWT, rôles), Spring Security (resource server) |
| Observabilité | Micrometer, Prometheus 3, Grafana 11, OpenTelemetry + Jaeger |
| Email | Spring Mail, MailHog (démo) |
| Front-end | React 19, TypeScript, Vite, MUI, TanStack Query, React Router, Vitest, MSW |
| Livraison | Docker Compose, GitHub Actions, Newman |

## Difficultés et perspectives

Les vrais problèmes sont apparus en provoquant de vraies pannes. Chacun a été corrigé, puis protégé par un test (détail : section 9 du [rapport](docs/rapport/RAPPORT.md)).

| Problème | Technique qui l'a réglé |
|---|---|
| Warranty lent : la Gateway coupait à 1 s et toute l'API tombait (BUG-002) | Délais alignés (Gateway plus patiente que le pire cas du service appelé), test de non-régression |
| Warranty en panne bloquait les déclarations de panne | Circuit breaker et repli Resilience4j : garantie « inconnue », demande créée |
| Une garantie introuvable renvoyait 503 au lieu de 404 | Erreurs typées (SOAP Fault, statuts gRPC) ; seules les vraies pannes donnent 503 |
| Un événement pouvait être perdu si un service tombait | Outbox transactionnelle et file de rejet (DLQ) |
| Deux agents modifiaient la même fiche | ETag et `If-Match` : 412 pour le second |
| Le navigateur ne parle pas gRPC, mais le suivi devait être en direct | Relais du streaming gRPC en SSE |
| Savoir quel service est tombé et où une requête bloque | Prometheus, Grafana, Jaeger |

**Perspectives :** une application mobile sur la même Gateway, avec un QR code sur chaque équipement pour ouvrir sa fiche ou déclarer une panne ; Kubernetes (plusieurs instances, sondes de santé) ; alertes Prometheus et tests de contrat entre services.

## Branches et suivi

- `main` : une version propre par sprint (initialisation, puis un commit « Sprint N »).
- `develop` : intégration ; tout y arrive par pull request, après la CI.
- `feature/*`, `fix/*`, `docs/*`, `test/*` : une branche par tâche.
- Règles de contribution et *Definition of Done* : [CONTRIBUTING.md](CONTRIBUTING.md).

## Documentation

| Document | Contenu |
|---|---|
| [Rapport final (PDF)](docs/rapport/RAPPORT.pdf) · [source](docs/rapport/RAPPORT.md) | Problème, architecture, choix des protocoles, fonctionnalités, rôles, cas réels en captures, difficultés, conclusion ; export : `py scripts/rapport/rapport-pdf.py` |
| [Annexes du rapport](docs/rapport/ANNEXES.pdf) · [source](docs/rapport/ANNEXES.md) | Cas de démonstration complets avec captures, traçabilité Git par membre, tailles des images |
| [Schéma d'architecture](docs/architecture/architecture.png) · [version simplifiée](docs/architecture/architecture-simple.png) · [source Mermaid](docs/architecture/architecture.mmd) | Services, bases, Gateway, protocoles, sens des appels et événements |
| [Guide de soutenance](docs/soutenance/SOUTENANCE.md) · [PDF](docs/soutenance/SOUTENANCE.pdf) | Liste de vérification, déroulé et commandes, plan B, questions types |
| [Scénario de la démonstration](docs/soutenance/SCENARIO_DEMO.md) · [PDF](docs/soutenance/SCENARIO_DEMO.pdf) | Démo en 5 minutes, version complète et version technique, pas à pas |
| [Démonstration en captures](docs/soutenance/CAPTURES.md) · [PDF](docs/soutenance/CAPTURES.pdf) | Chaque service et chaque outil en captures réelles (plan B) |
| [Dépannage](#dépannage) | Ports occupés, mémoire Docker, volumes à réinitialiser, 401, 504 |
| [Architecture et configuration](docs/architecture-configuration.md) | Détail des services, ports, variables d'environnement, persistance |
| [Contrats](docs/contracts) | OpenAPI, `.proto`, XSD et WSDL |
| [Événements](docs/events/README.md) | Exchange RabbitMQ, clés de routage, outbox, DLQ, escalade |
| [Backlog](docs/backlog/README.md) | Product Backlog, sprints, revues et rétrospectives |

## Licence

Distribué sous licence [MIT](LICENSE) — © 2026 Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa.
Les données de démonstration (sociétés, employés, équipements) sont fictives.
