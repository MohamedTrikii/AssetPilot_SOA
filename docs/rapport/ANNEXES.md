<style>img{max-height:110mm;border:1px solid #ddd} p:has(> img){page-break-inside:avoid;break-after:avoid;margin-bottom:2pt} h2,h3{break-after:avoid}</style>

# AssetPilot — Annexes du rapport final

Ces annexes complètent le [rapport](RAPPORT.md) : elles gardent le détail (toutes les captures, toutes les preuves, la traçabilité Git) pour que le rapport tienne en 12 pages.

## Annexe A — Cas réels : démonstrations complètes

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

**Contexte.** `docker compose stop notification-service`, puis 20 pannes déclarées, une toutes les 3 s (`COUNT=20 DELAY=3 HOLD=30 ./scripts/demo-notifications.sh`, sortie : [06-rabbitmq-notifications.txt](captures/06-rabbitmq-notifications.txt)).
**Ce qu'on observe.** Les 20 déclarations réussissent (201) : elles ne dépendent pas du Notification Service. Les événements, publiés par l'**outbox** transactionnelle, **s'accumulent** dans la file RabbitMQ `notification-service.events` (20 messages en attente). Au redémarrage, la file se vide, et le service IT passe de 18 à 38 notifications non lues : **les 20 sont livrées**, la DLQ reste vide.

![File RabbitMQ des notifications](captures/06-grafana-notifications-file.png)
*Figure 22 — Panneau « Notifications — file RabbitMQ pendant une panne » : le service s'arrête (vert à 0), les 20 événements s'accumulent (orange), puis la file se vide à son redémarrage.*

![MailHog après la reprise](captures/06-mailhog-apres-reprise.png)
*Figure 23 — MailHog : les 20 emails « Nouvelle demande de maintenance » arrivent au service IT juste après la reprise.*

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

## Annexe B — Traçabilité du travail

### B.1 Branches et Pull Requests

| Membre | Branches principales | Exemples de PR fusionnées |
|---|---|---|
| **Mohamed Triki** | `feature/maintenance-grpc`, `feature/resilience4j`, `feature/database-postgresql`, `feature/monitoring`, `feature/notification-service`, `feature/transactional-outbox`, `feature/keycloak-auth`, `feature/frontend`, `feature/US-077-reporting-service` | #1 service gRPC et `.proto` · #7 PostgreSQL · #130 supervision RabbitMQ · #138 pagination (US-012) |
| **Omar Ezzeddine** | `feature/api-gateway` | #4 Gateway et routage SOAP · #32 résilience et erreurs de la Gateway, tests (US-038) |
| **Ibrahim Ben Abdallah** | `feature/warranty-soap`, `feature/asset-register-warranty`, `feature/warranty-expiring-list`, `feature/demo-resilience`, `feature/newman`, `docs/us-037-contracts`, `feature/us-041-postgresql-testcontainers` | #2 service SOAP et XSD · #21 opérations SOAP · #139 contrats (US-037) · #140 Testcontainers (US-041) |
| **Yessine Koubaa** | `feature/asset-service`, `feature/services-integration` | #5 service REST · #19 ETag et OpenAPI (US-057) · #20 tests WebMvc · #25 recommandations · #142 README Asset (US-033) |

### B.2 Avancement (au 03/12/2026)

Équipe : **71 tâches terminées sur 80 (89 %)**, 288 points sur 323 (89 %). Le travail minimum exigé par le sujet est terminé à 87 % ; il reste surtout les tâches communes de fin de projet (README, rapport, soutenance).

| Membre | Travail minimum terminé | Avancement | Innovation (épic EP-11) | Reste à faire |
|---|---:|---:|---|---|
| Mohamed Triki | 26 / 30 | 93 % | 17 tâches (dont Audit et Reporting) | US-033, US-034, US-035 (communes), BUG-002 (en revue) |
| Yessine Koubaa | 22 / 25 | 93 % | 1 tâche (recommandations) | US-033, US-034, US-035 (communes) |
| Ibrahim Ben Abdallah | 24 / 28 | 89 % | 2 tâches (Testcontainers, notifications temps réel) | communes + US-056 (schéma d'architecture) |
| Omar Ezzeddine | 15 / 22 | 64 % | — | communes + US-044, US-049, US-051 (Docker) |

### B.3 Parties de la soutenance et responsables

La démonstration (10/12/2026) est faite par **une seule personne**, d'un bout à l'autre ([scénario](../soutenance/SCENARIO_DEMO.pdf)). Chaque partie garde un responsable : celui qui l'a réalisée, et sur qui portent d'abord les questions individuelles.

| Temps | Responsable | Partie | Démonstration en direct |
|---|---|---|---|
| 2 min | Mohamed Triki | Problème, architecture, choix des protocoles | `docker compose up`, Grafana : tous les services UP |
| 3 min | Yessine Koubaa | Asset Service (REST) : ressources, codes HTTP, validation, OpenAPI, ETag | Swagger via la Gateway ; inventaire du parc tunisien dans le front-end ; erreur 400 / 404 / 409 |
| 3 min | Ibrahim Ben Abdallah | Warranty Service (SOAP) : XSD avant le code, WSDL, SOAP Fault | WSDL via la Gateway ; `CheckWarranty` ; Fault `WARRANTY_NOT_FOUND` (AST-005) |
| 3 min | Mohamed Triki | Maintenance (gRPC) : unaire, streaming, statuts, deadline ; Audit et Reporting | Panne de bout en bout REST → SOAP → gRPC, suivi en direct, 409 sur une transition interdite ; tableau de bord GraphQL |
| 3 min | Omar Ezzeddine | Gateway et résilience : routage, CORS, circuit breaker, repli 503 | `docker compose stop warranty-service` : déclaration acceptée (repli `UNKNOWN`), circuit OPEN puis CLOSED dans Grafana |
| 1 min | Tous | Difficultés, limites, pistes | — |

Déroulé détaillé, commandes et questions types : [docs/soutenance/SOUTENANCE.md](../soutenance/SOUTENANCE.md).

## Annexe C — Tailles des images Docker (US-044)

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

## Annexe D — Autres difficultés rencontrées

| Difficulté | Ce qui se passait | Solution retenue |
|---|---|---|
| **Identifiants différents d'un service à l'autre** | Le Reporting Service attendait un identifiant numérique de demande de maintenance, alors que le Maintenance Service envoie un UUID : les KPI d'intervention restaient à zéro | Identifiant traité comme une chaîne dans le read model ; tests réécrits avec des UUID comme en production |
| **Traduire les erreurs entre protocoles** | Un SOAP Fault ou un statut gRPC doit devenir un code HTTP compréhensible | Correspondance centralisée : `NOT_FOUND` → 404, `FAILED_PRECONDITION` → 409, `DEADLINE_EXCEEDED` → 504, indisponible → 503, au format Problem Details |
| **Démarrage ordonné** | Un service démarré avant sa base ou RabbitMQ échouait ; des événements de démo partaient avant que les files existent | Healthchecks et `depends_on: condition: service_healthy` ; l'Asset Service attend que les consommateurs aient déclaré leurs files |
| **Encodage sous Windows** | Les accents des corps JSON passés à `curl` en argument depuis Git Bash étaient abîmés (HTTP 400) | Corps envoyés depuis un fichier UTF-8 (`--data-binary @fichier`) dans les scripts de démo |

<div style="page-break-before:always"></div>

## Annexe E — Parcours de l'interface et des outils (9 décembre 2026)

Parcours rejoué sur la stack Docker la veille de la soutenance, avec le compte administrateur `mohamed.triki` puis le compte employé `demo`. Chaque écran correspond à une opération réellement effectuée. Le support complet (30 captures, dans l'ordre de la soutenance) est dans [CAPTURES.pdf](../soutenance/CAPTURES.pdf).

### E.1 Opérations dans l'application

![Création d'un équipement](../soutenance/captures/05-front-creation-equipement.png)
*Figure 26 — Création d'un équipement (`POST /api/v1/equipments`) ; il est enregistré « Disponible » sous l'étiquette `AST-DEMO-8179`.*

![Déclarer une panne](../soutenance/captures/09-front-declarer-panne.png)
*Figure 27 — Déclaration d'une panne sur `AST-009` avec une intervention planifiée le 10/12 à 09:00.*

![Panne déclarée](../soutenance/captures/10-front-panne-declaree.png)
*Figure 28 — Résultat : garantie vérifiée en SOAP, demande et intervention créées en gRPC, équipement « En maintenance ».*

![Intervention en cours](../soutenance/captures/12-front-intervention-en-cours.png)
*Figure 29 — « Démarrer » : la transition `SCHEDULED → IN_PROGRESS` apparaît aussitôt dans le suivi en temps réel (streaming gRPC relayé en SSE).*

![Messagerie](../soutenance/captures/14-front-messagerie.png)
*Figure 30 — Discussion entre l'employé et le service IT sur l'intervention (Notification Service, gRPC).*

![Notifications](../soutenance/captures/17-front-notifications.png)
*Figure 31 — Notifications créées à partir des événements RabbitMQ, dont l'escalade d'une demande non prise en charge.*

![Portail employé](../soutenance/captures/18-portail-mes-equipements.png)
*Figure 32 — Compte `demo` (rôle EMPLOYEE) : le menu se réduit au portail ; l'employée voit ses équipements et peut déclarer une panne.*

### E.2 Les outils derrière l'application

![GraphiQL](../soutenance/captures/32-graphiql-dashboard.png)
*Figure 33 — Reporting Service : une seule requête GraphQL renvoie les chiffres du tableau de bord, calculés à partir des événements (CQRS).*

![Exchange RabbitMQ](../soutenance/captures/33-rabbitmq-exchange-bindings.png)
*Figure 34 — L'exchange topic `assetpilot.events` et ses liaisons : chaque service abonne sa file aux clés qui l'intéressent.*

![Files RabbitMQ](../soutenance/captures/34-rabbitmq-files.png)
*Figure 35 — Une file par consommateur, une DLQ par file, et la file à TTL qui déclenche l'escalade.*

![Rôles Keycloak](../soutenance/captures/36-keycloak-roles.png)
*Figure 36 — Keycloak : les rôles métier `EMPLOYEE`, `IT_AGENT` et `ADMIN` du realm `assetpilot`.*

![Prometheus](../soutenance/captures/38-prometheus-cibles.png)
*Figure 37 — Prometheus collecte les métriques des 7 services et de RabbitMQ : toutes les cibles sont « UP ».*

![Trace Jaeger](../soutenance/captures/39-jaeger-trace.png)
*Figure 38 — La panne de la figure 28 en une seule trace Jaeger : 7 services, 29 spans (Gateway → Asset → Warranty en SOAP → Maintenance en gRPC → RabbitMQ → Notification, Audit, Reporting).*

![Dépendances Jaeger](../soutenance/captures/40-jaeger-dependances.png)
*Figure 39 — Carte des dépendances déduite des traces réelles : elle retrouve le schéma d'architecture du rapport.*
