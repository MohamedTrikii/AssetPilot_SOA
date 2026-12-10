<div class="cover">
<div class="cover-top">
<img class="cover-logo" src="logo-iit.png" alt="Logo de l'IIT">
<p class="cover-school">IIT — Institut International de Technologie</p>
<p class="cover-module">Mini-projet <em>Architecture SOA et Services Web</em></p>
<p>Classe 3 GLID G1 · Année universitaire 2026/2027</p>
</div>
<div class="cover-title">
<p class="cover-kind">Rapport final</p>
<h1>AssetPilot</h1>
<p class="cover-subtitle">Gestion du parc informatique d'une entreprise<br>en architecture orientée services (REST, gRPC, SOAP)</p>
</div>
<div class="cover-people">
<p class="cover-label">Réalisé par</p>
<p>Mohamed Triki<br>Omar Ezzeddine<br>Ibrahim Ben Abdallah<br>Yessine Koubaa</p>
<p class="cover-label">Encadrante</p>
<p>Dr. Ing. Ghada Feki</p>
</div>
<div class="cover-bottom">
<p>Soutenance : 10 décembre 2026</p>
<p>Dépôt : https://github.com/MohamedTrikii/AssetPilot_SOA</p>
</div>
</div>

> Toutes les captures et réponses de ce rapport viennent de la vraie application, lancée avec Docker et jouée les 2 et 9 décembre 2026. Rien n'est simulé.

## 1. Le problème

**D'où vient l'idée.** Ce problème a été rencontré pendant un stage, dans une société internationale répartie sur plusieurs sites, avec de nombreux biens et équipements informatiques à suivre.

**Les données de l'application sont fictives** (sites, employés, équipements), pour ne publier aucune information réelle de cette société.

| Problème constaté | Ce qu'AssetPilot apporte |
|---|---|
| On ne sait pas qui détient quel portable | L'inventaire et l'historique des affectations |
| Une garantie expire sans que personne ne le voie | La garantie vérifiée chez le fournisseur, et une alerte 30 jours avant |
| Une panne signalée par téléphone se perd | La déclaration en un clic, et l'intervention suivie en direct |

**Contrainte :** la panne d'un composant ne doit jamais bloquer les autres. Par exemple, si le fournisseur de garanties ne répond plus, on doit quand même pouvoir déclarer une panne.

## 2. L'architecture

<img src="../architecture/architecture-simple.png" alt="Schéma d'architecture d'AssetPilot" style="max-height:60mm">

*Figure A — Architecture. Flèches pleines : appels directs ; pointillés : événements.*

- **6 services métier**, chacun avec **sa propre base PostgreSQL** : aucun ne lit la base d'un autre.
- **1 API Gateway** : la seule adresse que connaît le navigateur.
- **Keycloak** pour la connexion et les rôles, **RabbitMQ** pour les événements.

| Service | Ce qu'il fait | Protocole | Pourquoi ce protocole |
|---|---|---|---|
| API Gateway | Porte d'entrée, sécurité | REST | Une seule adresse ; sécurité et erreurs gérées au même endroit |
| Asset | Équipements, employés, affectations ; appelle les autres services | REST | C'est ce que parle un navigateur ; documenté dans Swagger |
| Warranty | Garanties (simule le fournisseur) | SOAP | Partenaire externe : contrat strict et erreurs normalisées |
| Maintenance | Pannes et interventions | gRPC | Appels internes rapides ; streaming pour le suivi en direct |
| Notification | Alertes et emails | Événements + gRPC | Une alerte ne doit jamais bloquer l'utilisateur |
| Audit | Journal infalsifiable | Événements + gRPC + SOAP | Garder la trace de chaque événement, sans modification possible |
| Reporting | Chiffres du tableau de bord | GraphQL | Une requête rend exactement les chiffres affichés |

## 3. Les fonctionnalités

