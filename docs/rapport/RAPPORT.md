# AssetPilot — Rapport final

**Gestion du parc informatique d'une entreprise en architecture orientée services (REST, gRPC, SOAP)**

Mini-projet *Architecture SOA et Services Web* — Dr. Ing. Ghada Feki
Équipe : Mohamed Triki · Omar Ezzeddine · Ibrahim Ben Abdallah · Yessine Koubaa
Dépôt : https://github.com/MohamedTrikii/AssetPilot_SOA · Soutenance : 10 décembre 2026

> Toutes les preuves de la section 5 viennent de la vraie stack Docker : `scripts/rapport/scenario-tunisie.sh` (cas réel) et `scripts/rapport/captures.sh` (cas 0 à 7).

---

## 1. Problème traité

Une PME tunisienne (fictive) a son siège aux Berges du Lac 2 à Tunis, des agences à Sfax et à Sousse et un dépôt à Radès. Son service informatique (DSI) gère quelques dizaines d'équipements : portables, postes fixes, imprimantes, serveurs, matériel réseau, smartphones. Aujourd'hui, ce suivi se fait dans des tableurs et par téléphone. On ne sait pas toujours qui détient quel portable, une garantie expire sans que personne ne le voie, et une panne déclarée à Sfax se perd entre deux appels.

AssetPilot répond à trois besoins :

1. **Inventaire et affectations** : chaque équipement, son détenteur et l'historique de ses affectations.
2. **Garanties fournisseur** : vérifier la couverture d'un équipement auprès du système du fournisseur (un partenaire externe, simulé) et être prévenu avant l'expiration.
3. **Pannes et interventions** : un employé déclare une panne, le service IT planifie l'intervention, et chacun suit son avancement en direct.

Une contrainte forte guide l'architecture : **une panne d'un composant ne doit pas bloquer les autres**. Si le système de garanties du fournisseur est injoignable, l'agence de Sfax doit quand même pouvoir déclarer sa panne.

## 2. Architecture et découpage en services

```
                         Front-end React (5173) · future application mobile
                                       │ REST / SSE / GraphQL
                                       ▼
                          ┌──────────────────────────┐        Keycloak (8180)
                          │ API Gateway (8083)       │◄────── JWT, rôles
                          │ routage, CORS, JWT, 503  │
                          └──┬─────────┬─────────┬───┘
                     REST /api/v1   SOAP /ws   GraphQL /graphql
                             ▼         │         ▼
   ┌──────────────────────────────┐    │    ┌───────────────────────────┐
   │ Asset Service (8081)  REST   │    │    │ Reporting Service (8087)  │
   │ équipements, employés,       │    │    │ GraphQL, read models CQRS │──► reporting-db
   │ affectations, orchestration  │──► asset-db                       │
   └──┬──────────────┬────────┬───┘    │    └─────▲────────────┬──────┘
      │ SOAP         │ gRPC   │ gRPC   │          │ événements │ gRPC ReplayEvents (stream)
      ▼ (WebService- ▼        ▼        ▼          │            ▼
   ┌───────────────┐ ┌────────────────┐ ┌─────────┴──────┐ ┌──────────────────────────┐
   │ Warranty (8082)│ │ Maintenance    │ │ Notification   │ │ Audit Service (9093/8086) │
   │ SOAP, XSD/WSDL │ │ gRPC (9090)    │ │ gRPC (9092)    │ │ gRPC + SOAP signé         │
   └──────┬────────┘ └──────┬─────────┘ └──────┬─────────┘ └────────────┬─────────────┘
     warranty-db      maintenance-db     notification-db       audit-db (ajout seul)
                            │                  ▲                          ▲
                            └──── RabbitMQ « assetpilot.events » (outbox, DLQ) ───┘
```

*Figure A — Architecture d'AssetPilot. Chaque service a sa propre base PostgreSQL. Les flèches pleines sont des appels synchrones ; les événements passent par RabbitMQ.*

| Service | Protocole exposé | Port | Responsabilité | Base |
|---|---|---|---|---|
| API Gateway | REST (Spring Cloud Gateway) | 8083 | Point d'entrée unique, routage, CORS, JWT, repli 503 | — |
| Asset Service | REST + OpenAPI | 8081 | Équipements, employés, affectations, orchestration SOAP et gRPC | PostgreSQL `assetdb` |
| Warranty Service | SOAP (contract-first XSD/WSDL) | 8082 | Garanties fournisseur, SOAP Faults métier | PostgreSQL `warrantydb` |
| Maintenance Service | gRPC (unaire + streaming) | 9090 | Demandes de maintenance, interventions, cycle de vie, escalade | PostgreSQL `maintenancedb` |
| Notification Service | gRPC + RabbitMQ | 9092 | Notifications, emails et messagerie à partir des événements | PostgreSQL `notificationdb` |
| Audit Service | gRPC + SOAP signé + RabbitMQ | 9093 / 8086 | Journal d'audit infalsifiable (Event Sourcing, chaîne SHA-256) | PostgreSQL `auditdb` (ajout seul) |
| Reporting Service | GraphQL + RabbitMQ | 8087 | Tableau de bord (CQRS) : projections reconstruites depuis le journal d'audit | PostgreSQL `reportingdb` |

Infrastructure : RabbitMQ (événements, outbox, DLQ), Keycloak (authentification), Prometheus et Grafana (supervision), Jaeger (traçage), MailHog (emails de test).
Contrats : [OpenAPI](../contracts/openapi.yaml) · [maintenance.proto](../contracts/maintenance.proto) · [warranty.xsd](../contracts/warranty.xsd) · [warranty.wsdl](../contracts/warranty.wsdl) · [audit.proto](../../audit-service/src/main/proto/assetpilot/audit/v1/audit.proto) · [audit.xsd](../../audit-service/src/main/resources/xsd/audit.xsd) · [reporting.graphqls](../../reporting-service/src/main/resources/graphql/reporting.graphqls).

**Pourquoi ce découpage.** Chaque service correspond à un domaine qui a son propre rythme de changement et sa propre source de données : l'inventaire appartient à l'entreprise, les garanties au fournisseur, les interventions au service IT. Ils ne partagent aucune base : ils se parlent par contrat (OpenAPI, WSDL, `.proto`) ou par événement. L'identifiant métier commun est l'étiquette d'inventaire (`assetTag`, par exemple `AST-012`). Il n'y a donc pas de clé étrangère entre bases.

**Appels réels entre services.**

| Appel | Protocole | Quand |
|---|---|---|
| Asset → Warranty | SOAP (`WebServiceTemplate`) : `CheckWarranty`, `GetWarrantyDetails`, `RegisterWarranty`, `ListExpiringWarranties` | vérifier la garantie avant une panne, enregistrer une garantie à l'achat |
| Asset → Maintenance | gRPC unaire + server streaming | créer la demande, planifier, changer le statut, suivre l'intervention en direct (relayé en SSE) |
| Asset → Notification | gRPC unaire + server streaming | notifications et messagerie du front-end |
| Reporting → Audit | gRPC server streaming (`ReplayEvents`) | reconstruire le tableau de bord depuis le journal |
| Maintenance, Asset → Notification, Audit, Reporting, Asset | RabbitMQ (exchange topic `assetpilot.events`) | panne déclarée, intervention terminée, affectation, garantie qui expire… |

