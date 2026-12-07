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

Sur les sept services, les images passent de 3 669 Mo à 2 909 Mo (**−21 %**, détail en annexe C).

**Compose.** Limites de CPU et de mémoire sur chaque conteneur (services Java : 1 CPU et 768 Mo ; PostgreSQL : 0,5 CPU et 256 Mo). Avec ces limites, toute la stack est `healthy`, sans redémarrage ni arrêt pour manque de mémoire (au plus 372 Mo sur 768 Mo). Les bases ne sont plus exposées sur l'hôte, sauf avec `docker-compose.dev.yml` (sur `127.0.0.1`).

---

## 4. Qui a fait quoi

Chaque membre est responsable d'un service et a participé aux tâches communes : Gateway, tests, Docker et documentation. Source : [backlog.json](../backlog/backlog.json), détail tâche par tâche dans [CONTRIBUTIONS.md](../backlog/sprint2/CONTRIBUTIONS.md). Chaque tâche est reliée à sa branche, sa Pull Request et ses commits : la contribution de chacun est visible dans l'historique Git.

| Membre | Rôle | Ce qu'il a fait |
|---|---|---|
| **Mohamed Triki** | Maintenance Service (gRPC), intégration et plateforme | Contrat `.proto` versionné ; RPC unaires (créer une demande, planifier, changer le statut) et **streaming** du statut ; codes gRPC et deadlines ; Resilience4j (timeout, retry, circuit breaker, repli) ; migration H2 → PostgreSQL ; Dockerfiles et Docker Compose ; CI GitHub Actions ; Prometheus et Grafana ; Jaeger ; Notification Service, RabbitMQ et outbox ; escalade des tickets ; Keycloak ; front-end React et portail employé ; **Audit Service** (Event Sourcing, chaîne SHA-256, SOAP signé) ; **Reporting Service** (CQRS, GraphQL, replay gRPC) ; données de démonstration |
| **Omar Ezzeddine** | API Gateway | Spring Cloud Gateway : routes REST et SOAP, CORS, Swagger exposé via la Gateway ; timeouts et circuit breaker avec repli **503** ; erreurs homogènes en Problem Details ; journal des requêtes ; tests des routes ; correctif de la panne en cascade (BUG-002, avec Mohamed) ; tests d'intégration par style de service ; collection Postman et scripts curl / grpcurl |
| **Ibrahim Ben Abdallah** | Warranty Service (SOAP) | Contrat **XSD contract-first** et WSDL ; opérations `CheckWarranty`, `GetWarrantyDetails`, `RegisterWarranty`, `ListExpiringWarranties` ; **SOAP Faults** métier ; intercepteurs de validation et de journalisation ; garantie enregistrée à la création d'un équipement ; Newman en CI ; script de démo de panne ; contrats regroupés dans `docs/contracts` ; tests d'intégration PostgreSQL (Testcontainers) ; notifications en temps réel dans le front-end |
| **Yessine Koubaa** | Asset Service (REST) | CRUD équipements et employés, affectations et historique ; validation et erreurs centralisées (RFC 7807) ; orchestration REST → SOAP (garantie) et REST → gRPC (maintenance) ; déclaration de panne de bout en bout ; verrouillage optimiste et **ETag** ; OpenAPI ; tests `@WebMvcTest` ; guide API pour le front-end ; recommandation d'équipements disponibles |

