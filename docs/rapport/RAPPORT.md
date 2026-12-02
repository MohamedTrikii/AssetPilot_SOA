# AssetPilot — Rapport final

**Gestion du parc informatique d'une entreprise en architecture orientée services (REST, gRPC, SOAP)**

Équipe : Mohamed Triki · Omar Ezzeddine · Ibrahim Ben Abdallah · Yessine Koubaa
Dépôt : https://github.com/MohamedTrikii/AssetPilot_SOA · Décembre 2026

> Brouillon de travail (US-034). Les sections 1 à 3 et 6 sont rédigées ensemble ; la section 4 est générée à partir de `docs/backlog/backlog.json` ;
> les preuves de la section 5 sont produites par `scripts/rapport/captures.sh` sur la vraie stack Docker.

---

## 1. Problème traité

*À rédiger ensemble (½ page).* Une entreprise doit suivre ses équipements (inventaire, affectation aux employés), leurs garanties fournisseur et les pannes déclarées jusqu'à l'intervention du service IT, sans perdre l'information quand un composant tombe.

## 2. Architecture et découpage en services

*À rédiger ensemble (1,5 page) — insérer le schéma final (US-056).*

| Service | Protocole exposé | Port | Responsabilité | Base |
|---|---|---|---|---|
| API Gateway | REST (Spring Cloud Gateway) | 8083 | Point d'entrée unique, routage, CORS, JWT, repli 503 | — |
| Asset Service | REST + OpenAPI | 8081 | Équipements, employés, affectations, orchestration SOAP et gRPC | PostgreSQL |
| Warranty Service | SOAP (contract-first XSD/WSDL) | 8082 | Garanties fournisseur, SOAP Faults métier | PostgreSQL |
| Maintenance Service | gRPC (unaire + streaming) | 9090 | Demandes de maintenance, interventions, cycle de vie | PostgreSQL |
| Notification Service | gRPC + RabbitMQ | 9092 | Notifications et emails à partir des événements métier | PostgreSQL |

Infrastructure : RabbitMQ (événements, outbox), Keycloak (authentification), Prometheus et Grafana (supervision), Jaeger (traçage), MailHog (emails de test).
Contrats : [OpenAPI](../contracts/openapi.yaml) · [maintenance.proto](../contracts/maintenance.proto) · [warranty.xsd](../contracts/warranty.xsd) · [warranty.wsdl](../contracts/warranty.wsdl).

## 3. Chaque service : comment il fonctionne et pourquoi ce choix

Tous les services sont écrits en **Java 17 avec Spring Boot 3.3**. Chacun a sa propre base PostgreSQL et s'exécute dans son propre conteneur Docker.

### 3.1 API Gateway — REST, Spring Cloud Gateway (port 8083)

- **Comment.** Spring Cloud Gateway (WebMVC, Spring Boot 4.1) route `/api/v1/**` vers l'Asset Service et `/ws/**` (SOAP) vers le Warranty Service. Elle applique le CORS du front-end, expose le Swagger de l'Asset Service et vérifie le jeton JWT Keycloak quand `SECURITY_ENABLED=true`. Ses timeouts sont de 3 s pour la connexion et 5 s pour la lecture. Un circuit breaker renvoie **503** au format Problem Details quand un service est tombé.
- **Pourquoi.** Le client ne connaît qu'une seule adresse. La sécurité, le CORS et les erreurs sont gérés au même endroit, et l'on peut déplacer ou redimensionner un service sans toucher au front-end. Le gRPC n'y passe pas : c'est un échange interne entre services.

### 3.2 Asset Service — REST + OpenAPI (port 8081)