**Choix des protocoles.**

| Style | Où | Pourquoi ce style ici |
|---|---|---|
| REST | Asset Service, Gateway | Exposition au navigateur et au futur client mobile : simple, lisible, documenté en OpenAPI, cache HTTP possible |
| SOAP | Warranty Service | Simule le système d'un fournisseur (partenaire externe) : contrat strict XSD/WSDL dont n'importe quel partenaire génère son client, erreurs standardisées (SOAP Fault) |
| gRPC | Maintenance, Notification, Audit | Échanges internes fréquents et typés, binaire compact sur HTTP/2, deadlines, et **streaming** pour suivre une intervention sans interroger en boucle |
| Événements | RabbitMQ | Ce qui ne doit pas bloquer l'utilisateur (notifier, journaliser, compter) part en asynchrone : un consommateur arrêté ne fait échouer aucune déclaration |
| GraphQL | Reporting Service | Un écran de tableau de bord (web ou mobile) demande en une seule requête exactement les agrégats qu'il affiche |

## 3. Chaque service : comment il fonctionne et pourquoi ce choix

Tous les services sont écrits en **Java 17 avec Spring Boot 3.3** (la Gateway utilise Spring Cloud Gateway). Chacun a sa propre base PostgreSQL et s'exécute dans son propre conteneur Docker.

### 3.1 API Gateway — REST, Spring Cloud Gateway (port 8083)

- **Comment.** Spring Cloud Gateway (WebMVC) route `/api/v1/**` vers l'Asset Service, `/ws/**` (SOAP) vers le Warranty Service et `/graphql` vers le Reporting Service. Elle applique le CORS du front-end, expose le Swagger de l'Asset Service et vérifie le jeton JWT Keycloak de chaque requête (rôles `EMPLOYEE`, `IT_AGENT`, `ADMIN`) : sans jeton, 401 ; rôle insuffisant, 403. Ses timeouts sont de 3 s pour la connexion et de 15 s pour la lecture. Un circuit breaker par route renvoie **503** au format Problem Details quand un service est tombé.
- **Pourquoi.** Le client ne connaît qu'une seule adresse. La sécurité, le CORS et les erreurs sont gérés au même endroit, et l'on peut déplacer ou redimensionner un service sans toucher au front-end. Le gRPC n'y passe pas : c'est un échange interne entre services.

### 3.2 Asset Service — REST + OpenAPI (port 8081)

- **Comment.** Spring Web expose les ressources `equipments`, `employees` et `assignments` sous `/api/v1`. On utilise les verbes HTTP standards et les codes 201, 204, 400, 404, 409 et 503. Les entrées sont validées par `@Valid`, et les erreurs sont centralisées dans un `@RestControllerAdvice` au format **Problem Details (RFC 7807)**. springdoc génère la spécification OpenAPI. Un **ETag** avec verrouillage optimiste évite d'écraser une modification concurrente. Le service orchestre les autres : un client **SOAP** (Spring WS, `WebServiceTemplate`) pour les garanties et un client **gRPC** pour la maintenance, tous deux protégés par Resilience4j.
- **Pourquoi REST.** C'est le protocole naturel d'un navigateur ou d'une application mobile : il est lisible, peut être mis en cache et se documente en OpenAPI. Le front-end React le consomme directement.

### 3.3 Warranty Service — SOAP, contract-first (port 8082)

- **Comment.** Le contrat `warranty.xsd` a été écrit **avant le code**. Le plugin JAXB génère les classes Java, et Spring WS publie le WSDL (`/ws/warranties.wsdl`). Le service propose quatre opérations : `CheckWarranty`, `GetWarrantyDetails`, `RegisterWarranty` et `ListExpiringWarranties`. Les erreurs métier sont renvoyées en **SOAP Fault**, avec un code (`WARRANTY_NOT_FOUND`, `INVALID_WARRANTY_REQUEST`) dans `<detail>`. Des intercepteurs valident les messages contre le XSD et les journalisent.
- **Pourquoi SOAP.** Les garanties viennent des fournisseurs, souvent des systèmes d'entreprise déjà en place. SOAP apporte un contrat strict et typé (XSD/WSDL), que tout partenaire peut utiliser pour générer son client, ainsi que des erreurs standardisées.

### 3.4 Maintenance Service — gRPC (port 9090)

- **Comment.** Le contrat `maintenance.proto` est versionné (`assetpilot.maintenance.v1`) et compilé par `protobuf-maven-plugin`. Le service propose des RPC **unaires** (`CreateMaintenanceRequest`, `ScheduleIntervention`, `UpdateInterventionStatus`, `GetIntervention`, `ListMaintenanceRequests`) et un RPC en **server-streaming**, `TrackInterventionStatus`. L'Asset Service relaie ce flux au navigateur en SSE. Les règles métier renvoient des statuts gRPC typés : `FAILED_PRECONDITION` pour une transition interdite (traduit en HTTP 409), `NOT_FOUND` (traduit en 404). Chaque appel est borné par une **deadline** de 3 s. Une demande non prise en charge à temps est **escaladée** (message RabbitMQ différé).
- **Pourquoi gRPC.** C'est un échange interne entre services, fréquent et sensible à la latence : un binaire Protobuf compact sur HTTP/2, avec un contrat typé et du code généré. Le streaming permet de suivre une intervention en direct sans interroger le serveur en boucle. Le package `v1` permet de faire évoluer le contrat (ajout de champs) sans casser les clients existants.

### 3.5 Notification Service — gRPC + RabbitMQ (port 9092)

- **Comment.** Il consomme les événements métier de l'exchange RabbitMQ `assetpilot.events` (panne déclarée, intervention terminée, garantie qui expire…) depuis la file `notification-service.events`, qui a une file de rejet (DLQ). Les notifications sont stockées dans sa base et exposées en gRPC à l'Asset Service, qui les relaie au front-end en REST et en flux temps réel. Elles sont aussi copiées par email (SMTP, MailHog en démo). Les producteurs publient leurs événements via une **outbox transactionnelle** : l'événement est enregistré dans la même transaction que la donnée métier, puis relayé vers RabbitMQ.
- **Pourquoi la messagerie asynchrone.** Une notification ne doit jamais bloquer ni faire échouer une déclaration de panne. Si le service est arrêté, les messages attendent dans la file et sont livrés à son redémarrage (cas 6).

### 3.6 Audit Service — Event Sourcing, gRPC et SOAP signé (ports 9093 et 8086)

- **Comment.** Il consomme **tous** les événements (`#`) et les ajoute à un *event store* PostgreSQL en **ajout seul** : un trigger refuse `UPDATE`, `DELETE` et `TRUNCATE`. Chaque entrée contient le SHA-256 de la précédente : modifier, supprimer ou insérer une entrée casse la chaîne, et le RPC `VerifyChain` indique la première entrée touchée. En gRPC, `QueryAuditTrail` (unaire) recherche dans le journal et `ReplayEvents` (server streaming) le rejoue dans l'ordre. En SOAP, `ExportAuditTrail` remet une période à un auditeur externe, avec une **réponse signée WS-Security** (XML Signature).
- **Pourquoi.** La DSI doit pouvoir prouver qui a affecté ou réparé quel équipement, et quand. Un journal qu'on ne peut que compléter, et dont la falsification est détectable, en donne la preuve. L'auditeur externe reçoit un contrat SOAP signé, standard dans les échanges avec un tiers.

