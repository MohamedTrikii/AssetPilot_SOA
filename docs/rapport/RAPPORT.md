# AssetPilot — Rapport final

**Gestion du parc informatique d'une entreprise en architecture orientée services (REST, gRPC, SOAP)**

Mini-projet *Architecture SOA et Services Web* — Dr. Ing. Ghada Feki
Équipe : Mohamed Triki · Omar Ezzeddine · Ibrahim Ben Abdallah · Yessine Koubaa
Dépôt : https://github.com/MohamedTrikii/AssetPilot_SOA · Soutenance : 10 décembre 2026

> Toutes les captures et réponses de la section 5 viennent de la vraie stack Docker, jouée les 2 et 9 décembre 2026 : rien n'est simulé ni retouché, les captures sont seulement recadrées pour rester lisibles à l'impression.

---

## 1. Problème traité

Une PME tunisienne (fictive) a son siège aux Berges du Lac 2 à Tunis, des agences à Sfax et à Sousse et un dépôt à Radès. Son service informatique (DSI) gère quelques dizaines d'équipements : portables, postes fixes, imprimantes, serveurs, matériel réseau, smartphones. Aujourd'hui, ce suivi se fait dans des tableurs et par téléphone. On ne sait pas toujours qui détient quel portable, une garantie expire sans que personne ne le voie, et une panne déclarée à Sfax se perd entre deux appels.

AssetPilot répond à trois besoins :

1. **Inventaire et affectations** : chaque équipement, son détenteur et l'historique de ses affectations.
2. **Garanties fournisseur** : vérifier la couverture d'un équipement auprès du système du fournisseur (un partenaire externe, simulé) et être prévenu avant l'expiration.
3. **Pannes et interventions** : un employé déclare une panne, le service IT planifie l'intervention, et chacun suit son avancement en direct.

Une contrainte forte guide l'architecture : **une panne d'un composant ne doit pas bloquer les autres**. Si le système de garanties du fournisseur est injoignable, l'agence de Sfax doit quand même pouvoir déclarer sa panne.

## 2. Architecture et découpage en services

<img src="../architecture/architecture-simple.png" alt="Schéma d'architecture d'AssetPilot" style="max-height:60mm">

*Figure A — Architecture simplifiée. Flèches pleines : appels directs (protocole indiqué) ; pointillés : événements. Schéma détaillé (ports, bases, supervision) : `docs/architecture/architecture.mmd`.*

L'application est découpée en **six services**, un par métier. Chacun a **sa propre base de données** et ne lit jamais celle d'un autre : ils communiquent uniquement par contrat ou par événement.

<div style="page-break-inside:avoid" markdown="1">

| Service | Rôle | Protocole |
|---|---|---|
| Asset | Gérer les équipements, les employés et les affectations | REST |
| Warranty | Gérer les garanties (simule le système du fournisseur) | SOAP |
| Maintenance | Suivre les pannes et les interventions | gRPC |
| Notification | Prévenir les utilisateurs (alertes, emails) | gRPC + événements |
| Audit | Garder un journal infalsifiable de tout ce qui se passe | gRPC + événements |
| Reporting | Fournir les chiffres du tableau de bord | GraphQL |

</div>

Autour : l'**API Gateway** (porte d'entrée unique du navigateur), **Keycloak** (connexion et rôles) et **RabbitMQ** (transport des événements).

**Pourquoi ces protocoles.**