- **Comment.** Spring Web expose les ressources `equipments`, `employees` et `assignments` sous `/api/v1`. On utilise les verbes HTTP standards et les codes 201, 204, 400, 404, 409 et 503. Les entrées sont validées par `@Valid`, et les erreurs suivent le format **Problem Details (RFC 7807)**. springdoc génère la spécification OpenAPI. Un **ETag** avec verrouillage optimiste évite d'écraser une modification concurrente. Le service orchestre les autres : un client **SOAP** (Spring WS, `WebServiceTemplate`) pour les garanties et un client **gRPC** pour la maintenance, tous deux protégés par Resilience4j.
- **Pourquoi REST.** C'est le protocole naturel d'un navigateur ou d'une application mobile : il est lisible, peut être mis en cache et se documente en OpenAPI. Le front-end React le consomme directement.

### 3.3 Warranty Service — SOAP, contract-first (port 8082)

- **Comment.** Le contrat `warranty.xsd` a été écrit **avant le code**. Le plugin JAXB génère les classes Java, et Spring WS publie le WSDL (`/ws/warranties.wsdl`). Le service propose quatre opérations : `CheckWarranty`, `GetWarrantyDetails`, `RegisterWarranty` et `ListExpiringWarranties`. Les erreurs métier sont renvoyées en **SOAP Fault**, avec un code (`WARRANTY_NOT_FOUND`, `INVALID_WARRANTY_REQUEST`) dans `<detail>`. Des intercepteurs valident les messages contre le XSD et les journalisent.
- **Pourquoi SOAP.** Les garanties viennent des fournisseurs, souvent des systèmes d'entreprise déjà en place. SOAP apporte un contrat strict et typé (XSD/WSDL), que tout partenaire peut utiliser pour générer son client, ainsi que des erreurs standardisées.

### 3.4 Maintenance Service — gRPC (port 9090)

- **Comment.** Le contrat `maintenance.proto` est versionné (`assetpilot.maintenance.v1`) et compilé par `protobuf-maven-plugin`. Le service propose des RPC **unaires** (`CreateMaintenanceRequest`, `ScheduleIntervention`, `UpdateInterventionStatus`, `GetIntervention`, `ListMaintenanceRequests`) et un RPC en **server-streaming**, `TrackInterventionStatus`. L'Asset Service relaie ce flux au navigateur en SSE. Les règles métier renvoient des statuts gRPC typés : `FAILED_PRECONDITION` pour une transition interdite (traduit en HTTP 409), `NOT_FOUND` (traduit en 404). Chaque appel est borné par une **deadline** de 3 s.
- **Pourquoi gRPC.** C'est un échange interne entre services, fréquent et sensible à la latence : un binaire Protobuf compact sur HTTP/2, avec un contrat typé et du code généré. Le streaming permet de suivre une intervention en direct sans interroger le serveur en boucle.

### 3.5 Notification Service — gRPC + RabbitMQ (port 9092)

- **Comment.** Il consomme les événements métier de l'exchange RabbitMQ `assetpilot.events` (panne déclarée, intervention terminée, garantie qui expire…) depuis la file `notification-service.events`, qui a une file de rejet (DLQ). Les notifications sont stockées dans sa base, exposées en gRPC à l'Asset Service, qui les relaie au front-end en REST et en flux temps réel et copiées par email (SMTP, MailHog en démo). Les producteurs publient leurs événements via une **outbox transactionnelle** : l'événement est enregistré dans la même transaction que la donnée métier, puis relayé vers RabbitMQ.
- **Pourquoi la messagerie asynchrone.** Une notification ne doit jamais bloquer ni faire échouer une déclaration de panne. Si le service est arrêté, les messages attendent dans la file et sont livrés à son redémarrage (cas 6).

### 3.6 Technologies transverses : comment et pourquoi