### 3.7 Reporting Service — CQRS et GraphQL (port 8087)

- **Comment.** C'est le **côté lecture** du système. Il consomme les événements `asset.#` et `maintenance.#` et tient à jour des tables de lecture dénormalisées (*read models*) : statistiques par équipement, KPI des interventions (délai moyen de planification et de résolution, tickets escaladés), garanties qui expirent. Une API **GraphQL** les expose (`dashboard`, `equipments`, `interventionKpi`, `expiringWarranties`…), avec un chargement par lot (DataLoader) qui évite les requêtes N+1. Les read models ne sont jamais la source de vérité : la mutation `rebuildProjections` les vide et les reconstruit en rejouant le journal d'audit par **gRPC streaming**. Un événement reçu deux fois n'est compté qu'une fois (idempotence sur `eventId`).
- **Pourquoi.** Les écrans de pilotage lisent des agrégats de plusieurs domaines. Les calculer à chaque requête chez les services métier les chargerait et les couplerait. Avec CQRS, la lecture est séparée de l'écriture, et GraphQL laisse chaque écran (web ou mobile) choisir ses champs en une seule requête.

### 3.8 Technologies transverses : comment et pourquoi

| Technologie | Comment elle est utilisée | Pourquoi |
|---|---|---|
| **PostgreSQL 16 + Flyway** | Une base par service, joignable seulement sur le réseau Docker (ports 5433 à 5438 ouverts sur l'hôte par `docker-compose.dev.yml`) ; schéma versionné par des migrations Flyway | Chaque service possède ses données (pas de base partagée) ; les données survivent aux redémarrages (BUG-001) |
| **Resilience4j** | Asset Service : timeout (SOAP : 2 s de connexion, 3 s de lecture ; gRPC : deadline de 3 s) ; **retry** (3 tentatives, attente de 300 ms puis backoff exponentiel) ; **circuit breaker** (ouvert à 50 % d'échecs sur 10 appels, 15 s avant HALF_OPEN) ; **repli** (garantie `UNKNOWN`) | Une panne d'un service ne doit pas se propager ni bloquer l'utilisateur |
| **RabbitMQ 3.13** | Exchange `assetpilot.events`, files durables et DLQ, outbox, messages différés pour l'escalade des tickets non pris en charge | Découpler les producteurs des consommateurs ; ne perdre aucun événement |
| **Docker + Docker Compose** | Dockerfile multi-étapes par service (build Maven, puis image JRE 17 **Alpine** avec le jar Spring Boot **en couches**, utilisateur non root) ; `docker compose up` démarre 7 services, 6 bases et l'infrastructure, avec healthchecks, volumes, ordre de démarrage, réseaux séparés et **limites CPU / mémoire** par conteneur | Un démarrage identique sur toutes les machines, en une seule commande ; des images ~20 % plus légères et un Compose proche de la production |
| **Configuration externalisée** | URL, ports et identifiants injectés par variables d'environnement (`.env`, modèle `.env.example`) ; découverte des services par le DNS de Docker Compose ; logs sur la sortie standard | Aucun secret en dur ; le même conteneur tourne partout |
| **Spring Boot Actuator** | `/actuator/health`, `/actuator/prometheus`, `/actuator/circuitbreakers` | Sondes de vie pour Docker, métriques et état de la résilience |
| **Prometheus + Grafana** | Prometheus collecte les métriques Micrometer toutes les 5 s ; le tableau Grafana provisionné montre l'état des services, le trafic, les erreurs, la latence p95, les circuit breakers et les files RabbitMQ | Voir une panne en quelques secondes et prouver le comportement de la résilience |
| **Micrometer Tracing + OpenTelemetry + Jaeger** | Chaque requête porte un identifiant de trace propagé en HTTP, SOAP et gRPC ; spans exportés en OTLP vers Jaeger ; identifiant de corrélation dans les logs | Suivre une requête à travers les services et trouver l'appel lent ou en échec |
| **Keycloak 26** | Comptes de l'équipe (administrateurs) et compte de démonstration (employé), avec rôles ; la Gateway vérifie le JWT, le front-end se connecte en OpenID Connect | Une authentification centralisée et standard, plutôt que développée à la main |
| **React + Vite + MUI** | Front-end qui n'appelle que la Gateway : écrans équipements, employés, affectations, interventions (suivi en direct), portail employé, notifications | Démontrer les parcours métier sur une vraie interface |
| **Tests : JUnit, `@WebMvcTest`, Spring WS Test, gRPC in-process, Spring GraphQL Test, Testcontainers, Newman** | Tests unitaires et de couche web ; tests d'intégration par protocole ; PostgreSQL et RabbitMQ réels avec Testcontainers ; collection Postman rejouée par Newman | Vérifier chaque protocole et la persistance dans des conditions proches de la production |
| **GitHub Actions + GitHub Projects** | La CI construit et teste chaque service à chaque PR, puis construit les images Docker ; le backlog (`backlog.json`) est synchronisé vers les issues et le tableau Kanban | Intégration continue et suivi Scrum traçable (branche, PR et commits par tâche) |


### 3.9 Images Docker allégées et Compose durci (US-044, US-049)

**Images.** L'image d'exécution est passée de `eclipse-temurin:17-jre-jammy` (Ubuntu) à `eclipse-temurin:17-jre-alpine`. Le jar Spring Boot est extrait en couches (`-Djarmode=tools extract --layers`) : dépendances, loader, dépendances SNAPSHOT et code applicatif sont copiés dans quatre couches Docker distinctes. Modifier le code ne reconstruit et ne retransfère plus que la dernière couche (environ 200 Ko), au lieu d'un jar de 60 Mo. Les fichiers de l'application appartiennent à root : le processus, lancé sous l'utilisateur `app`, ne peut pas les modifier.

Tailles mesurées le 07/12/2026 avec `docker image inspect`, même code, avant (`develop`) et après le changement :

| Service | Avant (Jammy, jar unique) | Après (Alpine, couches) | Gain |
|---|---:|---:|---:|
| asset-service | 545 Mo | 438 Mo | −20 % |
| audit-service | 553 Mo | 444 Mo | −20 % |
| gateway | 476 Mo | 367 Mo | −23 % |
| maintenance-service | 530 Mo | 422 Mo | −20 % |
| notification-service | 532 Mo | 423 Mo | −20 % |
| reporting-service | 541 Mo | 432 Mo | −20 % |
| warranty-service | 492 Mo | 383 Mo | −22 % |
| **Total** | **3 669 Mo** | **2 909 Mo** | **−760 Mo (−21 %)** |

**Compose.** Chaque conteneur a une limite de CPU et de mémoire (services Java : 1 CPU et 768 Mo, la JVM prenant au plus 75 % pour son tas ; PostgreSQL : 0,5 CPU et 256 Mo ; Keycloak : 1,5 CPU et 1,25 Go). Stack complète lancée avec ces limites : tous les conteneurs `healthy`, aucun redémarrage ni arrêt pour manque de mémoire ; le service le plus gourmand (Asset Service) utilise 372 Mo sur 768 Mo. Les bases ne publient plus de port sur l'hôte : elles ne sont joignables que par leur service, et le fichier `docker-compose.dev.yml` les ouvre sur `127.0.0.1` pour psql ou DBeaver. `docker compose config` ne signale aucun avertissement.

---

## 4. Qui a fait quoi

Chaque membre est responsable d'un service et a participé aux tâches communes : Gateway, tests, Docker et documentation. Source : [backlog.json](../backlog/backlog.json), détail tâche par tâche dans [CONTRIBUTIONS.md](../backlog/sprint2/CONTRIBUTIONS.md). Chaque tâche est reliée à sa branche, sa Pull Request et ses commits : la contribution de chacun est visible dans l'historique Git.

| Membre | Rôle | Ce qu'il a fait | Mots-clés |
|---|---|---|---|
| **Mohamed Triki** | Maintenance Service (gRPC), intégration et plateforme | Contrat `.proto` versionné ; RPC unaires (créer une demande, planifier, changer le statut) et **streaming** du statut ; codes gRPC et deadlines ; Resilience4j (timeout, retry, circuit breaker, repli) ; migration H2 → PostgreSQL ; Dockerfiles et Docker Compose ; CI GitHub Actions ; Prometheus et Grafana ; Jaeger ; Notification Service, RabbitMQ et outbox ; escalade des tickets ; Keycloak ; front-end React et portail employé ; **Audit Service** (Event Sourcing, chaîne SHA-256, SOAP signé) ; **Reporting Service** (CQRS, GraphQL, replay gRPC) ; données de démonstration | gRPC unaire · streaming · deadlines · Resilience4j · PostgreSQL · Flyway · Docker Compose · CI · Prometheus · Grafana · Jaeger · RabbitMQ · outbox · Keycloak · React · Event Sourcing · CQRS · GraphQL |
| **Omar Ezzeddine** | API Gateway | Spring Cloud Gateway : routes REST et SOAP, CORS, Swagger exposé via la Gateway ; timeouts et circuit breaker avec repli **503** ; erreurs homogènes en Problem Details ; journal des requêtes ; tests des routes ; correctif de la panne en cascade (BUG-002, avec Mohamed) ; tests d'intégration par style de service ; collection Postman et scripts curl / grpcurl | API Gateway · routage · CORS · Swagger · circuit breaker · repli 503 · Problem Details · journalisation · Postman |
| **Ibrahim Ben Abdallah** | Warranty Service (SOAP) | Contrat **XSD contract-first** et WSDL ; opérations `CheckWarranty`, `GetWarrantyDetails`, `RegisterWarranty`, `ListExpiringWarranties` ; **SOAP Faults** métier ; intercepteurs de validation et de journalisation ; garantie enregistrée à la création d'un équipement ; Newman en CI ; script de démo de panne ; contrats regroupés dans `docs/contracts` ; tests d'intégration PostgreSQL (Testcontainers) ; notifications en temps réel dans le front-end | SOAP · XSD · WSDL · SOAP Fault · contract-first · intercepteurs · contrats · Newman · Testcontainers · démo de panne |
| **Yessine Koubaa** | Asset Service (REST) | CRUD équipements et employés, affectations et historique ; validation et erreurs centralisées (RFC 7807) ; orchestration REST → SOAP (garantie) et REST → gRPC (maintenance) ; déclaration de panne de bout en bout ; verrouillage optimiste et **ETag** ; OpenAPI ; tests `@WebMvcTest` ; guide API pour le front-end ; recommandation d'équipements disponibles | REST · CRUD · OpenAPI · orchestration SOAP/gRPC · Problem Details · ETag · verrouillage optimiste · WebMvcTest · recommandations |

### Branches et Pull Requests

| Membre | Branches principales | Exemples de PR fusionnées |
|---|---|---|
| **Mohamed Triki** | `feature/maintenance-grpc`, `feature/resilience4j`, `feature/database-postgresql`, `feature/monitoring`, `feature/notification-service`, `feature/transactional-outbox`, `feature/keycloak-auth`, `feature/frontend`, `feature/US-077-reporting-service` | #1 service gRPC et `.proto` · #7 PostgreSQL · #130 supervision RabbitMQ · #138 pagination (US-012) |
| **Omar Ezzeddine** | `feature/api-gateway` | #4 Gateway et routage SOAP · #32 résilience et erreurs de la Gateway, tests (US-038) |
| **Ibrahim Ben Abdallah** | `feature/warranty-soap`, `feature/asset-register-warranty`, `feature/warranty-expiring-list`, `feature/demo-resilience`, `feature/newman`, `docs/us-037-contracts`, `feature/us-041-postgresql-testcontainers` | #2 service SOAP et XSD · #21 opérations SOAP · #139 contrats (US-037) · #140 Testcontainers (US-041) |
| **Yessine Koubaa** | `feature/asset-service`, `feature/services-integration` | #5 service REST · #19 ETag et OpenAPI (US-057) · #20 tests WebMvc · #25 recommandations · #142 README Asset (US-033) |

### Avancement (au 03/12/2026)

Équipe : **71 tâches terminées sur 80 (89 %)**, 288 points sur 323 (89 %). Le travail minimum exigé par le sujet est terminé à 87 % ; il reste surtout les tâches communes de fin de projet (README, rapport, soutenance).

| Membre | Travail minimum terminé | Avancement | Innovation (épic EP-11) | Reste à faire |
|---|---:|---:|---|---|
| Mohamed Triki | 26 / 30 | 93 % | 17 tâches (dont Audit et Reporting) | US-033, US-034, US-035 (communes), BUG-002 (en revue) |
| Yessine Koubaa | 22 / 25 | 93 % | 1 tâche (recommandations) | US-033, US-034, US-035 (communes) |
| Ibrahim Ben Abdallah | 24 / 28 | 89 % | 2 tâches (Testcontainers, notifications temps réel) | communes + US-056 (schéma d'architecture) |
| Omar Ezzeddine | 15 / 22 | 64 % | — | communes + US-044, US-049, US-051 (Docker) |

### Qui présente quoi à la soutenance (10/12/2026)

Chaque membre présente et défend la partie qu'il a réalisée ; les questions individuelles portent d'abord sur elle.

| Temps | Membre | Partie présentée | Démonstration en direct |
|---|---|---|---|
| 2 min | Mohamed Triki | Problème, architecture, choix des protocoles | `docker compose up`, Grafana : tous les services UP |
| 3 min | Yessine Koubaa | Asset Service (REST) : ressources, codes HTTP, validation, OpenAPI, ETag | Swagger via la Gateway ; inventaire du parc tunisien dans le front-end ; erreur 400 / 404 / 409 |
| 3 min | Ibrahim Ben Abdallah | Warranty Service (SOAP) : XSD avant le code, WSDL, SOAP Fault | WSDL via la Gateway ; `CheckWarranty` ; Fault `WARRANTY_NOT_FOUND` (AST-005) |
| 3 min | Mohamed Triki | Maintenance (gRPC) : unaire, streaming, statuts, deadline ; Audit et Reporting | Panne de bout en bout REST → SOAP → gRPC, suivi en direct, 409 sur une transition interdite ; tableau de bord GraphQL |
| 3 min | Omar Ezzeddine | Gateway et résilience : routage, CORS, circuit breaker, repli 503 | `docker compose stop warranty-service` : déclaration acceptée (repli `UNKNOWN`), circuit OPEN puis CLOSED dans Grafana |
| 1 min | Tous | Difficultés, limites, pistes | — |

---

## Conformité à l'énoncé et à la grille d'évaluation

| Critère (points) | Ce que l'énoncé demande | Où le trouver dans AssetPilot |
|---|---|---|
| 1. Conception (3) | Sujet riche, services autonomes, protocoles justifiés, schéma exact | Sections 1 et 2 : 6 services métier + Gateway, une base par service, tableau des protocoles, figure A |
| 2. REST (3) | URI et verbes, codes HTTP, validation, `@RestControllerAdvice`, OpenAPI, `/api/v1` | Asset Service (§3.2), [openapi.yaml](../openapi/openapi.yaml), Swagger via la Gateway |
| 3. gRPC (2,5) | `.proto` versionné, RPC unaire et streaming, statuts, deadline | Maintenance (§3.4) : package `v1`, `TrackInterventionStatus` en streaming, `FAILED_PRECONDITION` / `NOT_FOUND`, deadline de 3 s ; aussi Notification et Audit |
| 4. SOAP (2,5) | XSD avant le code, WSDL, ≥ 2 opérations, SOAP Fault | Warranty (§3.3) : 4 opérations, Fault `WARRANTY_NOT_FOUND` (cas 3) ; Audit : export SOAP signé |
| 5. Docker (3) | Dockerfiles multi-stage, Compose complet, une seule commande | Un Dockerfile multi-stage par service (JRE Alpine, jar en couches) ; `docker-compose.yml` : réseaux, volumes, healthchecks, `depends_on: service_healthy`, limites CPU / mémoire, bases non exposées ; cas 0 |
| 6. Cloud-native et résilience (3) | Config externalisée, sans état, Actuator, logs ; timeout, retry ou CB avec repli démontrés | `.env` / variables d'environnement, Actuator ; Resilience4j démontré par une panne réelle (cas réel tunisien, cas 4 et 5) |
| 7. Code et tests (1,5) | Couches, tests unitaires et d'intégration, historique Git de chacun | Tests par protocole (WebMvc, Spring WS, gRPC in-process, GraphQL), Testcontainers, Newman en CI ; une branche et une PR par tâche |
| 8. Documentation et soutenance (1,5) | README complet, rapport, démo fluide | [README](../../README.md) (lancement, ports, exemples), ce rapport, plan de soutenance ci-dessus |
| Bonus (+2) | Démontrés, pas seulement mentionnés | RabbitMQ (cas 6), JWT Keycloak sur la Gateway (activé par défaut : connexion du compte `demo` puis d'un administrateur), traçage Jaeger (cas 7), CI GitHub Actions, Testcontainers |

**Données de démonstration.** Au premier `docker compose up` (ou après `docker compose down -v`), les bases sont vides et les services chargent le parc de la PME tunisienne. Il compte 25 équipements avec leurs contrats de garantie, dont trois qui expirent dans moins de 30 jours. S'y ajoutent 15 employés répartis entre le siège du Lac 2, Sfax, Sousse et Radès, et 13 affectations, dont une restituée. Quatre tickets de maintenance passent par le vrai parcours SOAP → gRPC → RabbitMQ. Les membres de l'équipe sont administrateurs ; le compte `demo` est un employé qui utilise le portail.

## 5. Cas réels : démonstrations et captures

Tous les cas ci-dessous ont été joués sur la stack lancée par `docker compose up`. Chaque appel passe par l'API Gateway (`http://localhost:8083`).
Les sorties terminal complètes sont dans [captures/](captures/) ; pour tout rejouer : `./scripts/rapport/captures.sh`.

### Cas 0 — La stack démarre et tout est au vert

**Contexte.** `docker compose up -d --build` démarre 7 services, 6 bases PostgreSQL et l'infrastructure (RabbitMQ, Keycloak, Prometheus, Grafana, Jaeger, MailHog).
**Ce qu'on observe.** Dans Grafana, le panneau « État des services » montre les 5 services **UP**. Le tableau complet affiche le trafic, les erreurs, la latence p95, l'état des circuit breakers et les files RabbitMQ.

![État nominal des services dans Grafana](captures/00-grafana-etat-nominal.png)
*Figure 1 — Grafana, 25/11 : Gateway, Asset, Warranty et Maintenance **UP** ; les deux circuit breakers de l'Asset Service (`maintenance`, `warranty`) sont **CLOSED** ; aucune erreur 5xx.*

![Trafic par service dans Grafana](captures/00-grafana-trafic.png)
*Figure 2 — Grafana, 26/11 à 12:32:50 : les requêtes par seconde de chaque service. Le pic correspond à des appels de la démo qui traversent Gateway → Asset → Warranty.*

![Tableau Grafana AssetPilot](captures/00-grafana-tableau.png)
*Figure 3 — Le tableau complet « AssetPilot — Vue d'ensemble des services », avec le Notification Service et les panneaux RabbitMQ.*

![Swagger via la Gateway](captures/00-swagger-gateway.png)
*Figure 4 — Documentation OpenAPI de l'Asset Service, servie par la Gateway.*

Preuve terminal : [00-stack.txt](captures/00-stack.txt).

### Cas 0 bis — L'interface web au-dessus des services

**Contexte.** Le front-end React (`http://localhost:5173`) ne parle qu'à la Gateway. Chaque écran correspond à un service.
**Ce qu'on observe.** L'inventaire et les statuts viennent de l'Asset Service (REST) : un équipement passe « En maintenance » quand une intervention gRPC est ouverte. Les affectations gardent l'historique. L'écran Interventions relit l'état des interventions en direct, depuis le Maintenance Service (gRPC).

![Écran Équipements](captures/10-front-equipements.png)
*Figure 5 — Équipements : recherche, filtres par statut et type, tri et pagination (US-012). AST-001, 003, 004 et 005 sont « En maintenance » après des déclarations de panne.*

![Écran Employés](captures/11-front-employes.png)
*Figure 6 — Employés (CRUD Employee, US-009).*

![Écran Affectations](captures/12-front-affectations.png)
*Figure 7 — Affectations : AST-001 est confié à Amine Gharbi, affectation active et restituable (US-010).*

![Écran Interventions](captures/13-front-interventions.png)
*Figure 8 — Interventions : ouverture par identifiant et suivi de l'état relu sur le Maintenance Service.*

### Cas réel — Une entreprise tunisienne : de l'achat d'un portable à la panne serveur

**Contexte.** Une entreprise tunisienne (fictive) a son siège à Tunis (Lac 2) et une agence à Sfax. Le service IT du siège gère tout le parc avec AssetPilot. Le scénario a été joué le 02/12/2026 sur la stack Docker, avec `scripts/rapport/scenario-tunisie.sh`. Chaque requête et sa réponse sont enregistrées dans `captures/tn-*.txt`.

| Étape | Ce qui se passe | Services et protocoles | Résultat réel |
|---|---|---|---|
| 1 | Le service IT reçoit un **HP ProBook 450 G10** pour l'agence de Sfax, avec un contrat de garantie de 2 ans signé chez un distributeur de Tunis | Gateway → Asset (REST) → Warranty (SOAP `RegisterWarranty`) | 201, équipement `AST-TN-1845` ; garantie `ACTIVE` jusqu'au 14/09/2028 |
| 2 | Une nouvelle comptable, **Rania Trabelsi**, rejoint l'agence de Sfax | Asset (REST) | 201 |
| 3 | Le portable lui est affecté | Asset (REST) | 201, équipement `ASSIGNED` |
| 4 | Après une **coupure d'électricité** à Sfax, l'écran reste noir au démarrage. La panne est déclarée, avec une intervention demain à 09:00 (heure de Tunis) | Asset → Warranty (SOAP `CheckWarranty`) → Maintenance (gRPC `CreateMaintenanceRequest`, `ScheduleIntervention`) | 201 : garantie couverte, intervention `SCHEDULED`, équipement `IN_MAINTENANCE` |
| 5a | Le technicien tente de clôturer directement | Maintenance (gRPC) | **409** : `Transition interdite : SCHEDULED -> COMPLETED` (`FAILED_PRECONDITION`) |
| 5b | Il prend l'intervention, répare, puis la clôture | Maintenance (gRPC `UpdateInterventionStatus`) → RabbitMQ → Notification | 200 puis 200 ; l'équipement redevient `ASSIGNED` ; le service IT reçoit « Intervention planifiée », « Intervention terminée »… et les emails correspondants |
| 6 | Le serveur du Warranty Service tombe pendant que l'agence déclare un clavier défaillant | Resilience4j (retry, circuit breaker, repli) | Déclaration acceptée, garantie `UNKNOWN` ; circuit `warranty` OPEN puis CLOSED au redémarrage |

![Inventaire avec le nouveau portable](captures/tn-10-front-equipements.png)
*Figure 9 — Inventaire : le portable `AST-TN-1845` de l'agence de Sfax est « En maintenance » après la déclaration de panne.*

![Garantie vérifiée par SOAP](captures/tn-11-front-equipement-detail.png)
*Figure 10 — Onglet Garantie : réponse du Warranty Service (SOAP), garantie `Active` jusqu'au 14 sept. 2028 chez le distributeur de Tunis.*

![Fiche de l'employée](captures/tn-12-front-employee.png)
*Figure 11 — Rania Trabelsi, comptable à l'agence de Sfax, et son affectation active.*

![Intervention terminée](captures/tn-13-front-intervention.png)
*Figure 12 — L'intervention planifiée le 3 déc. à 09:00 est terminée. Le suivi en temps réel est alimenté par le streaming gRPC (relayé en SSE), et la discussion avec le service IT passe par le Notification Service.*

![Trace Jaeger de la déclaration](captures/tn-30-jaeger-trace.png)
*Figure 13 — Jaeger : une seule déclaration de panne traverse **5 services** (24 spans, 404 ms) : Gateway → Asset → Warranty (SOAP) → Maintenance (gRPC) → Notification.*

![Emails envoyés au service IT](captures/tn-31-mailhog.png)
*Figure 14 — MailHog : emails « Nouvelle demande de maintenance » et « Intervention terminée » envoyés au service IT.*

#### L'incident : le serveur du Warranty Service tombe

`docker compose stop warranty-service` simule la panne du serveur. L'agence de Sfax continue de déclarer des pannes.

![Warranty Service DOWN](captures/tn-20-grafana-panne-etat.png)
*Figure 15 — Grafana : `warranty-service` est **DOWN**, les quatre autres services restent UP.*

![Circuits pendant la panne](captures/tn-24-grafana-circuits-etat.png)
*Figure 16 — Le circuit `warranty` de l'Asset Service est passé OPEN, puis teste le retour en **HALF_OPEN**. Les circuits de la Gateway (`assetService`, `warrantyService`) restent CLOSED : la panne ne se propage pas.*

![Historique des circuits pendant la panne](captures/tn-21-grafana-panne-circuit.png)
*Figure 17 — Historique : CLOSED (vert) → OPEN (rouge) → HALF_OPEN (orange).*

![Retries et appels refusés](captures/tn-22-grafana-panne-repli.png)
*Figure 18 — Les retries `warranty`, puis les appels refusés par le circuit ouvert : le repli est immédiat.*

![Retour à la normale](captures/tn-23-grafana-retour.png)
*Figure 19 — Après le redémarrage : HALF_OPEN → CLOSED, la garantie est de nouveau vérifiée (`ACTIVE`).*

![Tableau complet après l'incident](captures/tn-32-grafana-tableau.png)
*Figure 20 — Le tableau complet après l'incident : tous les services UP et tous les circuits CLOSED.*

#### Ce que ce cas réel nous a appris : une panne en cascade corrigée

La première fois que nous avons joué l'incident, **toutes** les déclarations recevaient 503, alors que l'Asset Service appliquait bien son repli ([tn-06-incident.txt](captures/tn-06-incident.txt), [tn-07-asset-direct.txt](captures/tn-07-asset-direct.txt)).

- **Cause.** Le circuit breaker de la Gateway n'avait pas de *time limiter* configuré. Resilience4j coupait donc chaque appel au bout de **1 s**, sa valeur par défaut. Or, quand le serveur de garanties est injoignable, le premier appel de l'Asset Service prend quelques secondes : résolution DNS du conteneur arrêté, puis trois tentatives avec backoff, avant le repli.
- **Effet.** La Gateway répondait 503 au bout de 1 s, alors que la déclaration était bien créée : un client qui réessaie crée un doublon. Elle comptait aussi ces coupures comme des échecs de l'Asset Service : après 5 coupures, **son propre circuit s'ouvrait** et toute l'API était refusée pendant 10 s. La panne d'un seul service se propageait à tous les autres.
- **Correctif (PR #146).** Time limiter de 15 s pour la route Asset, délai de lecture porté à 15 s, et un test qui reproduit le problème (`GatewayTimeoutTest` : 503 avant, 200 après).

| Warranty Service arrêté | Avant le correctif | Après le correctif |
|---|---|---|
| Déclarations 1 à 5 | 503 en ~1,0 s | **201** (7,4 s puis 4,8 s, le temps que le circuit s'ouvre) |
| Déclaration 6 | 503 en 14 ms : circuit de la **Gateway** ouvert, toute l'API refusée | **201 en 61 ms** : circuit `warranty` de l'Asset Service ouvert, garantie `UNKNOWN` |

Preuve : [tn-08-incident-apres-correctif.txt](captures/tn-08-incident-apres-correctif.txt). Cette leçon justifie la règle : **le délai d'un appelant doit toujours être plus long que le pire cas de l'appelé, repli compris.**

### Cas 1 — Déclarer une panne de bout en bout (REST → SOAP → gRPC)

**Contexte.** Un agent IT déclare une panne sur l'équipement 1 avec une date d'intervention.
**Déroulement.** `POST /api/v1/equipments/1/maintenance-requests` arrive à la Gateway, qui le route vers l'Asset Service. Celui-ci vérifie la garantie par **SOAP** (`CheckWarranty`), crée la demande, puis planifie l'intervention par **gRPC** (`CreateMaintenanceRequest`, `ScheduleIntervention`).
**Résultat attendu.** HTTP **201** avec la couverture de garantie, la demande et l'intervention `SCHEDULED`. L'équipement passe `IN_MAINTENANCE`.
**Ce que ça prouve.** Les trois protocoles coopèrent dans un même parcours métier.

Preuve : [01-panne-nominale.txt](captures/01-panne-nominale.txt) · trace correspondante : figure 13 (cas réel tunisien).

### Cas 2 — Une règle métier gRPC refusée proprement

**Contexte.** On tente de passer une intervention de `SCHEDULED` à `COMPLETED` sans passer par `IN_PROGRESS`.
**Résultat attendu.** Le Maintenance Service renvoie le statut gRPC **`FAILED_PRECONDITION`**, que l'Asset Service traduit en HTTP **409** au format Problem Details. La transition `SCHEDULED → IN_PROGRESS`, elle, est acceptée (200). Une intervention inconnue donne gRPC `NOT_FOUND`, traduit en HTTP **404**.
**Ce que ça prouve.** Les erreurs gRPC sont typées et correspondent à des codes HTTP cohérents pour le client.

Preuves : [02-grpc-transition-refusee.txt](captures/02-grpc-transition-refusee.txt) · [02-grpc-intervention-inconnue.txt](captures/02-grpc-intervention-inconnue.txt).

### Cas 3 — SOAP Fault métier

**Contexte.** On demande, via la Gateway, les détails de garantie d'un équipement qui n'en a pas (`AST-999`).
**Résultat.** Le Warranty Service renvoie un **SOAP Fault** (HTTP 500, comme le prévoit SOAP 1.1) : `faultcode` `SOAP-ENV:Client`, `faultstring` `WARRANTY_NOT_FOUND`, et dans `<detail>` un élément `ServiceFault` défini dans le XSD (`errorCode`, `errorMessage`, `assetId`, `timestamp`). Le WSDL est publié via la Gateway (`/ws/warranties.wsdl`).
**Ce que ça prouve.** Le contrat SOAP couvre aussi les erreurs (contract-first).
**Problème trouvé et corrigé.** Au premier essai, la Gateway remplaçait ce Fault par un 503 générique : sa route `/ws` considérait tout HTTP 500 comme une panne. Après le correctif (PR #146), le Fault arrive intact, même après 7 appels en erreur, et le circuit ne s'ouvre plus sur des erreurs métier.

Preuves : [03-soap-fault.txt](captures/03-soap-fault.txt) · [03-soap-wsdl.txt](captures/03-soap-wsdl.txt).

### Cas 4 — Échec : le Warranty Service est en panne

Ce cas est détaillé dans le **cas réel tunisien** (figures 15 à 20) : les déclarations sont acceptées avec une garantie `UNKNOWN`, le circuit `warranty` passe OPEN puis HALF_OPEN puis CLOSED, et Grafana montre la panne en direct. Il a été rejoué une seconde fois de façon automatique, sur l'équipement AST-002 : 201 avec repli `UNKNOWN`, puis circuit `warranty` OPEN dans `/actuator/circuitbreakers`.

Preuves : [04-warranty-down.txt](captures/04-warranty-down.txt) · [04-warranty-retour.txt](captures/04-warranty-retour.txt).

### Cas 5 — Échec : l'Asset Service est en panne, la Gateway répond proprement

**Contexte.** `docker compose stop asset-service`, puis `GET /api/v1/equipments` via la Gateway.
**Ce qu'on observe.** Pas de page d'erreur brute ni d'attente interminable : la Gateway répond **503** au format Problem Details (`"title": "Service Unavailable"`, avec un `traceId`), grâce à son circuit breaker et à son repli. Grafana montre `asset-service` DOWN, les autres services restant UP. Après le redémarrage, l'appel repasse en 200.

![Asset Service down](captures/05-grafana-asset-down.png)
*Figure 21 — Grafana : `asset-service` est DOWN, la Gateway et les autres services restent UP.*

Preuves : [05-gateway-503.txt](captures/05-gateway-503.txt) · [05-gateway-retour.txt](captures/05-gateway-retour.txt).

### Cas 6 — Échec : le Notification Service est arrêté, aucun message n'est perdu

**Contexte.** `docker compose stop notification-service`, puis 5 pannes déclarées (`scripts/demo-notifications.sh`).
**Ce qu'on observe.** Les 5 déclarations réussissent (201) : elles ne dépendent pas du Notification Service. Les événements, publiés par l'**outbox** transactionnelle, **s'accumulent** dans la file RabbitMQ `notification-service.events` (5 messages en attente). Au redémarrage, la file se vide, et le service IT passe de 53 à 58 notifications non lues : **les 5 sont livrées**.

![File RabbitMQ](captures/06-grafana-rabbitmq-file.png)
*Figure 22 — Messages en attente par file : `notification-service.events` (en bleu) monte à 5 pendant l'arrêt du service, puis redescend à 0 à son redémarrage.*

![Débit RabbitMQ](captures/06-grafana-rabbitmq-debit.png)
*Figure 23 — Débit des messages et nombre de consommateurs par file.*

Preuve : [06-rabbitmq-notifications.txt](captures/06-rabbitmq-notifications.txt).

### Cas 7 — Suivre une requête à travers les services, et les emails envoyés

**Traçage.** Jaeger affiche la trace complète d'une déclaration de panne (figure 13 du cas tunisien : 5 services, 24 spans). La liste des traces récentes permet de retrouver n'importe quelle requête, et le même identifiant (`traceId`) figure dans les logs et dans les réponses d'erreur de la Gateway.
**Emails.** Le déclenchement des alertes d'expiration de garantie (`POST /api/v1/equipments/warranty-expiring/alerts`, HTTP 200) envoie des emails, visibles dans MailHog.

![Traces Jaeger](captures/07-jaeger-traces.png)
*Figure 24 — Jaeger : traces récentes de l'Asset Service.*

![Emails MailHog](captures/07-mailhog-emails.png)
*Figure 25 — MailHog : emails envoyés par le Notification Service.*

Preuve : [07-alertes-garantie.txt](captures/07-alertes-garantie.txt).

### Cas 8 — Journal d'audit et tableau de bord (démonstration en direct)

**Contexte.** Les événements des cas précédents (affectations, pannes, interventions) ont été journalisés par l'Audit Service et projetés par le Reporting Service.
**Déroulement prévu à la soutenance.**

1. `grpcurl -plaintext -d '{"subject":"AST-009"}' localhost:9093 assetpilot.audit.v1.AuditService/QueryAuditTrail` : l'historique complet d'un portable (affectation, panne, intervention terminée), dans l'ordre et avec l'acteur.
2. `grpcurl -plaintext localhost:9093 assetpilot.audit.v1.AuditService/VerifyChain` : la chaîne est valide.
3. `POST /api/v1/equipments/warranty-expiring/alerts` (sinon, la tâche planifiée US-072 s'en charge), puis la requête GraphQL `dashboard` via la Gateway (`POST /graphql`) : les 25 équipements du parc, KPI des interventions (4 demandes, dont 1 terminée), garanties qui expirent sous 30 jours (AST-008 dans 12 jours, AST-019 dans 18, AST-012 dans 25).
4. Mutation `rebuildProjections` : les read models sont vidés puis reconstruits par replay gRPC du journal. La requête `dashboard` relancée donne le même résultat.

**Ce que ça prouve.** Le journal est la source de vérité, et le tableau de bord n'est qu'une vue reconstructible (CQRS). Le même événement sert à trois consommateurs indépendants (notification, audit, reporting) sans que le producteur les connaisse. Les tests automatiques couvrent les mêmes propriétés : falsification détectée (`AuditLedgerTest`), reconstruction identique sur PostgreSQL réel (`RebuildIntegrationTest`).

---

## 6. Difficultés, limites et pistes d'amélioration

### Difficultés rencontrées

| Difficulté | Ce qui se passait | Solution retenue |
|---|---|---|
| **Délais en cascade** (découvert en jouant le cas réel) | La Gateway coupait à 1 s alors que le repli de l'Asset Service prend quelques secondes : 503 pour tout le monde, puis circuit de la Gateway ouvert | Time limiter et délai de lecture de la Gateway plus longs que le pire cas de l'Asset Service ; test de non-régression (PR #146) |
| **SOAP Faults masqués** (découvert en jouant le cas 3) | En SOAP 1.1, un Fault métier est renvoyé en HTTP 500 ; la route `/ws` de la Gateway le prenait pour une panne et renvoyait un 503 générique | Seuls 502, 504, les connexions refusées et les délais dépassés comptent comme des pannes ; test de non-régression (PR #146) |
| **Premier appel « à froid »** | Juste après `docker compose up`, le premier appel gRPC peut dépasser la deadline de 3 s (`DEADLINE_EXCEEDED`, HTTP 504) | La deadline joue son rôle et l'erreur est propre ; avant la démo, on préchauffe les services (étape 0 du scénario) |
| **Ne perdre aucun événement** | Publier dans RabbitMQ après la transaction peut perdre un événement si le service tombe entre les deux | Outbox transactionnelle relayée vers RabbitMQ, avec file de rejet (DLQ) |
| **Événement reçu deux fois** | RabbitMQ garantit « au moins une fois » ; un replay du journal renvoie aussi des événements déjà vus | Consommateurs idempotents : chaque `eventId` n'est appliqué qu'une fois (audit, reporting) |
| **Dépendance absente en production seulement** | Le Reporting Service passait ses tests, mais ne démarrait pas dans Docker : le client gRPC référence `InProcessChannelBuilder`, sorti de `grpc-core` depuis gRPC 1.58, et `grpc-inprocess` n'était déclaré que pour les tests | Dépendance en portée compile (comme dans l'Asset Service) ; vérifié en lançant la vraie stack, pas seulement les tests |
| **Identifiants différents d'un service à l'autre** | Le Reporting Service attendait un identifiant numérique de demande de maintenance, alors que le Maintenance Service envoie un UUID : les KPI d'intervention restaient à zéro | Identifiant traité comme une chaîne dans le read model ; tests réécrits avec des UUID comme en production |
| **Traduire les erreurs entre protocoles** | Un SOAP Fault ou un statut gRPC doit devenir un code HTTP compréhensible | Correspondance centralisée : `NOT_FOUND` → 404, `FAILED_PRECONDITION` → 409, `DEADLINE_EXCEEDED` → 504, indisponible → 503, au format Problem Details |
| **Données perdues au redémarrage** | Les bases H2 en mémoire étaient vidées à chaque redémarrage Docker (BUG-001) | Une base PostgreSQL par service, avec un volume Docker et des migrations Flyway |
| **Démarrage ordonné** | Un service démarré avant sa base ou RabbitMQ échouait ; des événements de démo partaient avant que les files existent | Healthchecks et `depends_on: condition: service_healthy` ; l'Asset Service attend que les consommateurs aient déclaré leurs files |
| **Encodage sous Windows** | Les accents des corps JSON passés à `curl` en argument depuis Git Bash étaient abîmés (HTTP 400) | Corps envoyés depuis un fichier UTF-8 (`--data-binary @fichier`) dans les scripts de démo |

### Limites

- Une seule instance par service : pas de répartition de charge ni de haute disponibilité.
- Comptes Keycloak de développement (mot de passe = prénom), realm réimporté à chaque recréation du conteneur : en production, mots de passe forts et base Keycloak persistante.
- Côté service IT, la liste de tous les tickets n'a pas d'écran dédié : on suit les interventions ouvertes depuis le navigateur, le portail employé (« mes tickets ») et les KPI du tableau de bord GraphQL.
- La clé de signature du journal d'audit est une clé de démonstration embarquée ; en production, elle viendrait d'un coffre de secrets.
- Pas de déploiement Kubernetes ni d'alerting automatique.

### Pistes d'amélioration

- **Application mobile** (en préparation) : elle consommera la même Gateway, en REST pour les actions (déclarer une panne, suivre un ticket) et en GraphQL pour le tableau de bord, sans nouveau service.
- Kubernetes : plusieurs réplicas, probes de vie et de disponibilité, mise à l'échelle automatique.
- Alertes Prometheus (service DOWN, circuit OPEN) envoyées au service IT.
- Borner le repli de garantie côté Asset Service (time limiter global sur l'appel SOAP), pour que la première réponse pendant une panne arrive en moins de 3 s.
- Tests de contrat (Pact) entre l'Asset Service et ses fournisseurs, et tests de charge pour régler les seuils des circuit breakers sur des mesures réelles.

## 7. Conclusion

AssetPilot couvre le besoin de départ. Une PME suit son parc, ses garanties et ses pannes, et une panne d'un composant ne bloque pas les autres : quand le système de garanties tombe, l'agence de Sfax déclare quand même sa panne, et le circuit se referme seul au retour du service.

Le projet utilise chaque style là où il apporte quelque chose. REST sert les clients web et mobiles, SOAP le partenaire fournisseur avec un contrat strict, gRPC les échanges internes rapides et le suivi en flux continu. Les événements RabbitMQ portent tout ce qui peut attendre. Les deux derniers services, l'audit infalsifiable et le tableau de bord CQRS, se sont ajoutés sans modifier les producteurs d'événements, ce qui montre que le découpage tient.

Ce que nous retenons surtout, ce sont les problèmes découverts en jouant de vrais scénarios plutôt qu'en lisant le code : la panne en cascade de la Gateway, le SOAP Fault masqué, l'identifiant de type différent d'un service à l'autre. Chaque fois, la correction s'accompagne d'un test qui reproduit le problème. La suite naturelle est l'application mobile au-dessus de la même Gateway, puis un déploiement Kubernetes.