| Fonctionnalité | Ce que fait l'utilisateur | Service et protocole |
|---|---|---|
| Inventaire | Chercher et filtrer les équipements, en créer, les modifier, les mettre hors service | Asset, REST |
| Affectations | Demander une suggestion d'équipement, l'affecter à un employé, enregistrer sa restitution | Asset, REST |
| Garanties | Lire la garantie et le contrat d'un équipement, voir celles qui expirent, les renouveler | Asset → Warranty, SOAP |
| Alerte de garantie | Chaque matin à 8 h, alerte pour chaque garantie qui expire dans les 30 jours | Asset (SOAP) → RabbitMQ → Notification |
| Déclaration de panne | Déclarer une panne en un clic, avec planification immédiate si besoin | Asset (REST) → Warranty (SOAP) → Maintenance (gRPC) |
| Suivi d'intervention | Planifier, démarrer, terminer ou annuler ; le statut s'affiche en direct | Maintenance, gRPC et streaming → SSE |
| Discussion | Échanger des messages entre l'employé et le service IT, dans l'intervention | Asset → Notification, gRPC → SSE |
| Notifications et emails | Cloche en direct, marquer comme lu, choisir ses canaux (application, email) | RabbitMQ → Notification, gRPC → SSE ; SMTP |
| Escalade | Une demande sans intervention après 30 minutes est signalée aux agents et à l'administrateur | Maintenance, message RabbitMQ différé |
| Tableau de bord | État du parc, affectations en cours ; chiffres consolidés en GraphQL | Asset (REST), Reporting (GraphQL) |
| Portail employé | « Mes équipements » et « Mes tickets », filtrés par l'`employee_id` du jeton | Asset (REST), Maintenance (gRPC) |
| Journal d'audit | Chaque événement est enregistré, chaîné par SHA-256 ; consulté par export SOAP signé (pas d'écran dans l'interface) | Audit, RabbitMQ, gRPC, SOAP |

## 4. Comment chaque protocole est mis en œuvre

**REST — Asset Service**

- Ressources `/api/v1/equipments`, `/employees` et `/assignments`, avec les verbes HTTP standards.
- Codes 201, 204, 400, 404, 409 et 503 ; entrées validées par `@Valid`.
- Erreurs centralisées (`@RestControllerAdvice`) au format **Problem Details** (RFC 7807).
- Spécification **OpenAPI** générée par springdoc ; **ETag** contre les modifications concurrentes.

**SOAP — Warranty Service**

- Contrat `warranty.xsd` **écrit avant le code** ; WSDL publié sur `/ws/warranties.wsdl`.
- 5 opérations : `CheckWarranty`, `GetWarrantyDetails`, `RegisterWarranty`, `RenewWarranty`, `ListExpiringWarranties`.
- Erreurs métier en **SOAP Fault**, avec un code (`WARRANTY_NOT_FOUND`) défini dans le XSD.
- Intercepteurs : validation contre le XSD et journalisation.

**gRPC — Maintenance Service**

- Contrat `maintenance.proto` versionné (`assetpilot.maintenance.v1`).
- RPC unaires (créer une demande, planifier, changer le statut) et un RPC en **streaming** (`TrackInterventionStatus`), relayé au navigateur en SSE.
- Statuts typés : `FAILED_PRECONDITION` devient HTTP 409, `NOT_FOUND` devient 404.
- **Deadline de 3 s** sur chaque appel.

**Événements — RabbitMQ**

- Exchange `assetpilot.events`, une file par consommateur, une file de rejet (DLQ).
- **Outbox transactionnelle** : l'événement est enregistré avec la donnée, puis publié. Rien n'est perdu.
- Un événement reçu deux fois n'est appliqué qu'une fois.

**Temps réel — notifications, messages et suivi**

Le navigateur ne parle pas gRPC. L'Asset Service garde donc un flux gRPC ouvert vers le service concerné, et le relaie au navigateur en **SSE** (Server-Sent Events) : une connexion HTTP qui reste ouverte, où le serveur envoie chaque nouveauté.

| Ce qui s'affiche en direct | Chemin |
|---|---|
| Statut d'une intervention | Maintenance → streaming gRPC `TrackInterventionStatus` → Asset → SSE `/interventions/{id}/status-stream` |
| Notification (cloche) | Événement RabbitMQ → Notification → streaming gRPC `StreamNotifications` → Asset → SSE `/notifications/stream` |
| Message de la discussion | REST → Asset → gRPC `SendMessage` → Notification, puis le même flux que la cloche |

Pour un message, étape par étape :

1. L'agent écrit « Technicien en route » : le navigateur envoie `POST /interventions/{id}/messages` à la Gateway, qui transmet à l'Asset Service.
2. L'Asset Service appelle le Notification Service en gRPC (`SendMessage`).
3. Le Notification Service enregistre le message dans sa base, puis crée une notification pour l'autre personne, ici l'employée.
4. Une fois l'enregistrement validé, il pousse cette notification dans le flux gRPC `StreamNotifications` de l'employée.
5. L'Asset Service la relaie en SSE au navigateur de l'employée.
6. Le navigateur recharge le fil de discussion (`ListMessages`) : le message apparaît sans recharger la page, avec une petite alerte.