| Technologie | Comment elle est utilisée | Pourquoi |
|---|---|---|
| **PostgreSQL 16 + Flyway** | Une base par service (ports 5433 à 5436) ; schéma versionné par des migrations Flyway | Chaque service possède ses données (pas de base partagée) ; les données survivent aux redémarrages (BUG-001) |
| **Resilience4j** | Asset Service : timeout (SOAP : 2 s de connexion, 3 s de lecture ; gRPC : deadline de 3 s) ; **retry** (3 tentatives, attente de 300 ms puis backoff exponentiel) ; **circuit breaker** (ouvert à 50 % d'échecs sur 10 appels, 15 s avant HALF_OPEN) ; **repli** (garantie `UNKNOWN`) | Une panne d'un service ne doit pas se propager ni bloquer l'utilisateur |
| **RabbitMQ 3.13** | Exchange `assetpilot.events`, files durables et DLQ, outbox, messages différés pour l'escalade des tickets non pris en charge | Découpler les producteurs des consommateurs ; ne perdre aucun événement |
| **Docker + Docker Compose** | Dockerfile multi-étapes par service (build Maven, puis image JRE 17) ; `docker compose up` démarre 5 services, 4 bases et l'infrastructure, avec healthchecks et réseaux séparés | Un démarrage identique sur toutes les machines, en une seule commande |
| **Spring Boot Actuator** | `/actuator/health`, `/actuator/prometheus`, `/actuator/circuitbreakers` | Sondes de vie pour Docker, métriques et état de la résilience |
| **Prometheus + Grafana** | Prometheus collecte les métriques Micrometer toutes les 5 s ; le tableau Grafana provisionné montre l'état des services, le trafic, les erreurs, la latence p95, les circuit breakers et les files RabbitMQ | Voir une panne en quelques secondes et prouver le comportement de la résilience |
| **Micrometer Tracing + OpenTelemetry + Jaeger** | Chaque requête porte un identifiant de trace propagé en HTTP, SOAP et gRPC ; spans exportés en OTLP vers Jaeger ; identifiant de corrélation dans les logs | Suivre une requête à travers les services et trouver l'appel lent ou en échec |
| **Keycloak 26** | Comptes employé et service IT avec rôles ; la Gateway vérifie le JWT, le front-end se connecte en OpenID Connect | Une authentification centralisée et standard, plutôt que développée à la main |
| **React + Vite + MUI** | Front-end qui n'appelle que la Gateway : écrans équipements, employés, affectations, interventions (suivi en direct), portail employé, notifications | Démontrer les parcours métier sur une vraie interface |
| **Tests : JUnit, `@WebMvcTest`, Spring WS Test, gRPC in-process, Testcontainers, Newman** | Tests unitaires et de couche web ; tests d'intégration par protocole ; PostgreSQL réel avec Testcontainers ; collection Postman rejouée par Newman | Vérifier chaque protocole et la persistance dans des conditions proches de la production |
| **GitHub Actions + GitHub Projects** | La CI construit et teste chaque service à chaque PR ; le backlog (`backlog.json`) est synchronisé vers les issues et le tableau Kanban | Intégration continue et suivi Scrum traçable (branche, PR et commits par tâche) |

---

## 4. Travail de chaque membre

Chaque membre est responsable d'un service et a participé aux tâches communes : Gateway, tests, Docker et documentation. Source : [backlog.json](../backlog/backlog.json), détail tâche par tâche dans [CONTRIBUTIONS.md](../backlog/sprint2/CONTRIBUTIONS.md).

| Membre | Rôle | Ce qu'il a fait | Mots-clés |
|---|---|---|---|
| **Mohamed Triki** | Maintenance Service (gRPC) | Contrat `.proto` versionné ; RPC unaires (créer une demande, planifier, changer le statut) et **streaming** du statut ; codes gRPC et deadlines ; Resilience4j (timeout, retry, circuit breaker, repli) ; migration H2 → PostgreSQL ; Dockerfiles et Docker Compose ; CI GitHub Actions ; Prometheus et Grafana ; Jaeger ; Notification Service, RabbitMQ et outbox ; Keycloak ; front-end React et portail employé | gRPC unaire · streaming · deadlines · Resilience4j · PostgreSQL · Flyway · Docker Compose · CI · Prometheus · Grafana · Jaeger · RabbitMQ · outbox · Keycloak · React |
| **Omar Ezzeddine** | API Gateway | Spring Cloud Gateway : routes REST et SOAP, CORS, Swagger exposé via la Gateway ; timeouts et circuit breaker avec repli **503** ; erreurs homogènes en Problem Details ; journal des requêtes ; tests des routes ; tests d'intégration par style de service ; collection Postman et scripts curl / grpcurl | API Gateway · routage · CORS · Swagger · circuit breaker · repli 503 · Problem Details · journalisation · Postman |
| **Ibrahim Ben Abdallah** | Warranty Service (SOAP) | Contrat **XSD contract-first** et WSDL ; opérations `CheckWarranty`, `GetWarrantyDetails`, `RegisterWarranty`, `ListExpiringWarranties` ; **SOAP Faults** métier ; intercepteurs de validation et de journalisation ; garantie enregistrée à la création d'un équipement ; Newman en CI ; script de démo de panne ; contrats regroupés dans `docs/contracts` (OpenAPI, `.proto`, XSD, WSDL) ; tests d'intégration PostgreSQL (Testcontainers) | SOAP · XSD · WSDL · SOAP Fault · contract-first · intercepteurs · contrats · Newman · Testcontainers · démo de panne |
| **Yessine Koubaa** | Asset Service (REST) | CRUD équipements et employés, affectations et historique ; validation et erreurs centralisées (RFC 7807) ; orchestration REST → SOAP (garantie) et REST → gRPC (maintenance) ; déclaration de panne de bout en bout ; verrouillage optimiste et **ETag** ; OpenAPI ; tests `@WebMvcTest` ; guide API pour le front-end ; recommandation d'équipements disponibles | REST · CRUD · OpenAPI · orchestration SOAP/gRPC · Problem Details · ETag · verrouillage optimiste · WebMvcTest · recommandations |

### Branches et Pull Requests

Chaque tâche du backlog est reliée à sa branche, sa PR et ses commits ; ces liens ont été vérifiés contre les PR fusionnées dans `develop`.

| Membre | Branches principales | Exemples de PR fusionnées |
|---|---|---|
| **Mohamed Triki** | `feature/maintenance-grpc`, `feature/resilience4j`, `feature/database-postgresql`, `feature/monitoring`, `feature/notification-service`, `feature/transactional-outbox`, `feature/keycloak-auth`, `feature/frontend` | #1 service gRPC et `.proto` · #7 PostgreSQL · #130 supervision RabbitMQ · #138 pagination (US-012) |
| **Omar Ezzeddine** | `feature/api-gateway` | #4 Gateway et routage SOAP · #32 résilience et erreurs de la Gateway, tests (US-038) |
| **Ibrahim Ben Abdallah** | `feature/warranty-soap`, `feature/asset-register-warranty`, `feature/warranty-expiring-list`, `feature/demo-resilience`, `feature/newman`, `docs/us-037-contracts`, `feature/us-041-postgresql-testcontainers` | #2 service SOAP et XSD · #21 opérations SOAP · #139 contrats (US-037) · #140 Testcontainers (US-041) |
| **Yessine Koubaa** | `feature/asset-service`, `feature/services-integration` | #5 service REST · #19 ETag et OpenAPI (US-057) · #20 tests WebMvc · #25 recommandations · #142 README Asset (US-033) |

### Avancement (au 02/12/2026)

Équipe : **69 tâches terminées sur 76 (91 %)**, 272 points sur 296 (92 %).

| Membre | Tâches terminées (travail minimum) | Avancement | Innovation (épic EP-11) | Reste à faire |
|---|---:|---:|---|---|
| Mohamed Triki | 26 / 29 | 95 % | 15 tâches | US-033, US-034, US-035 (communes) |
| Yessine Koubaa | 22 / 25 | 93 % | 1 tâche (recommandations) | US-033, US-034, US-035 (communes) |
| Ibrahim Ben Abdallah | 24 / 28 | 89 % | 2 tâches (Testcontainers, notifications temps réel) | communes + US-056 (schéma d'architecture) |
| Omar Ezzeddine | 15 / 21 | 67 % | — | communes + US-044, US-049, US-051 (Docker) |

Les tâches communes (README, rapport, soutenance) sont réparties entre les quatre membres : chacun rédige la section de son service, et chaque section est relue par un autre membre.

---

## 5. Cas réels : démonstrations et captures

Tous les cas ci-dessous ont été joués sur la stack lancée par `docker compose up`. Chaque appel passe par l'API Gateway (`http://localhost:8083`).
Les sorties terminal complètes sont dans [captures/](captures/) ; pour tout rejouer : `./scripts/rapport/captures.sh`.

### Cas 0 — La stack démarre et tout est au vert

**Contexte.** `docker compose up -d --build` démarre 5 services, 4 bases PostgreSQL et l'infrastructure (RabbitMQ, Keycloak, Prometheus, Grafana, Jaeger, MailHog).
**Ce qu'on observe.** Dans Grafana, le panneau « État des services » montre les 5 services **UP**. Le tableau complet affiche le trafic, les erreurs, la latence p95, l'état des circuit breakers et les files RabbitMQ.

![État nominal des services dans Grafana](captures/00-grafana-etat-nominal.png)
*Figure 1 — Grafana, 25/11 : Gateway, Asset, Warranty et Maintenance **UP** ; les deux circuit breakers de l'Asset Service (`maintenance`, `warranty`) sont **CLOSED** ; aucune erreur 5xx.*

![Trafic par service dans Grafana](captures/00-grafana-trafic.png)
*Figure 2 — Grafana, 26/11 à 12:32:50 : les requêtes par seconde de chaque service. Le pic correspond à des appels de la démo qui traversent Gateway → Asset → Warranty.*

![Tableau Grafana AssetPilot](captures/00-grafana-tableau.png)
*Figure 2 bis — Le tableau complet « AssetPilot — Vue d'ensemble des services », avec le Notification Service et les panneaux RabbitMQ.*

![Swagger via la Gateway](captures/00-swagger-gateway.png)
*Figure 2 ter — Documentation OpenAPI de l'Asset Service, servie par la Gateway.*

Preuve terminal : [00-stack.txt](captures/00-stack.txt).

### Cas 0 bis — L'interface web au-dessus des services

**Contexte.** Le front-end React (`http://localhost:5173`) ne parle qu'à la Gateway. Chaque écran correspond à un service.
**Ce qu'on observe.** L'inventaire et les statuts viennent de l'Asset Service (REST) : un équipement passe « En maintenance » quand une intervention gRPC est ouverte. Les affectations gardent l'historique. L'écran Interventions relit l'état des interventions en direct, depuis le Maintenance Service (gRPC).

![Écran Équipements](captures/10-front-equipements.png)
*Figure 3 — Équipements : recherche, filtres par statut et type, tri et pagination (US-012). AST-001, 003, 004 et 005 sont « En maintenance » après des déclarations de panne.*

![Écran Employés](captures/11-front-employes.png)
*Figure 3 bis — Employés (CRUD Employee, US-009).*

![Écran Affectations](captures/12-front-affectations.png)
*Figure 3 ter — Affectations : AST-001 est confié à Amine Gharbi, affectation active et restituable (US-010).*

![Écran Interventions](captures/13-front-interventions.png)
*Figure 3 quater — Interventions : ouverture par identifiant et suivi de l'état relu sur le Maintenance Service.*

### Cas 1 — Déclarer une panne de bout en bout (REST → SOAP → gRPC)

**Contexte.** Un agent IT déclare une panne sur l'équipement 1 avec une date d'intervention.
**Déroulement.** `POST /api/v1/equipments/1/maintenance-requests` arrive à la Gateway, qui le route vers l'Asset Service. Celui-ci vérifie la garantie par **SOAP** (`CheckWarranty`), crée la demande, puis planifie l'intervention par **gRPC** (`CreateMaintenanceRequest`, `ScheduleIntervention`).
**Résultat attendu.** HTTP **201** avec la couverture de garantie, la demande et l'intervention `SCHEDULED`. L'équipement passe `IN_MAINTENANCE`.
**Ce que ça prouve.** Les trois protocoles coopèrent dans un même parcours métier.

Preuve : [01-panne-nominale.txt](captures/01-panne-nominale.txt) · trace correspondante en figure 11.

### Cas 2 — Une règle métier gRPC refusée proprement

**Contexte.** On tente de passer une intervention de `SCHEDULED` à `COMPLETED` sans passer par `IN_PROGRESS`.
**Résultat attendu.** Le Maintenance Service renvoie le statut gRPC **`FAILED_PRECONDITION`**, que l'Asset Service traduit en HTTP **409** au format Problem Details. La transition `SCHEDULED → IN_PROGRESS`, elle, est acceptée (200). Une intervention inconnue donne gRPC `NOT_FOUND`, traduit en HTTP **404**.
**Ce que ça prouve.** Les erreurs gRPC sont typées et correspondent à des codes HTTP cohérents pour le client.

Preuves : [02-grpc-transition-refusee.txt](captures/02-grpc-transition-refusee.txt) · [02-grpc-intervention-inconnue.txt](captures/02-grpc-intervention-inconnue.txt).

### Cas 3 — SOAP Fault métier

**Contexte.** On demande les détails de garantie d'un équipement qui n'en a pas (`AST-999`).
**Résultat attendu.** Une réponse SOAP **Fault** avec le code métier `WARRANTY_NOT_FOUND` dans l'élément `<detail>`, plutôt qu'une erreur technique. Le WSDL est publié via la Gateway (`/ws/warranties.wsdl`).
**Ce que ça prouve.** Le contrat SOAP couvre aussi les erreurs (contract-first).

Preuves : [03-soap-fault.txt](captures/03-soap-fault.txt) · [03-soap-wsdl.txt](captures/03-soap-wsdl.txt).

### Cas 4 — Échec : le Warranty Service est en panne

**Contexte.** On simule une panne serveur avec `docker compose stop warranty-service`, puis on continue à déclarer des pannes.
**Ce qu'on observe.**
1. Les déclarations **réussissent quand même** (HTTP 201) : la garantie revient en repli `UNKNOWN` au lieu de bloquer l'agent.
2. Après quelques échecs, le **circuit breaker** de l'Asset Service passe à **OPEN** (`/actuator/circuitbreakers`). Les appels suivants ne sont même plus tentés : on obtient le repli immédiatement, sans attendre le timeout.
3. Dans Grafana, `warranty-service` passe **DOWN**. L'historique des circuit breakers devient rouge (OPEN), et les retries puis les appels refusés apparaissent.
4. Après `docker compose start warranty-service`, le circuit passe **HALF_OPEN** puis **CLOSED**, et la garantie est de nouveau vérifiée.

![Warranty Service down dans Grafana](captures/04-grafana-warranty-down.png)
*Figure 4 — Grafana : `warranty-service` n'est plus joignable (`up = 0`).*

![Circuit breaker ouvert](captures/04-grafana-circuit-open.png)
*Figure 5 — Historique des circuit breakers : passage CLOSED → OPEN au moment de la panne.*

![Retries et appels refusés](captures/04-grafana-retries-repli.png)
*Figure 6 — Retries puis appels refusés par le circuit ouvert (repli).*

![Retour à la normale](captures/04-grafana-circuit-retour.png)
*Figure 7 — Après le redémarrage : OPEN → HALF_OPEN → CLOSED.*

**Ce que ça prouve.** Une panne d'un service ne se propage pas aux autres (timeout, retry avec backoff, circuit breaker, repli), et la supervision la rend visible immédiatement.
Preuves : [04-warranty-down.txt](captures/04-warranty-down.txt) · [04-warranty-retour.txt](captures/04-warranty-retour.txt).

### Cas 5 — Échec : l'Asset Service est en panne, la Gateway répond proprement

**Contexte.** `docker compose stop asset-service`, puis `GET /api/v1/equipments` via la Gateway.
**Ce qu'on observe.** Pas de page d'erreur brute ni d'attente interminable : la Gateway répond **503** en Problem Details, grâce à son circuit breaker et à son repli. Grafana montre `asset-service` DOWN et une hausse des erreurs 5xx côté Gateway. Après redémarrage, les appels repassent en 200.

![Asset Service down](captures/05-grafana-asset-down.png)
*Figure 8 — Grafana : `asset-service` DOWN.*

![Erreurs par seconde](captures/05-grafana-erreurs.png)
*Figure 9 — Erreurs 5xx renvoyées par la Gateway pendant la panne.*

Preuves : [05-gateway-503.txt](captures/05-gateway-503.txt) · [05-gateway-retour.txt](captures/05-gateway-retour.txt).

### Cas 6 — Échec : le Notification Service est arrêté, aucun message n'est perdu

**Contexte.** `docker compose stop notification-service`, puis 5 pannes déclarées.
**Ce qu'on observe.** Les déclarations réussissent : elles ne dépendent pas du Notification Service. Les événements, publiés par l'**outbox** transactionnelle, **s'accumulent** dans la file RabbitMQ `notification-service.events`. Au redémarrage du service, la file se vide et toutes les notifications sont livrées.

![File RabbitMQ](captures/06-grafana-rabbitmq-file.png)
*Figure 10 — Messages en attente : la file monte pendant la panne, puis redescend à 0 au redémarrage.*

![Débit RabbitMQ](captures/06-grafana-rabbitmq-debit.png)
*Figure 10 bis — Débit et nombre de consommateurs (0 pendant la panne).*

Preuve : [06-rabbitmq-notifications.txt](captures/06-rabbitmq-notifications.txt).

### Cas 7 — Suivre une requête à travers les services, et les emails envoyés

**Traçage.** Jaeger affiche la trace d'une déclaration de panne : Gateway → Asset Service → Warranty Service (SOAP) → Maintenance Service (gRPC), avec la durée de chaque appel. Le même identifiant de corrélation apparaît dans les logs.
**Emails.** Le déclenchement des alertes d'expiration de garantie envoie des emails, visibles dans MailHog.

![Traces Jaeger](captures/07-jaeger-traces.png)
*Figure 11 — Jaeger : traces récentes de l'Asset Service.*

![Trace d'une déclaration de panne](captures/07-jaeger-trace-panne.png)
*Figure 12 — Détail d'une trace : chaque appel interservices est un span.*

![Emails MailHog](captures/07-mailhog-emails.png)
*Figure 13 — MailHog : emails d'alerte d'expiration de garantie.*

Preuve : [07-alertes-garantie.txt](captures/07-alertes-garantie.txt).

---

## 6. Difficultés, limites et pistes d'amélioration

*À rédiger ensemble (1 page).* Pistes :
- **Difficultés :** cohérence entre services (outbox pour ne pas perdre d'événement) ; correspondance entre erreurs SOAP, gRPC et HTTP ; démarrage ordonné dans Docker (healthchecks) ; données perdues au redémarrage avant le passage à PostgreSQL (BUG-001).
- **Limites :** une seule instance par service ; sécurité Keycloak désactivée par défaut pour la démo ; pas de déploiement Kubernetes.
- **Pistes :** Kubernetes avec probes et mise à l'échelle ; alerting Prometheus ; tests de charge.

## 7. Conclusion

*À rédiger ensemble.*