- **REST** pour ce que le navigateur appelle : simple et documenté (OpenAPI).
- **SOAP** pour les garanties, car c'est un partenaire externe : contrat strict (WSDL) et erreurs normalisées.
- **gRPC** entre services internes : rapide, typé, et en *streaming* pour suivre une intervention en direct.
- **GraphQL** pour le tableau de bord : une seule requête renvoie exactement les chiffres affichés.
- **Événements RabbitMQ** pour ce qui ne doit pas bloquer l'utilisateur (notifier, journaliser, compter) : si un service est arrêté, l'action de l'utilisateur réussit quand même.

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
| **Configuration externalisée + Actuator** | URL, ports et identifiants injectés par variables d'environnement (`.env`) ; découverte des services par le DNS de Docker Compose ; `/actuator/health`, `/actuator/prometheus`, `/actuator/circuitbreakers` | Aucun secret en dur, le même conteneur tourne partout ; sondes de vie pour Docker |
| **Prometheus + Grafana + Jaeger** | Métriques Micrometer collectées toutes les 5 s, tableau Grafana provisionné (services, trafic, erreurs, latence p95, circuit breakers, files RabbitMQ) ; identifiant de trace propagé en HTTP, SOAP et gRPC, spans exportés en OTLP vers Jaeger | Voir une panne en quelques secondes et suivre une requête à travers les services (figures 1, 3, 4, 9) |
| **Keycloak 26** | Comptes de l'équipe (administrateurs) et compte de démonstration (employé), avec rôles ; la Gateway vérifie le JWT, le front-end se connecte en OpenID Connect | Une authentification centralisée et standard, plutôt que développée à la main |
| **React + Vite + MUI** | Front-end qui n'appelle que la Gateway : écrans équipements, employés, affectations, interventions (suivi en direct), portail employé, notifications | Démontrer les parcours métier sur une vraie interface |
| **Tests : JUnit, `@WebMvcTest`, Spring WS Test, gRPC in-process, Spring GraphQL Test, Testcontainers, Newman** | Tests unitaires et de couche web ; tests d'intégration par protocole ; PostgreSQL et RabbitMQ réels avec Testcontainers ; collection Postman rejouée par Newman | Vérifier chaque protocole et la persistance dans des conditions proches de la production |
| **GitHub Actions + GitHub Projects** | La CI construit et teste chaque service à chaque PR, puis construit les images Docker ; le backlog (`backlog.json`) est synchronisé vers les issues et le tableau Kanban | Intégration continue et suivi Scrum traçable (branche, PR et commits par tâche) |


### 3.9 Images Docker allégées et Compose durci (US-044, US-049)

Image d'exécution `eclipse-temurin:17-jre-alpine` au lieu d'Ubuntu, jar Spring Boot extrait en quatre couches (une modification du code ne retransfère que ~200 Ko au lieu de 60 Mo), processus non root : les sept images passent de 3 669 Mo à 2 909 Mo (**−21 %**). Chaque conteneur a des limites de CPU et de mémoire (services Java : 1 CPU, 768 Mo ; toute la stack reste `healthy` avec au plus 372 Mo utilisés), et les bases ne sont plus exposées sur l'hôte. Détail en annexe C.

---

## 4. Qui a fait quoi

Chaque membre est responsable d'un service et a participé aux tâches communes : Gateway, tests, Docker et documentation. Source : `docs/backlog/backlog.json`, détail tâche par tâche dans `docs/backlog/sprint2/CONTRIBUTIONS.md`. Chaque tâche est reliée à sa branche, sa Pull Request et ses commits : la contribution de chacun est visible dans l'historique Git.

| Membre | Rôle | Ce qu'il a fait |
|---|---|---|
| **Mohamed Triki** | Maintenance Service (gRPC), intégration et plateforme | Contrat `.proto` versionné ; RPC unaires (créer une demande, planifier, changer le statut) et **streaming** du statut ; codes gRPC et deadlines ; Resilience4j (timeout, retry, circuit breaker, repli) ; migration H2 → PostgreSQL ; Dockerfiles et Docker Compose ; CI GitHub Actions ; Prometheus et Grafana ; Jaeger ; Notification Service, RabbitMQ et outbox ; escalade des tickets ; Keycloak ; front-end React et portail employé ; **Audit Service** (Event Sourcing, chaîne SHA-256, SOAP signé) ; **Reporting Service** (CQRS, GraphQL, replay gRPC) ; données de démonstration |
| **Omar Ezzeddine** | API Gateway | Spring Cloud Gateway : routes REST et SOAP, CORS, Swagger exposé via la Gateway ; timeouts et circuit breaker avec repli **503** ; erreurs homogènes en Problem Details ; journal des requêtes ; tests des routes ; correctif de la panne en cascade (BUG-002, avec Mohamed) ; tests d'intégration par style de service ; collection Postman et scripts curl / grpcurl |
| **Ibrahim Ben Abdallah** | Warranty Service (SOAP) | Contrat **XSD contract-first** et WSDL ; opérations `CheckWarranty`, `GetWarrantyDetails`, `RegisterWarranty`, `ListExpiringWarranties` ; **SOAP Faults** métier ; intercepteurs de validation et de journalisation ; garantie enregistrée à la création d'un équipement ; Newman en CI ; script de démo de panne ; contrats regroupés dans `docs/contracts` ; tests d'intégration PostgreSQL (Testcontainers) ; notifications en temps réel dans le front-end |
| **Yessine Koubaa** | Asset Service (REST) | CRUD équipements et employés, affectations et historique ; validation et erreurs centralisées (RFC 7807) ; orchestration REST → SOAP (garantie) et REST → gRPC (maintenance) ; déclaration de panne de bout en bout ; verrouillage optimiste et **ETag** ; OpenAPI ; tests `@WebMvcTest` ; guide API pour le front-end ; recommandation d'équipements disponibles |