Si la connexion SSE se coupe, le navigateur la rouvre seul au bout de quelques secondes, avec un jeton à jour.

<div style="display:flex;gap:8px;align-items:flex-start;margin:4pt 0"><img src="captures/rt-messagerie.png" alt="Intervention en cours : suivi en temps réel et discussion avec le service IT" style="width:calc(50% - 4px);max-height:none;margin:0;border:1px solid #ddd"><img src="captures/rt-notifications.png" alt="Cloche ouverte et alerte affichée en direct" style="width:calc(50% - 4px);max-height:none;margin:0;border:1px solid #ddd"></div>

*Figure B — À gauche, une intervention en cours : le suivi « En direct » (streaming gRPC relayé en SSE) et la discussion avec le service IT. À droite, la cloche et l'alerte qui apparaît en bas, sans recharger la page.*

<img src="captures/rt-discussion.png" alt="Discussion entre l'employée et le service IT dans une intervention" style="width:80%;margin-left:auto;margin-right:auto;max-height:none;margin:4pt 0;border:1px solid #ddd">

*Figure C — La discussion vue par l'employée (compte `demo`) : les messages du service IT à gauche, les siens à droite. Chaque message envoyé par l'agent arrive chez elle en direct, sans recharger la page.*

**Audit et Reporting**

- **Audit** : journal en ajout seul, chaque entrée chaînée à la précédente par SHA-256 ; `VerifyChain` trouve une entrée falsifiée ; export SOAP signé (WS-Security).
- **Reporting** (CQRS) : des tables de lecture alimentées par les événements, exposées en **GraphQL** ; `rebuildProjections` les reconstruit en rejouant le journal d'audit par gRPC.

**Les bonnes pratiques d'architecture**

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

## 5. Les technologies

| Technologie | Où | Pourquoi |
|---|---|---|
| Java 17, Spring Boot 3.3 | Les 6 services métier | Un projet Maven par service |
| Spring Cloud Gateway | Gateway (port 8083) | Routes, contrôle du jeton |
| PostgreSQL 16, Flyway | Une base par service | Données séparées ; schéma versionné |
| Keycloak 26 | Connexion et rôles | Standard OpenID Connect, jeton JWT |
| RabbitMQ 3.13 | Événements | Découpler les services, ne rien perdre |
| Resilience4j 2.2 | Appels SOAP et gRPC | Timeout, 3 tentatives, circuit breaker, repli |
| Prometheus, Grafana, Jaeger | Supervision | Voir une panne, suivre une requête |
| React 19, Vite, MUI | Front-end (port 5173) | Interface des parcours métier |
| Docker Compose | Toute la plateforme | Une commande ; limites CPU et mémoire |
| GitHub Actions | Intégration continue | Construit et teste chaque Pull Request |
| JUnit, Testcontainers, Newman | Tests | Chaque protocole, avec de vraies bases |
| MailHog | Emails en démonstration | Voir les emails sans en envoyer |

## 6. Les rôles

| Rôle (compte de démo) | Peut | Ne peut pas |
|---|---|---|
| Employé (`employe`) | Voir ses équipements et ses tickets, déclarer une panne, écrire au service IT | Voir tout le parc, le modifier |
| Agent IT (`agent`) | En plus : gérer équipements, affectations, interventions ; garanties SOAP ; tableau GraphQL | Supprimer |
| Administrateur (`admin`) | Tout, y compris supprimer et la supervision Actuator | — |

- Le mot de passe de chaque compte de démo est son identifiant.
- La Gateway vérifie les rôles à chaque requête : sans jeton **401**, rôle insuffisant **403**.

## 7. Qui a fait quoi

| Membre | Responsable de | Principales réalisations |
|---|---|---|
| **Mohamed Triki** | Maintenance (gRPC) et intégration | Contrat `.proto` et streaming · résilience · Docker, CI, supervision · RabbitMQ, Notification, Audit, Reporting · Keycloak · front-end React |
| **Omar Ezzeddine** | API Gateway | Routes REST et SOAP · circuit breaker · erreurs Problem Details · correctif de la panne en cascade (avec Mohamed) · tests d'intégration, Postman |
| **Ibrahim Ben Abdallah** | Warranty (SOAP) | XSD et WSDL · 5 opérations · SOAP Faults · intercepteurs · Newman en CI · notifications temps réel dans le front-end |
| **Yessine Koubaa** | Asset (REST) | Équipements, employés, affectations · orchestration REST → SOAP → gRPC · ETag · OpenAPI · tests WebMvc |