Branches, Pull Requests et avancement de chacun : [annexe B](ANNEXES.md#annexe-b--traçabilité-du-travail). Plan de la soutenance : [docs/soutenance](../soutenance/SOUTENANCE.md).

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
| 8. Documentation et soutenance (1,5) | README complet, rapport, démo fluide | [README](../../README.md) (lancement, ports, exemples), ce rapport et ses [annexes](ANNEXES.md), [plan de soutenance](../soutenance/SOUTENANCE.md) |
| Bonus (+2) | Démontrés, pas seulement mentionnés | RabbitMQ (cas 6), JWT Keycloak sur la Gateway (activé par défaut : connexion du compte `demo` puis d'un administrateur), traçage Jaeger (cas 7), CI GitHub Actions, Testcontainers |

**Données de démonstration.** Au premier `docker compose up` (ou après `docker compose down -v`), les bases sont vides et les services chargent le parc de la PME tunisienne. Il compte 25 équipements avec leurs contrats de garantie, dont trois qui expirent dans moins de 30 jours. S'y ajoutent 15 employés répartis entre le siège du Lac 2, Sfax, Sousse et Radès, et 13 affectations, dont une restituée. Quatre tickets de maintenance passent par le vrai parcours SOAP → gRPC → RabbitMQ. Les membres de l'équipe sont administrateurs ; le compte `demo` est un employé qui utilise le portail.

## 5. Cas réels : démonstrations et captures

Tous les cas ont été joués sur la stack lancée par `docker compose up`, chaque appel passant par l'API Gateway (`http://localhost:8083`). Ce chapitre en garde l'essentiel ; l'[annexe A](ANNEXES.md#annexe-a--cas-réels--démonstrations-complètes) contient les 25 captures et toutes les preuves (sorties terminal dans [captures/](captures/), rejouables par `./scripts/rapport/captures.sh`).

### Cas 0 — La stack démarre et tout est au vert

`docker compose up -d --build` démarre 7 services, 6 bases PostgreSQL et l'infrastructure. Grafana montre tous les services **UP** et les circuit breakers **CLOSED**.

![État nominal des services dans Grafana](captures/00-grafana-etat-nominal.png)
*Figure 1 — Grafana : services UP, circuits `maintenance` et `warranty` CLOSED, aucune erreur 5xx.*

### Cas réel — Une entreprise tunisienne : de l'achat d'un portable à la panne serveur

Le siège (Tunis, Lac 2) gère le parc de l'agence de Sfax. Scénario joué le 02/12/2026 avec `scripts/rapport/scenario-tunisie.sh` ; chaque requête et sa réponse sont dans `captures/tn-*.txt`.

| Étape | Ce qui se passe | Services et protocoles | Résultat réel |
|---|---|---|---|
| 1 | Le service IT reçoit un **HP ProBook 450 G10** pour l'agence de Sfax, avec un contrat de garantie de 2 ans signé chez un distributeur de Tunis | Gateway → Asset (REST) → Warranty (SOAP `RegisterWarranty`) | 201, équipement `AST-TN-1845` ; garantie `ACTIVE` jusqu'au 14/09/2028 |
| 2 | Une nouvelle comptable, **Rania Trabelsi**, rejoint l'agence de Sfax | Asset (REST) | 201 |
| 3 | Le portable lui est affecté | Asset (REST) | 201, équipement `ASSIGNED` |
| 4 | Après une **coupure d'électricité** à Sfax, l'écran reste noir au démarrage. La panne est déclarée, avec une intervention demain à 09:00 (heure de Tunis) | Asset → Warranty (SOAP `CheckWarranty`) → Maintenance (gRPC `CreateMaintenanceRequest`, `ScheduleIntervention`) | 201 : garantie couverte, intervention `SCHEDULED`, équipement `IN_MAINTENANCE` |
| 5a | Le technicien tente de clôturer directement | Maintenance (gRPC) | **409** : `Transition interdite : SCHEDULED -> COMPLETED` (`FAILED_PRECONDITION`) |
| 5b | Il prend l'intervention, répare, puis la clôture | Maintenance (gRPC `UpdateInterventionStatus`) → RabbitMQ → Notification | 200 puis 200 ; l'équipement redevient `ASSIGNED` ; le service IT reçoit « Intervention planifiée », « Intervention terminée »… et les emails correspondants |
| 6 | Le serveur du Warranty Service tombe pendant que l'agence déclare un clavier défaillant | Resilience4j (retry, circuit breaker, repli) | Déclaration acceptée, garantie `UNKNOWN` ; circuit `warranty` OPEN puis CLOSED au redémarrage |

![Trace Jaeger de la déclaration](captures/tn-30-jaeger-trace.png)
*Figure 2 — Jaeger : une seule déclaration de panne traverse **5 services** (24 spans, 404 ms) : Gateway → Asset → Warranty (SOAP) → Maintenance (gRPC) → Notification.*

**L'incident.** `docker compose stop warranty-service` simule la panne du serveur de garanties ; l'agence continue de déclarer des pannes.

![Circuits pendant la panne](captures/tn-24-grafana-circuits-etat.png)
*Figure 3 — Le circuit `warranty` de l'Asset Service passe OPEN puis HALF_OPEN ; les circuits de la Gateway restent CLOSED : la panne ne se propage pas.*

**Ce que ce cas nous a appris : une panne en cascade corrigée.** La première fois, **toutes** les déclarations recevaient 503 : le circuit breaker de la Gateway n'avait pas de *time limiter* et coupait chaque appel au bout de 1 s (valeur par défaut), alors que le premier appel de l'Asset Service prend quelques secondes avant son repli. Après 5 coupures, le circuit de la Gateway s'ouvrait et toute l'API était refusée. Correctif (PR #146) : time limiter et délai de lecture de 15 s sur la route Asset, et un test qui reproduit le problème (`GatewayTimeoutTest`).

| Warranty Service arrêté | Avant le correctif | Après le correctif |
|---|---|---|
| Déclarations 1 à 5 | 503 en ~1,0 s | **201** (7,4 s puis 4,8 s, le temps que le circuit s'ouvre) |
| Déclaration 6 | 503 en 14 ms : circuit de la **Gateway** ouvert, toute l'API refusée | **201 en 61 ms** : circuit `warranty` de l'Asset Service ouvert, garantie `UNKNOWN` |

Preuve : [tn-08-incident-apres-correctif.txt](captures/tn-08-incident-apres-correctif.txt). Cette leçon justifie la règle : **le délai d'un appelant doit toujours être plus long que le pire cas de l'appelé, repli compris.**

### Cas 1 à 3 — Les trois protocoles et leurs erreurs

- **Bout en bout (REST → SOAP → gRPC).** `POST /api/v1/equipments/1/maintenance-requests` : garantie vérifiée par SOAP, demande et intervention créées par gRPC, **201** et équipement `IN_MAINTENANCE` ([01-panne-nominale.txt](captures/01-panne-nominale.txt)).
- **Règle métier gRPC.** `SCHEDULED → COMPLETED` est refusé en `FAILED_PRECONDITION`, traduit en **409** Problem Details ; une intervention inconnue donne `NOT_FOUND` → **404** ([02-grpc-transition-refusee.txt](captures/02-grpc-transition-refusee.txt)).
- **SOAP Fault.** `GetWarrantyDetails` sur `AST-999` renvoie un Fault `WARRANTY_NOT_FOUND` avec un `ServiceFault` défini dans le XSD. Au premier essai, la Gateway le masquait en 503 (elle prenait tout HTTP 500 pour une panne) ; corrigé dans la PR #146 ([03-soap-fault.txt](captures/03-soap-fault.txt)).

### Cas 4 à 6 — Pannes : la Gateway et la messagerie tiennent

- **Warranty Service arrêté** : déclarations acceptées avec la garantie `UNKNOWN` (repli), circuit OPEN puis CLOSED (cas réel ci-dessus).
- **Asset Service arrêté** : la Gateway répond **503** au format Problem Details avec un `traceId`, sans attente ; 200 dès le redémarrage ([05-gateway-503.txt](captures/05-gateway-503.txt)).
- **Notification Service arrêté** : 5 pannes déclarées, toutes en **201** ; les événements publiés par l'outbox **s'accumulent** dans RabbitMQ puis sont tous livrés au redémarrage (53 → 58 notifications non lues).

![File RabbitMQ](captures/06-grafana-rabbitmq-file.png)
*Figure 4 — La file `notification-service.events` monte à 5 messages pendant l'arrêt du service, puis redescend à 0.*

### Cas 7 et 8 — Traçage, audit et tableau de bord

Le même `traceId` relie la trace Jaeger (figure 2), les logs et les réponses d'erreur. Les événements des cas précédents sont journalisés par l'Audit Service : `QueryAuditTrail` rend l'historique complet d'un équipement, `VerifyChain` confirme que la chaîne SHA-256 est intacte. La requête GraphQL `dashboard` donne les 25 équipements, les KPI des interventions et les garanties qui expirent ; la mutation `rebuildProjections` vide les read models et les reconstruit par replay gRPC du journal, avec le même résultat. Le journal est la source de vérité, le tableau de bord une vue reconstructible (CQRS).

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
| **Données perdues au redémarrage** | Les bases H2 en mémoire étaient vidées à chaque redémarrage Docker (BUG-001) | Une base PostgreSQL par service, avec un volume Docker et des migrations Flyway |

Autres difficultés : [annexe D](ANNEXES.md#annexe-d--autres-difficultés-rencontrées).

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