Parcours complet de l'interface et des outils en captures : annexe E. Branches, Pull Requests et avancement de chacun : annexe B.

---

## Conformité à l'énoncé et à la grille d'évaluation

| Critère (points) | Ce que l'énoncé demande | Où le trouver dans AssetPilot |
|---|---|---|
| 1. Conception (3) | Sujet riche, services autonomes, protocoles justifiés, schéma exact | Sections 1 et 2 : 6 services métier + Gateway, une base par service, tableau des protocoles, figure A |
| 2. REST (3) | URI et verbes, codes HTTP, validation, `@RestControllerAdvice`, OpenAPI, `/api/v1` | Asset Service (§3.2), `docs/openapi/openapi.yaml`, Swagger via la Gateway |
| 3. gRPC (2,5) | `.proto` versionné, RPC unaire et streaming, statuts, deadline | Maintenance (§3.4) : package `v1`, `TrackInterventionStatus` en streaming, `FAILED_PRECONDITION` / `NOT_FOUND`, deadline de 3 s ; aussi Notification et Audit |
| 4. SOAP (2,5) | XSD avant le code, WSDL, ≥ 2 opérations, SOAP Fault | Warranty (§3.3) : 4 opérations, Fault `WARRANTY_NOT_FOUND` (cas 3) ; Audit : export SOAP signé |
| 5. Docker (3) | Dockerfiles multi-stage, Compose complet, une seule commande | Un Dockerfile multi-stage par service (JRE Alpine, jar en couches) ; `docker-compose.yml` : réseaux, volumes, healthchecks, `depends_on: service_healthy`, limites CPU / mémoire, bases non exposées ; cas 0 |
| 6. Cloud-native et résilience (3) | Config externalisée, sans état, Actuator, logs ; timeout, retry ou CB avec repli démontrés | `.env` / variables d'environnement, Actuator ; Resilience4j démontré par une panne réelle (cas réel tunisien, cas 4 et 5) |
| 7. Code et tests (1,5) | Couches, tests unitaires et d'intégration, historique Git de chacun | Tests par protocole (WebMvc, Spring WS, gRPC in-process, GraphQL), Testcontainers, Newman en CI ; une branche et une PR par tâche |
| 8. Documentation et soutenance (1,5) | README complet, rapport, démo fluide | README (lancement, ports, exemples), ce rapport et ses annexes, plan et scénario de soutenance (`docs/soutenance`) |
| Bonus (+2) | Démontrés, pas seulement mentionnés | RabbitMQ (cas 6), JWT Keycloak sur la Gateway (activé par défaut : connexion du compte `demo` puis d'un administrateur), traçage Jaeger (cas 7), CI GitHub Actions, Testcontainers |

**Données de démonstration.** Au premier `docker compose up`, les services chargent le parc de la PME : 25 équipements avec leurs garanties (trois expirent dans moins de 30 jours), 15 employés répartis entre Tunis, Sfax, Sousse et Radès, 13 affectations et 4 tickets de maintenance passés par le vrai parcours SOAP → gRPC → RabbitMQ.

## 5. Cas réels : démonstrations et captures

Tous les cas ont été joués sur la stack lancée par `docker compose up`, chaque appel passant par l'API Gateway (`http://localhost:8083`). Chaque cas montre l'écran réel ou la réponse réelle obtenue. Les sorties complètes sont en annexe A et rejouables par `./scripts/rapport/captures.sh`.

### Cas 0 — La stack démarre et tout est au vert

`docker compose up -d --build` démarre 7 services, 6 bases PostgreSQL et l'infrastructure. Grafana montre tous les services **UP** et les circuit breakers **CLOSED**.

<img src="captures/00-grafana-etat-nominal.png" alt="Grafana, état nominal" class="fig">

*Figure 1 — Tableau Grafana d'AssetPilot : les 7 services **UP** (barres vertes), les 5 circuit breakers **CLOSED**, puis les requêtes et les erreurs par seconde de chaque service.*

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

<div style="display:flex;gap:8px;align-items:flex-start;margin:4pt 0"><img src="captures/tn-11-front-garantie-zoom.png" alt="Fiche du portable AST-TN-1845" style="width:calc(50% - 4px);max-height:none;margin:0;border:1px solid #ddd"><img src="captures/tn-13-front-intervention-zoom.png" alt="Intervention terminée" style="width:calc(50% - 4px);max-height:none;margin:0;border:1px solid #ddd"></div>

*Figure 2 — Le cas réel dans l'application : à gauche, la fiche du portable de Sfax avec sa garantie `Active` lue en SOAP ; à droite, l'intervention clôturée (`Terminée`), suivie en temps réel par streaming gRPC.*

<img src="captures/tn-30-jaeger-trace.png" alt="Trace Jaeger de la déclaration" style="max-height:72mm">

*Figure 3 — Jaeger : une seule déclaration de panne traverse **5 services** (24 spans, 404 ms) : Gateway → Asset → Warranty (SOAP) → Maintenance (gRPC) → Notification.*

**L'incident.** `docker compose stop warranty-service` simule la panne du serveur de garanties ; l'agence continue de déclarer des pannes.

<img src="captures/tn-24-grafana-circuits-etat.png" alt="Circuits pendant la panne" style="max-height:38mm">

*Figure 4 — Le circuit `warranty` de l'Asset Service passe OPEN puis HALF_OPEN ; les circuits de la Gateway restent CLOSED : la panne ne se propage pas.*

**Ce que ce cas nous a appris : une panne en cascade corrigée.** La première fois, **toutes** les déclarations recevaient 503 : le circuit breaker de la Gateway n'avait pas de *time limiter* et coupait chaque appel au bout de 1 s (valeur par défaut), alors que le premier appel de l'Asset Service prend quelques secondes avant son repli. Après 5 coupures, le circuit de la Gateway s'ouvrait et toute l'API était refusée. Correctif (PR #146) : time limiter et délai de lecture de 15 s sur la route Asset, et un test qui reproduit le problème (`GatewayTimeoutTest`).

| Warranty Service arrêté | Avant le correctif | Après le correctif |
|---|---|---|
| Déclarations 1 à 5 | 503 en ~1,0 s | **201** (7,4 s puis 4,8 s, le temps que le circuit s'ouvre) |
| Déclaration 6 | 503 en 14 ms : circuit de la **Gateway** ouvert, toute l'API refusée | **201 en 61 ms** : circuit `warranty` de l'Asset Service ouvert, garantie `UNKNOWN` |

Preuve complète en annexe A. Cette leçon justifie la règle : **le délai d'un appelant doit toujours être plus long que le pire cas de l'appelé, repli compris.**

### Cas 1 — REST : créer un équipement (Asset Service)

L'administrateur remplit le formulaire « Nouvel équipement » : `POST /api/v1/equipments`. Le service valide les champs (`@Valid`), répond **201 Created** et enregistre en même temps la garantie auprès du Warranty Service (SOAP `RegisterWarranty`). Un champ manquant donne **400** et un identifiant inconnu **404**, toujours au format Problem Details.

<img src="captures/r1-rest-creation.png" alt="Équipement créé" class="fig">

*Figure 5 — Résultat réel (9/12/2026) : `AST-DEMO-8179` créé, statut « Disponible », version `"equipment-27-v0"` renvoyée dans l'en-tête **ETag** (verrouillage optimiste).*

### Cas 2 — SOAP : lire une garantie et recevoir un SOAP Fault (Warranty Service)

L'onglet « Garantie » d'un équipement déclenche l'appel SOAP `CheckWarranty` de l'Asset Service vers le Warranty Service.

<img src="captures/r2-soap-garantie.png" alt="Garantie lue en SOAP" class="fig">

*Figure 6 — Le portable `AST-006` est couvert jusqu'au 7 août 2029 (HP Care Pack, distributeur agréé de Tunis) : réponse SOAP réelle, affichée telle quelle.*

Sur un équipement sans contrat (`AST-999`), `GetWarrantyDetails` renvoie un **SOAP Fault** dont le détail est défini dans le XSD. Réponse réelle, abrégée :

    <SOAP-ENV:Fault>
      <faultcode>SOAP-ENV:Client</faultcode>
      <faultstring>WARRANTY_NOT_FOUND</faultstring>
      <detail><ns2:ServiceFault>
        <ns2:errorCode>WARRANTY_NOT_FOUND</ns2:errorCode>
        <ns2:errorMessage>Aucune garantie trouvée pour l'équipement avec l'identifiant : AST-999</ns2:errorMessage>
      </ns2:ServiceFault></detail>
    </SOAP-ENV:Fault>

Au premier essai, la Gateway masquait ce Fault en 503 (elle prenait tout HTTP 500 pour une panne) ; corrigé dans la PR #146.

### Cas 3 — gRPC : déclarer une panne et la suivre en direct (Maintenance Service)

Une employée de l'agence de Sousse a renversé du café sur le clavier du portable `AST-009`. Un seul clic sur « Déclarer une panne » enchaîne **REST → SOAP → gRPC** : l'Asset Service vérifie la garantie (SOAP), puis crée la demande et planifie l'intervention (gRPC `CreateMaintenanceRequest`, `ScheduleIntervention`).

<img src="captures/r3-grpc-panne.png" alt="Panne déclarée" class="fig">

*Figure 7 — Résultat réel : à gauche, la garantie vérifiée en SOAP (`Active`, pièces uniquement) ; à droite, la demande et l'intervention créées en gRPC (`Planifiée` le 10/12/2026 à 09:00). L'équipement passe « En maintenance ».*

<img src="captures/r4-grpc-suivi.png" alt="Suivi en temps réel" class="fig">

*Figure 8 — Le technicien clique « Démarrer » : la transition `Planifiée → En cours` s'affiche aussitôt dans « Suivi en temps réel », alimenté par le RPC **server-streaming** `TrackInterventionStatus` et relayé au navigateur en SSE.*

Une transition interdite est refusée par une règle métier gRPC (`FAILED_PRECONDITION`), que l'Asset Service traduit en **409**. Réponse réelle à `PATCH …/interventions/{id}/status` avec `COMPLETED` sur une intervention encore planifiée :

    HTTP/1.1 409
    Content-Type: application/problem+json
    {"status":409, "title":"Erreur du service maintenance-service",
     "detail":"Transition interdite : SCHEDULED -> COMPLETED (autorisées : [IN_PROGRESS, CANCELLED])",
     "remoteCode":"FAILED_PRECONDITION"}

Une intervention inconnue donne `NOT_FOUND`, traduit en **404**.

### Cas 4 à 6 — Pannes : la Gateway et la messagerie tiennent

- **Warranty Service arrêté** : déclarations acceptées avec la garantie `UNKNOWN` (repli), circuit OPEN puis CLOSED (cas réel ci-dessus, figure 4).
- **Asset Service arrêté** : la Gateway répond aussitôt, sans attendre :

        HTTP/1.1 503
        {"status":503, "title":"Service Unavailable",
         "detail":"The requested service is temporarily unavailable.",
         "instance":"/api/v1/equipments", "traceId":"3870dcf8c48cbe9d51482c16bf0f60a5"}

    Dès le redémarrage du service, la même requête renvoie 200.

- **Notification Service arrêté** : 20 pannes déclarées (une toutes les 3 s), toutes en **201**. Les événements publiés par l'outbox **s'accumulent** dans RabbitMQ (20 en attente, aucun perdu), puis sont tous livrés au redémarrage : 18 → 38 notifications non lues, file de rejet vide.

![File RabbitMQ des notifications](captures/06-grafana-notifications-file.png)
*Figure 9 — Grafana, file `notification-service.events` : le Notification Service s'arrête (vert à 0), les 20 événements s'accumulent un par un (orange), puis la file se vide d'un coup à son redémarrage.*

![MailHog après la reprise](captures/06-mailhog-apres-reprise.png)
*Figure 10 — MailHog : juste après le redémarrage, les 20 emails « Nouvelle demande de maintenance » arrivent au service IT.*

### Cas 7 — Sécurité : chaque rôle voit ce qui le concerne (Gateway + Keycloak)

Sans jeton, la Gateway répond **401** ; avec un rôle insuffisant, **403**. Connectée avec le compte `demo` (rôle `EMPLOYEE`), l'employée n'a plus que le portail : ses équipements et ses tickets.

<img src="captures/r5-portail-employe.png" alt="Portail employé" class="fig-small">

*Figure 11 — Compte employé : menu réduit et seul l'équipement qui lui est affecté (`AST-001`), avec le bouton « Déclarer une panne ».*

### Cas 8 — Audit et tableau de bord CQRS (GraphQL)

Les événements des cas précédents sont journalisés par l'Audit Service : `QueryAuditTrail` rend l'historique complet d'un équipement, `VerifyChain` confirme que la chaîne SHA-256 est intacte. Le Reporting Service répond au tableau de bord par **une seule requête GraphQL** ; la mutation `rebuildProjections` reconstruit ces chiffres par replay gRPC du journal, avec le même résultat (CQRS : le journal est la source de vérité).

<img src="captures/r6-graphiql.png" alt="Requête GraphQL du tableau de bord" class="fig-medium">

*Figure 12 — GraphiQL (Reporting Service) : la requête `dashboard` à gauche, la réponse réelle à droite : 28 équipements, 29 pannes dont 22 escaladées, et les trois équipements qui tombent le plus souvent en panne.*

---

## 6. Difficultés, limites et pistes d'amélioration

### Difficultés rencontrées

Les deux difficultés les plus instructives ont été découvertes en jouant les cas réels et sont détaillées en section 5 : la **panne en cascade** de la Gateway (cas réel) et le **SOAP Fault masqué** en 503 (cas 2), toutes deux corrigées avec un test de non-régression (PR #146). Les autres :

| Difficulté | Ce qui se passait | Solution retenue |
|---|---|---|
| **Premier appel « à froid »** | Juste après `docker compose up`, le premier appel gRPC peut dépasser la deadline de 3 s (`DEADLINE_EXCEEDED`, HTTP 504) | La deadline joue son rôle et l'erreur est propre ; avant la démo, on préchauffe les services (étape 0 du scénario) |
| **Ne perdre aucun événement** | Publier dans RabbitMQ après la transaction peut perdre un événement si le service tombe entre les deux | Outbox transactionnelle relayée vers RabbitMQ, avec file de rejet (DLQ) |
| **Événement reçu deux fois** | RabbitMQ garantit « au moins une fois » ; un replay du journal renvoie aussi des événements déjà vus | Consommateurs idempotents : chaque `eventId` n'est appliqué qu'une fois (audit, reporting) |
| **Dépendance absente en production seulement** | Le Reporting Service passait ses tests, mais ne démarrait pas dans Docker : le client gRPC référence `InProcessChannelBuilder`, sorti de `grpc-core` depuis gRPC 1.58, et `grpc-inprocess` n'était déclaré que pour les tests | Dépendance en portée compile (comme dans l'Asset Service) ; vérifié en lançant la vraie stack, pas seulement les tests |

Autres difficultés (dont les données perdues au redémarrage, BUG-001) : annexe D.

### Limites

- Une seule instance par service : pas de répartition de charge ni de haute disponibilité.
- Comptes Keycloak de développement (mot de passe = prénom), realm réimporté à chaque recréation du conteneur : en production, mots de passe forts et base Keycloak persistante.
- Côté service IT, pas d'écran listant tous les tickets (suivi par le portail et les KPI GraphQL).
- La clé de signature du journal d'audit est une clé de démonstration embarquée ; en production, elle viendrait d'un coffre de secrets.
- Pas de déploiement Kubernetes ni d'alerting automatique.

### Pistes d'amélioration

- **Application mobile** (en préparation) : elle consommera la même Gateway, en REST pour les actions (déclarer une panne, suivre un ticket) et en GraphQL pour le tableau de bord, sans nouveau service.
- Kubernetes : plusieurs réplicas, probes de vie et de disponibilité, mise à l'échelle automatique.
- Alertes Prometheus (service DOWN, circuit OPEN) envoyées au service IT.
- Tests de contrat (Pact) entre l'Asset Service et ses fournisseurs, et tests de charge pour régler les seuils des circuit breakers sur des mesures réelles.

## 7. Conclusion

AssetPilot couvre le besoin de départ : une PME suit son parc, ses garanties et ses pannes, et une panne d'un composant ne bloque pas les autres. Chaque style est utilisé là où il apporte quelque chose : REST pour les clients web, SOAP pour le partenaire fournisseur, gRPC pour les échanges internes et le suivi en direct, RabbitMQ pour tout ce qui peut attendre. L'audit et le tableau de bord CQRS se sont ajoutés sans modifier les producteurs d'événements, ce qui montre que le découpage tient. Nous retenons surtout les problèmes découverts en jouant de vrais scénarios (panne en cascade, SOAP Fault masqué), chacun corrigé avec un test qui le reproduit. La suite naturelle : l'application mobile sur la même Gateway, puis Kubernetes.