Chaque tâche a sa branche, sa Pull Request et ses commits (détail en annexe B).

## 8. Démonstrations en captures réelles

Toutes les requêtes passent par la Gateway (`http://localhost:8083`). Sorties complètes en annexe A.

### Cas 0 — Tout démarre en une commande

`docker compose up -d --build` démarre 7 services, 6 bases et l'infrastructure.

<img src="captures/00-grafana-etat-nominal.png" alt="Grafana, état nominal" class="fig">

*Figure 1 — Grafana : les 7 services **UP**, les 5 circuit breakers **CLOSED**.*

### Cas réel — Une entreprise tunisienne, de l'achat d'un portable à la panne

| Étape | Ce qui se passe | Résultat réel |
|---|---|---|
| 1 | Achat d'un HP ProBook pour Sfax, garantie enregistrée (REST → SOAP) | 201 ; garantie active jusqu'au 14/09/2028 |
| 2 | Rania Trabelsi, comptable, rejoint l'agence de Sfax | 201 |
| 3 | Le portable lui est affecté | 201 ; statut « Affecté » |
| 4 | Écran noir après une coupure de courant : panne déclarée (REST → SOAP → gRPC) | 201 ; intervention planifiée ; « En maintenance » |
| 5a | Le technicien tente de clôturer sans avoir commencé | **409** : transition interdite |
| 5b | Il démarre puis termine l'intervention | 200 ; alertes et emails envoyés |
| 6 | Le serveur de garanties tombe pendant une nouvelle déclaration | Déclaration acceptée, garantie « inconnue » |

<div style="display:flex;gap:8px;align-items:flex-start;margin:4pt 0"><img src="captures/tn-11-front-garantie-zoom.png" alt="Fiche du portable AST-TN-1845" style="width:calc(50% - 4px);max-height:none;margin:0;border:1px solid #ddd"><img src="captures/tn-13-front-intervention-zoom.png" alt="Intervention terminée" style="width:calc(50% - 4px);max-height:none;margin:0;border:1px solid #ddd"></div>

*Figure 2 — À gauche, la garantie lue en SOAP ; à droite, l'intervention terminée, suivie en direct.*

<img src="captures/tn-30-jaeger-trace.png" alt="Trace Jaeger de la déclaration" style="max-height:72mm">

*Figure 3 — Jaeger : une déclaration traverse **5 services** en 404 ms (Gateway → Asset → Warranty → Maintenance → Notification).*

<img src="captures/tn-24-grafana-circuits-etat.png" alt="Circuits pendant la panne" style="max-height:38mm">

*Figure 4 — Le serveur de garanties est arrêté : seul son circuit, `warranty` (en orange), change d'état ; les autres restent verts. La panne ne touche pas le reste de l'application.*

**Résultat :** pendant l'arrêt, chaque déclaration de panne est acceptée (**201**), avec une garantie « inconnue ». Au premier essai, elles étaient toutes refusées (503) ; c'est corrigé (voir section 9, première difficulté).

### Cas 1 — REST : créer un équipement

`POST /api/v1/equipments` : réponse **201**. Champ manquant : 400. Identifiant inconnu : 404.

<img src="captures/r1-rest-creation.png" alt="Équipement créé" class="fig">

*Figure 5 — L'équipement créé, avec sa version renvoyée dans l'en-tête **ETag**.*

### Cas 2 — SOAP : lire une garantie, recevoir un SOAP Fault

<img src="captures/r2-soap-garantie.png" alt="Garantie lue en SOAP" class="fig">

*Figure 6 — Le portable `AST-006` est couvert jusqu'au 7 août 2029 : réponse SOAP réelle.*

Sur un équipement sans contrat (`AST-999`), le service renvoie un SOAP Fault (extrait) :

    <faultstring>WARRANTY_NOT_FOUND</faultstring>
    <ns2:errorMessage>Aucune garantie trouvée pour l'équipement avec l'identifiant : AST-999</ns2:errorMessage>

### Cas 3 — gRPC : déclarer une panne et la suivre en direct

Un clic sur « Déclarer une panne » enchaîne **REST → SOAP → gRPC**.

<img src="captures/r3-grpc-panne.png" alt="Panne déclarée" class="fig">

*Figure 7 — À gauche, la garantie vérifiée en SOAP ; à droite, la demande et l'intervention créées en gRPC.*

<img src="captures/r4-grpc-suivi.png" alt="Suivi en temps réel" class="fig">

*Figure 8 — « Démarrer » : la transition s'affiche aussitôt, grâce au streaming gRPC.*

Clôturer une intervention qui n'a pas commencé est refusé :

    HTTP/1.1 409
    "detail":"Transition interdite : SCHEDULED -> COMPLETED", "remoteCode":"FAILED_PRECONDITION"

### Cas 4 à 6 — Un service tombe, le reste tient

- **Warranty arrêté** : les déclarations passent, avec la garantie « inconnue » (cas réel).
- **Asset arrêté** : la Gateway répond tout de suite **503**, puis 200 dès le redémarrage.
- **Notification arrêté** : 20 pannes déclarées, toutes en **201**. Les 20 événements attendent dans RabbitMQ et sont tous livrés au redémarrage.

![File RabbitMQ des notifications](captures/06-grafana-notifications-file.png)
*Figure 9 — La file monte pendant l'arrêt, puis se vide d'un coup au redémarrage.*

![MailHog après la reprise](captures/06-mailhog-apres-reprise.png)
*Figure 10 — Juste après le redémarrage, les 20 emails arrivent au service IT.*

### Cas 7 — Sécurité : chaque rôle voit ce qui le concerne

<img src="captures/r5-portail-employe.png" alt="Portail employé" class="fig-small">

*Figure 11 — Compte employé : menu réduit, seulement son équipement et le bouton « Déclarer une panne ».*

### Cas 8 — Tableau de bord en GraphQL

<img src="captures/r6-graphiql.png" alt="Requête GraphQL du tableau de bord" class="fig-medium">

*Figure 12 — La requête `dashboard` et sa réponse réelle : 28 équipements, 29 pannes dont 22 escaladées.*

### Cas 9 — Audit : où sont les traces, et comment les voir

L'Audit n'a **pas d'écran** dans l'interface : c'est un service de contrôle. Il reçoit chaque événement par RabbitMQ et le garde dans sa propre base, `auditdb`, table `audit_events`.

| Ce qui est enregistré | Exemple |
|---|---|
| Quoi | `maintenance.request.created` (panne déclarée) |
| Sur quel équipement | `AST-001` |
| Quand | `occurredAt`, à la microseconde |
| Par quel service | `maintenance-service` |
| Qui | l'employé, quand c'est lui qui agit (`employee:7`) |
| La preuve | `hash` de la ligne, et `previousHash` de la ligne d'avant |

**1. L'export SOAP signé, pour un auditeur.** L'opération `ExportAuditTrail` (WSDL : `http://localhost:8086/ws/audit.wsdl`) rend les événements d'une période. La réponse est signée (WS-Security) et dit si la chaîne est intacte : `chainValid = true`.

<img src="captures/audit-export-soap.png" alt="Réponse de l'export SOAP du journal d'audit" class="fig">

*Figure 13 — L'export réel : 3 événements, `chainValid = true`. Le `previousHash` de l'entrée 119 est le `hash` de l'entrée 118 : les lignes sont chaînées.*

**2. La table en base : on ne peut qu'ajouter.** Un trigger PostgreSQL refuse toute modification ou suppression. Si quelqu'un passait outre, la chaîne SHA-256 serait cassée et l'export répondrait `chainValid = false`.

<img src="captures/audit-base.png" alt="Table audit_events et suppression refusée" class="fig">

*Figure 14 — Les 5 dernières lignes, chacune reliée à la précédente par son hash ; la suppression est refusée par la base.*

<div style="break-before:page"></div>

## 9. Difficultés et perspectives

**Difficultés rencontrées, et la technique qui les a réglées**

| Le problème | La technique | Comment elle l'a réglé |
|---|---|---|
| Quand Warranty était lent, **toute l'API tombait** : la Gateway coupait à 1 s, l'Asset Service attendait plus longtemps. | **Resilience4j** (timeout) | Délai de la Gateway plus long que le pire cas du service appelé, vérifié par un test (PR #146). |
| Warranty en panne **bloquait les déclarations** de panne. | **Circuit breaker** et repli (Resilience4j) | Après plusieurs échecs, le circuit s'ouvre : la panne est acceptée avec une garantie « inconnue ». |
| Une garantie introuvable renvoyait **503** au lieu de 404. | **Codes d'erreur typés** (SOAP Fault, statuts gRPC) | Les erreurs métier passent telles quelles (404, 409) ; seules les vraies pannes donnent 503 (PR #146). |
| Si un service tombait juste après un enregistrement, **l'événement était perdu**. | **Outbox** et file de rejet (RabbitMQ) | L'événement est enregistré dans la même opération que la donnée, puis envoyé ; un message en échec va dans une file à part. |
| Deux agents modifiaient la même fiche : **le dernier écrasait l'autre**. | **ETag** (`If-Match`) | La deuxième modification reçoit 412 et une fenêtre de conflit. |
| Le navigateur **ne parle pas gRPC**, mais le suivi devait être en direct. | **SSE** | L'Asset Service garde le flux gRPC et le relaie au navigateur en SSE. |
| On ne voyait pas **quel service était tombé**, ni l'état des circuits. | **Prometheus + Grafana** | Prometheus collecte l'état et les métriques de chaque service ; Grafana affiche UP/DOWN et les circuits (Figures 1 et 4). |
| On ne pouvait pas prouver que **les notifications n'étaient pas perdues** pendant un arrêt. | **Prometheus** (métriques RabbitMQ par file) | Grafana montre la file qui monte pendant l'arrêt, puis se vide au redémarrage (Figure 9). |
| Une déclaration traverse 5 services : **difficile de savoir où ça bloque**. | **Jaeger** (traçage distribué) | Une seule trace montre chaque service et sa durée (Figure 3). |

**Perspectives**

- Une application mobile sur la même Gateway, avec un **QR code ou un code-barres** collé sur chaque équipement : en le scannant, l'employé déclare une panne et le technicien ouvre la fiche, sans rien taper.
- Kubernetes : plusieurs instances, sondes de santé.
- Alertes Prometheus et tests de contrat entre services.

Ces perspectives sont planifiées au **Sprint 6 – Évolutions** du backlog (US-079 à US-083), avec le license-service reporté du Sprint 5 (US-078).

<div style="break-before:page"></div>

## 10. Conclusion

AssetPilot est né d'un besoin réel, vu en stage : une société répartie sur plusieurs sites, qui ne savait pas toujours qui détenait quel portable, voyait des garanties expirer sans le savoir et perdait des pannes signalées par téléphone. À la fin du projet, ce besoin est couvert par une plateforme qui fonctionne de bout en bout.

**Ce que nous avons livré**

| Objectif | Résultat |
|---|---|
| Suivre le parc | Inventaire, affectations et restitutions, historique par employé |
| Ne plus rater une garantie | Garantie lue chez le fournisseur en SOAP, alerte 30 jours avant la fin, renouvellement |
| Traiter une panne sans téléphoner | Déclaration en un clic, suivi en direct, discussion avec le service IT, emails |
| Donner à chacun sa vue | Trois rôles avec Keycloak : l'employé ne voit que son matériel |
| Résister aux pannes | Quand un service tombe, les autres continuent (circuit breaker, outbox) |
| Prouver ce qui s'est passé | Journal d'audit chaîné par SHA-256, traces Jaeger, tableaux Grafana |

**Les bons choix d'architecture**

Chaque protocole est utilisé là où il a du sens : **REST** pour le navigateur, **SOAP** pour le fournisseur de garanties, **gRPC** entre nos services, **RabbitMQ** pour tout ce qui peut attendre, **GraphQL** pour le tableau de bord. Chaque service a sa propre base, et une seule commande démarre toute la plateforme.

**Ce que nous avons appris**

- Les vrais problèmes sont apparus en provoquant de vraies pannes, pas en écrivant le code. Chacun a été corrigé, puis protégé par un test.
- Un système distribué se surveille : Prometheus, Grafana et Jaeger montrent quel service est tombé et où une requête bloque.
- Travailler à quatre avec des branches, des Pull Requests, une CI et un backlog par sprint nous a appris à livrer souvent, sans casser le travail des autres.

**Et après**

La même Gateway pourra servir une application mobile : un QR code sur chaque équipement suffira pour ouvrir sa fiche ou déclarer une panne. Kubernetes permettra de lancer plusieurs instances de chaque service, et des alertes automatiques préviendront l'équipe avant les utilisateurs.
