<style>h2{break-before:page} h2:first-of-type{break-before:auto} h3,h4{break-after:avoid} table{page-break-inside:avoid} pre{font-size:8.5pt;white-space:pre-wrap}</style>

# AssetPilot — Scénario de la démonstration

**Soutenance du 10/12/2026** · 15 minutes de démonstration · **un seul présentateur**, aux commandes du début à la fin · tout se passe sur la vraie stack Docker.
Préparation (la veille, 30 minutes avant) et questions types : [guide de soutenance](SOUTENANCE.md). Si la machine lâche : [CAPTURES.pdf](CAPTURES.pdf), dans le même ordre que ce scénario.

**Une capture réelle accompagne chaque étape** (application lancée avec Docker), pour suivre le déroulé sans la stack.

**Trois versions dans ce document :** la **version courte** (5 min), la **version complète** qui montre chaque fonction de l'interface une fois (20 min), puis la **version technique** (15 min, fil rouge AST-009) avec terminal, WSDL et pannes provoquées.

## Version courte — démo en 5 minutes

Chaque protocole est montré une fois, et les trois rôles passent. **Tout est prêt avant** : fenêtre normale connectée en `employe` / `employe`, fenêtre privée en `agent` / `agent`, onglets MailHog et GraphiQL ouverts.

| Temps | Qui | À faire | À dire : service et protocole | Capture |
|---|---|---|---|---|
| **0:00** | `agent` | **Tableau de bord**, puis **Équipements** : taper « Lenovo » dans la recherche. | « L'agent est connecté par **Keycloak** : son jeton porte le rôle IT_AGENT, et la **Gateway** le vérifie à chaque requête. L'inventaire vient de l'**Asset Service**, en **REST**. » | <img src="captures/04-front-equipements.png" alt="Capture 0:00" width="160"> |
| **0:30** | `agent` | **Nouvel équipement** `AST-2026-100` → **Créer**. | « Un `POST`, et l'API répond **201 Created**. Chaque fiche a une version, l'ETag : deux modifications ne s'écrasent pas. » | <img src="captures/06-front-equipement-cree.png" alt="Capture 0:30" width="160"> |
| **1:00** | `agent` | Fiche **AST-006** → onglet **Garantie** → **Voir le contrat**. | « L'Asset Service interroge le fournisseur, le **Warranty Service**, en **SOAP**. Le contrat XSD a été écrit avant le code. » | <img src="captures/07-front-garantie-soap.png" alt="Capture 1:00" width="160"> |
| **1:30** | `employe` | Menu réduit → **Mes équipements** → AST-006 → **Déclarer une panne** : « Écran noir » → valider. | « Rania ne voit que son matériel. **Un clic, trois protocoles** : REST jusqu'à l'Asset Service, SOAP pour la garantie, puis **gRPC** vers le **Maintenance Service**. Ensuite, l'événement part dans **RabbitMQ**. » | <img src="captures/09-front-declarer-panne.png" alt="Capture 1:30" width="160"> |
| **2:15** | `agent` | La **cloche** sonne → **Interventions** → la demande → **Planifier**. | « RabbitMQ a prévenu le **Notification Service**, qui pousse l'alerte en direct : streaming gRPC, puis SSE vers le navigateur. La planification est un appel gRPC. » | <img src="captures/17-front-notifications.png" alt="Capture 2:15" width="160"> |
| **2:45** | les deux | Rania : **Mes tickets → Ouvrir**. Agent : **Démarrer**, puis le message « Technicien en route ». Chez Rania, statut et message apparaissent **sans recharger**. | « Le suivi est un **streaming serveur gRPC** : une demande, plusieurs réponses, relayé au navigateur en SSE. Les messages passent par le Notification Service, en gRPC. » | <img src="captures/12-front-intervention-en-cours.png" alt="Capture 2:45" width="160"> |
| **3:30** | `agent` | **Terminer**. Puis AST-2026-100 → **Supprimer** → **403**. | « La Gateway refuse la suppression au rôle IT_AGENT. Seul l'administrateur peut supprimer. » | <img src="captures/13-front-intervention-terminee.png" alt="Capture 3:30" width="160"> |
| **4:00** | onglets | **MailHog** : l'email « Intervention terminée » de Rania → **Release** → montrer le téléphone. | « L'email est envoyé par le Notification Service, déclenché par un événement RabbitMQ. » | <img src="captures/41-mailhog-email.png" alt="Capture 4:00" width="160"> |
| **4:30** | onglets | **GraphiQL** → ▶ : les chiffres comptent la panne. | « Le **Reporting Service** répond en **GraphQL**. C'est du CQRS : il garde sa propre copie des chiffres, construite à partir des événements. » | <img src="captures/32-graphiql-dashboard.png" alt="Capture 4:30" width="160"> |
| **5:00** | — | Phrase finale. | « REST pour le web, SOAP pour le fournisseur, gRPC entre nos services, RabbitMQ pour ce qui peut attendre. Et si un service tombe, les autres continuent. » | — |

**Gardé pour les questions du jury :** la résilience (`./scripts/demo-resilience.sh` avec Grafana), Jaeger, les affectations et les employés, le renouvellement d'une garantie.

**Pour tenir les 5 minutes :** dire la phrase des trois protocoles pendant le chargement de la panne ; si la cloche tarde, passer directement à **Interventions**.

## Version complète — toutes les fonctions de l'interface (20 min)

Chaque fonction apparaît **une seule fois**, et chaque étape dit quel service et quel protocole travaillent. Une seule histoire, sans retour en arrière : l'**agent** gère le parc, l'**employée** déclare une panne, l'**agent** la répare, l'**admin** fait ce que l'agent ne peut pas faire, puis les coulisses.

**Préparation :** `start.bat` → docker ; préchauffage sur AST-008 ; AST-006 « Affecté » à Rania et pas « En maintenance » ; `AST-2026-100` n'existe pas. Deux fenêtres sur http://localhost:5173 : une **privée** pour `agent` puis `admin`, une **normale** pour `employe`.

| # | Onglet | Lien | Connexion |
|---|---|---|---|
| 1 | Application, fenêtre normale | http://localhost:5173 | `employe` / `employe` |
| 2 | Application, fenêtre privée | http://localhost:5173 | `agent` / `agent`, puis `admin` / `admin` |
| 3 | Swagger | http://localhost:8083/swagger-ui.html | — |
| 4 | Grafana | http://localhost:3001/d/assetpilot-overview | `admin` / `admin` |
| 5 | Jaeger | http://localhost:16686 | — |
| 6 | MailHog | http://localhost:8025 | — |
| 7 | GraphiQL | http://localhost:8087/graphiql | — |

### Partie 1 — L'agent IT gère le parc (fenêtre privée, `agent`)

1. **Connexion** — « Se connecter » → Keycloak → `agent` / `agent`.
   *À dire :* « La connexion est gérée par **Keycloak**, en **OpenID Connect**. Le **jeton JWT** contient le rôle IT_AGENT ; la **Gateway** le vérifie à chaque requête. »

    ![Connexion Keycloak](captures/02-keycloak-login.png)

2. **Tableau de bord** — compteurs, affectations en cours, dernières interventions.
   *À dire :* « Ces chiffres viennent de l'**Asset Service**, en **REST**, à travers la Gateway. »

    ![Tableau de bord](captures/03-front-tableau-de-bord.png)

3. **Équipements : recherche et filtres** — taper « Lenovo », filtrer par statut et par type.
   *À dire :* « `GET /equipments`, avec recherche, filtres et pagination. Le contrat est documenté en **OpenAPI** (Swagger). »

    ![Inventaire des équipements](captures/04-front-equipements.png)

4. **Créer un équipement** — **Créer** sans rien remplir (champs en rouge), puis `AST-2026-100`, `SN-2026-100`, « Écran Dell P2425 », Dell, date d'achat → **Créer**.
   *À dire :* « Un champ manquant donne un **400** au format **Problem Details**. La création répond **201 Created**. »

    ![Création d'un équipement](captures/05-front-creation-equipement.png)

5. **Fiche, onglet Détails : modifier** — changer le modèle → Enregistrer ; le champ **Version (ETag)** change.
   *À dire :* « Une modification envoie `If-Match`. Si la fiche a changé entre-temps : **412** et une fenêtre de conflit, au lieu d'écraser le travail d'un collègue. »

    ![Fiche de l'équipement et sa version (ETag)](captures/06-front-equipement-cree.png)

6. **Onglet Garantie, sur AST-006** — statut, couverture, date de fin → **Voir le contrat**.
   *À dire :* « L'Asset Service appelle le **Warranty Service** en **SOAP** : `CheckWarranty`, puis `GetWarrantyDetails`. Le contrat **XSD** a été écrit **avant le code**. »

    ![Garantie lue en SOAP](captures/07-front-garantie-soap.png)

7. **Page Garanties : renouveler** — la liste → **Renouveler** → nouveau contrat, dates → **Confirmer**.
   *À dire :* « La liste vient de `ListExpiringWarranties`, le renouvellement de `RenewWarranty`. Chaque matin à 8 h, une alerte part dans **RabbitMQ** 30 jours avant la fin. »

    ![Garanties qui expirent, bouton Renouveler](captures/08-front-garanties-expirantes.png)

8. **Employés** — **Nouvel employé** « Sami Ben Ali » → Créer ; ouvrir la fiche de **Rania Trabelsi** (AST-006, historique).
   *À dire :* « Une ressource REST de l'Asset Service, dans sa **propre base PostgreSQL**. »

    ![Liste des employés](../rapport/captures/11-front-employes.png)

9. **Affectations** — **Affecter** → « Ordinateur portable » → **Suggérer un équipement** → le premier, à Sami → **Affecter** ; puis **Restituer**.
   *À dire :* « La suggestion propose d'abord le plus ancien, pour la rotation. Règle métier : on n'affecte qu'un équipement disponible. »

    ![Nouvelle affectation avec suggestion](captures/16-front-nouvelle-affectation.png)

### Partie 2 — L'employée déclare une panne (fenêtre normale, `employe`)

10. **Connexion et portail** — en bas du menu « Rania Trabelsi · Employé » ; seulement **Mes équipements** et **Mes tickets**. Taper `/equipments` dans l'adresse → retour au portail.
    *À dire :* « Même connexion Keycloak, mais le jeton porte le rôle EMPLOYEE et son numéro d'employé. »

    ![Écran de connexion du front-end](captures/01-front-connexion.png)

11. **Mes équipements** — la carte de **AST-006** : nom, numéro de série, depuis quand.
    *À dire :* « `GET /me/equipments`, en **REST**. Le serveur prend l'employé dans le jeton, pas dans l'adresse. »

    ![Portail employé : mes équipements](captures/18-portail-mes-equipements.png)

12. **Préférences** — cloche → ⚙️ → garder **Dans l'application**, activer **Par email** → l'adresse de démonstration → Enregistrer.
    *À dire :* « Les préférences sont dans le **Notification Service**, en **gRPC** (`UpdatePreferences`). »
13. **Déclarer une panne** — AST-006 → « L'écran reste noir au démarrage » → valider ; l'application ouvre **Mes tickets**.
    *À dire :* « **Un clic, trois protocoles** : REST, puis **SOAP** pour la garantie, puis **gRPC** `CreateMaintenanceRequest` vers **Maintenance**, avec une deadline de 3 s. L'événement passe par l'**outbox**, puis **RabbitMQ** : Notification, Audit et Reporting le reçoivent. »

    ![Déclarer une panne](captures/09-front-declarer-panne.png)

14. **Mes tickets** — la demande « Ouverte », « Dès la planification ».
    *À dire :* « Ses demandes viennent du Maintenance Service, en **gRPC**. »

    ![Mes tickets](captures/19-portail-mes-tickets.png)

### Partie 3 — L'agent répare, Rania suit en direct

15. **La cloche (agent)** — « Nouvelle demande de maintenance », arrivée sans recharger → **Tout marquer comme lu**.
    *À dire :* « RabbitMQ a livré l'événement au **Notification Service**, qui le pousse en **streaming gRPC** (`StreamNotifications`) ; l'Asset Service le relaie en **SSE**. Tout marquer comme lu : `MarkAllAsRead`. »

    ![La cloche des notifications](captures/17-front-notifications.png)

16. **Planifier (agent)** — **Interventions** → la demande de Rania → **Planifier** (demain 09:00).
    *À dire :* « `ListMaintenanceRequests` et `ScheduleIntervention`, en **gRPC**. »

    ![Intervention planifiée](captures/11-front-intervention-planifiee.png)

17. **Rania est prévenue** — sa cloche affiche « Intervention planifiée » → cliquer (elle passe en « lue ») ; dans **Mes tickets**, **Ouvrir** apparaît.
    *À dire :* « La même notification part au service IT et à Rania, selon leurs préférences. Marquer comme lu : `MarkAsRead`. »

    ![Notification reçue en direct](../rapport/captures/rt-notifications.png)

18. **Suivi en direct** — Rania : **Ouvrir** et laisser la page. Agent : **Démarrer**. Chez Rania, « En cours » apparaît **sans recharger**.
    *À dire :* « `UpdateInterventionStatus`. La page de Rania écoute `TrackInterventionStatus`, un **streaming serveur gRPC** : une demande, plusieurs réponses, relayé en **SSE**, comme le suivi d'un colis. »

    ![Suivi en direct : « En cours »](captures/12-front-intervention-en-cours.png)

19. **Discussion** — agent : « Technicien en route » ; Rania répond « Merci, je suis au bureau jusqu'à 17 h ».
    *À dire :* « Les messages passent par l'Asset Service, puis par le Notification Service en **gRPC** (`SendMessage`, `ListMessages`), et arrivent en direct par le même flux SSE. »

    ![Discussion entre l'employée et le service IT](captures/14-front-messagerie.png)

20. **Terminer (agent)** — **Terminer** ; chez Rania : « Terminée », cloche « Intervention terminée », AST-006 n'est plus en maintenance.
    *À dire :* « Maintenance contrôle les transitions : terminer une intervention non démarrée donne un **409**. Rania a suivi sa panne sans téléphoner : c'était le problème de départ. »

    ![Intervention terminée](captures/13-front-intervention-terminee.png)

21. **Déconnexion (Rania)** — bouton en bas du menu → page de connexion.
22. **Hors service, puis suppression refusée (agent)** — AST-2026-100 → **Hors service**, **Remettre à disposition**, puis **Supprimer** → **403**.
    *À dire :* « La suppression est refusée par la **Gateway** au rôle IT_AGENT, pas seulement par l'écran. »

### Partie 4 — L'administrateur (fenêtre privée : se déconnecter, puis `admin`)

23. **Suppression autorisée** — AST-2026-100 → **Supprimer** → confirmer.
    *À dire :* « Seul l'ADMIN peut faire un `DELETE`. Un équipement avec un historique ne se supprime pas : on le met hors service. »
24. **Supervision** — lien **Supervision Grafana** en bas du menu.
    *À dire :* « **Prometheus** collecte les métriques, **Grafana** les affiche : services, trafic, erreurs, circuits, files RabbitMQ. »

    ![Supervision Grafana](captures/37-grafana-tableau.png)

### Partie 5 — Les coulisses

25. **MailHog** — « Nouvelle demande », « Intervention planifiée », « Intervention terminée » ; celui de Rania → **Release** → montrer le téléphone.
    *À dire :* « Les emails partent du Notification Service, quand un événement RabbitMQ arrive. »

    ![Email dans MailHog](captures/41-mailhog-email.png)

26. **Jaeger** — service `gateway` → la trace de la déclaration de panne.
    *À dire :* « Une requête suivie à travers Gateway, Asset, Warranty en SOAP, Maintenance en gRPC, puis les consommateurs RabbitMQ. »

    ![Trace Jaeger](captures/39-jaeger-trace.png)

27. **GraphiQL** — ▶ → les chiffres comptent la panne de Rania.
    *À dire :* « **Reporting** répond en **GraphQL** ; c'est du **CQRS**. Sa copie peut être reconstruite en relisant le journal de l'**Audit** par gRPC, chaîné par **SHA-256**. »

    ![Tableau de bord GraphQL dans GraphiQL](captures/32-graphiql-dashboard.png)

28. **Résilience** — `./scripts/demo-resilience.sh` et Grafana : Warranty `DOWN`, circuit rouge puis vert.
    *À dire :* « Timeout, retry, circuit breaker **Resilience4j**. La panne est quand même acceptée, avec une garantie « inconnue ». Si un service tombe, les autres continuent. »

    ![Circuit breaker pendant la panne du Warranty Service](../rapport/captures/tn-21-grafana-panne-circuit.png)

| Service | Protocole | Étapes |
|---|---|---|
| Keycloak + Gateway | OIDC, JWT | 1, 10, 21, 22, 23 |
| Asset | REST | 2 à 5, 8, 9, 11, 13, 22, 23 |
| Warranty | SOAP | 6, 7, 13 |
| Maintenance | gRPC, dont le streaming | 13, 14, 16, 18, 20 |
| Notification | gRPC, streaming, SSE | 12, 15, 17, 19, 25 |
| RabbitMQ + outbox | messagerie asynchrone | 13, 15, 25 |
| Reporting, Audit | GraphQL, CQRS, SHA-256 | 27 |
| Prometheus, Grafana, Jaeger | supervision | 24, 26, 28 |

## Version technique (15 min) — le fil rouge

Une PME tunisienne (siège aux Berges du Lac 2, agences à Sfax et Sousse) gère son parc informatique avec AssetPilot.
Pendant la démo, on vit **une seule histoire** :

> À l'agence de Sousse, le clavier du portable **AST-009** (Lenovo ThinkPad E14) ne répond plus après un café renversé. L'employé déclare la panne, le service IT planifie l'intervention, la suit en direct, discute avec l'employé et la clôture. Pendant ce temps, on fait tomber le serveur de garanties : l'application continue de fonctionner.

| Minute | Partie | Ce que le jury voit |
|---|---|---|
| 0:00 | Problème et architecture | Schéma, stack `healthy`, Grafana au vert |
| 2:00 | REST — Asset Service | Inventaire, création d'un équipement, Swagger, erreurs propres |
| 5:00 | SOAP — Warranty Service | Garantie dans l'appli, WSDL, `CheckWarranty`, SOAP Fault |
| 8:00 | gRPC, RabbitMQ, Audit, Reporting | La panne de AST-009 de bout en bout, suivi en direct, Jaeger, GraphiQL |
| 11:00 | Gateway, sécurité, résilience | 401/403, panne du Warranty Service, circuit breaker, 503 |
| 14:00 | Difficultés et conclusion | 3 difficultés, limites, pistes |

**Comptes** (mot de passe = prénom) : `mohamed.triki` / `mohamed` (ADMIN) pour toute la démo ; `demo` / `demo` (EMPLOYEE) pour la sécurité.
**Onglets ouverts dans l'ordre** : front-end, Swagger, WSDL, Grafana, Jaeger, MailHog, GraphiQL, terminal Git Bash (avec `source scripts/lib/auth.sh`).

**Seul aux commandes : trois réflexes**

- **Ne rien taper en direct** : toutes les commandes du scénario sont prêtes dans un fichier texte ouvert à côté du terminal ; on copie-colle.
- **Parler pendant que ça charge** : chaque partie a une phrase « À dire » qui couvre l'attente (déclaration de panne, script de résilience).
- **Agrandir** : zoom du navigateur à 125 %, police du terminal à 16 : le jury lit de loin.

## 0:00 — Problème et architecture (2 min)

**À l'écran**

1. Le schéma d'architecture (figure A du rapport).

    ![Schéma d'architecture](../architecture/architecture-simple.png)

2. Terminal : `docker compose ps` → tous les conteneurs `healthy`.
3. Grafana, tableau « AssetPilot » : tous les services `UP`, tous les circuits `CLOSED`.

    ![Grafana : services UP, circuits fermés](../rapport/captures/00-grafana-etat-nominal.png)

**À dire**

- « L'idée vient de mes stages, dans une société internationale répartie sur plusieurs sites. Le problème : on ne savait pas qui détient quel portable, les garanties expiraient sans prévenir, et une panne déclarée à Sfax se perdait entre deux appels. »
- « Six services métier, un par domaine, chacun avec **sa propre base** ; une Gateway comme point d'entrée unique ; Keycloak pour la connexion. »
- « Chaque protocole a une raison : **REST** pour le navigateur, **SOAP** pour le fournisseur de garanties, **gRPC** entre services internes, **RabbitMQ** pour ce qui ne doit pas bloquer l'utilisateur, **GraphQL** pour le tableau de bord. »

*Transition : « Commençons par le cœur du parc : l'inventaire. »*

## 2:00 — Asset Service, REST (3 min)

**À l'écran**

1. Front-end → **Équipements** : l'inventaire, la recherche (taper « Lenovo »), le filtre par statut.

    ![Inventaire](captures/04-front-equipements.png)

2. **Nouvel équipement** : étiquette `AST-2026-100`, numéro de série `SN-2026-100`, nom « Portable Dell Latitude 5550 », marque Dell → **Créer**.
    *Résultat : notification « Équipement créé », fiche « Disponible ».*

    ![Équipement créé](captures/06-front-equipement-cree.png)

3. Onglet **Swagger** (serveur « Via l'API Gateway ») : les ressources `equipments`, `employees`, `assignments`.

    ![Swagger via la Gateway](captures/31-swagger-openapi.png)

4. Terminal, erreurs au format **Problem Details** :

        curl -s localhost:8083/api/v1/equipments/99999                       # 404 « Équipement introuvable »
        curl -s -X POST localhost:8083/api/v1/equipments -H 'Content-Type: application/json' -d '{}'   # 400 + champs invalides

**À dire**

- « REST pour l'inventaire : ce sont des ressources CRUD consommées par le navigateur et bientôt par une application mobile. »
- « Le contrat est documenté en **OpenAPI** et testable depuis Swagger. »
- « Toutes les erreurs ont le même format, la RFC 7807, avec un message en français et un `traceId`. »
- (si le temps le permet) « Chaque fiche a une version en `ETag` : deux modifications simultanées ne s'écrasent pas, la seconde reçoit `412`. »

*Transition : « Chaque équipement a une garantie, gérée chez le fournisseur : c'est notre service SOAP. »*

## 5:00 — Warranty Service, SOAP (3 min)

**À l'écran**

1. Front-end → fiche de **AST-009** → onglet **Garantie** : statut `Active`, date d'expiration, fournisseur.
    *« Cet écran vient d'un appel SOAP `CheckWarranty` fait par l'Asset Service. »*

    ![Garantie lue en SOAP](../rapport/captures/r2-soap-garantie.png)

2. Menu **Garanties** : garanties expirées et bientôt expirées (`ListExpiringWarranties`), bouton **Renouveler**.

    ![Garanties qui expirent](captures/08-front-garanties-expirantes.png)

3. Onglet **WSDL** (`localhost:8083/ws/warranties.wsdl`) : le `portType` et ses opérations.
4. Terminal : `CheckWarranty` sur AST-001, puis **SOAP Fault** sur une garantie inexistante (commande du [guide](SOUTENANCE.md), en remplaçant l'étiquette par `AST-999`).

**À dire**

- « Le Warranty Service simule le système d'un **partenaire externe** : on lui impose un contrat strict. »
- « **Contract-first** : on a écrit le XSD avant le code ; le WSDL et les classes Java en sont générés. N'importe quel partenaire peut générer son client à partir du WSDL. »
- « Une erreur métier n'est pas un simple 500 : c'est un **SOAP Fault** typé, `WARRANTY_NOT_FOUND`, défini dans le contrat. »

*Transition : « Maintenant, l'histoire du jour : le clavier de AST-009 à Sousse ne répond plus. »*

## 8:00 — gRPC, RabbitMQ, Audit et Reporting (3 min)

C'est le cœur de la démo : **un clic traverse tous les protocoles**. Garder un rythme soutenu.

**À l'écran**

1. Fiche de **AST-009** → onglet **Maintenance** → **Déclarer une panne**.
    Description : « Le clavier ne répond plus après un café renversé (agence de Sousse). » ; activer **Planifier une intervention maintenant** ; date : demain 09:00 → **Déclarer la panne**.
    *Résultat : à gauche « Garantie vérifiée (SOAP) : Active », à droite « Maintenance (gRPC) : demande Ouverte, intervention Planifiée » ; l'équipement passe « En maintenance ».*

    ![Panne déclarée : garantie (SOAP) et maintenance (gRPC)](../rapport/captures/r3-grpc-panne.png)

2. Cliquer sur l'intervention : page **Suivi en temps réel**, statut `Planifiée`.

    ![Intervention planifiée](captures/11-front-intervention-planifiee.png)

3. Terminal : tenter de clôturer directement (copier l'identifiant depuis l'URL) :

        curl -s -X PATCH localhost:8083/api/v1/interventions/<id>/status -H 'Content-Type: application/json' -d '{"status":"COMPLETED"}'

    *Résultat : **409** « Transition interdite : SCHEDULED -> COMPLETED » (`FAILED_PRECONDITION` côté gRPC).*

4. Retour au front-end : **Démarrer** → la transition `Planifiée → En cours` apparaît **sans recharger la page**.

    ![Suivi en temps réel : Planifiée → En cours](captures/12-front-intervention-en-cours.png)

5. Discussion : écrire « Technicien sur place : remplacement du clavier en cours. » → **Envoyer**.

    ![Discussion](captures/14-front-messagerie.png)

6. **Terminer** → `Terminée`, plus aucune action possible.

    ![Intervention terminée](captures/13-front-intervention-terminee.png)

7. La cloche : « Nouvelle demande de maintenance », « Intervention planifiée », « Intervention terminée ». Onglet **MailHog** : les emails correspondants.

    ![Notifications](captures/17-front-notifications.png)

8. Onglet **Jaeger** : la trace de la déclaration (étape 1) → **7 services** : Gateway → Asset → Warranty (SOAP) → Maintenance (gRPC) → Notification, Audit, Reporting.

    ![Trace Jaeger de la déclaration](captures/39-jaeger-trace.png)

9. Onglet **GraphiQL** (requête déjà remplie) → ▶ : les chiffres du tableau de bord, mis à jour par la panne qu'on vient de déclarer.

    ![Chiffres du tableau de bord en GraphQL](captures/32-graphiql-dashboard.png)

**À dire**

- « gRPC entre services internes : contrat Protocol Buffers, binaire sur HTTP/2, une **deadline de 3 s** sur chaque appel. »
- « Le suivi en direct, c'est un **streaming serveur gRPC** (`TrackInterventionStatus`) que l'Asset Service relaie au navigateur en Server-Sent Events. »
- « La règle métier vit dans le Maintenance Service : il refuse la transition, et l'erreur gRPC devient un **409** propre. »
- « Les notifications, l'audit et le tableau de bord ne bloquent jamais la déclaration : ils reçoivent des **événements RabbitMQ**. »
- « L'audit garde chaque événement chaîné au précédent par un hash SHA-256 : une falsification se voit (**Event Sourcing**). Le tableau de bord GraphQL est un modèle de lecture reconstruit à partir de ces événements (**CQRS**). »

*Transition : « Tout a marché. Voyons ce qui se passe quand ça ne marche plus. »*

## 11:00 — Gateway, sécurité et résilience (3 min)

**À l'écran**

1. **Sécurité** (terminal) :

        command curl -s -o /dev/null -w '%{http_code}\n' localhost:8083/api/v1/equipments     # 401 : sans jeton

    Puis, dans une fenêtre de navigation privée, se connecter avec `demo` / `demo` : le menu se réduit au **portail employé** (Mes équipements, Mes tickets).

    ![Portail employé du compte demo](captures/18-portail-mes-equipements.png)

2. **Panne du serveur de garanties** :

        ./scripts/demo-resilience.sh

    Le script arrête `warranty-service`, déclare des pannes (toutes acceptées, garantie `UNKNOWN`), affiche le circuit `OPEN`, relance le service puis montre `HALF_OPEN` → `CLOSED`.
    **Pendant ce temps, montrer Grafana** : `warranty-service` passe `DOWN`, le circuit `warranty` passe au rouge puis revient au vert.

    ![Grafana : circuit warranty ouvert pendant la panne](../rapport/captures/tn-21-grafana-panne-circuit.png)

3. **Panne de l'Asset Service** :

        docker compose stop asset-service
        curl -s localhost:8083/api/v1/equipments          # 503 Problem Details, immédiat
        docker compose start asset-service

    ![Grafana : Asset Service DOWN](../rapport/captures/05-grafana-asset-down.png)

**À dire**

- « La Gateway est le **seul point d'entrée** : elle valide le jeton Keycloak, applique les rôles (`401` sans jeton, `403` si le rôle ne suffit pas) et coupe chaque route avec un circuit breaker. »
- « Quand le Warranty Service tombe, **timeout, retry puis circuit breaker** : après quelques échecs, le circuit s'ouvre et on ne l'appelle plus. Le **repli** accepte la panne avec une garantie `UNKNOWN` : l'agence n'est jamais bloquée. »
- « Quand c'est l'Asset Service qui tombe, la Gateway répond tout de suite un **503** clair, au lieu de laisser le navigateur attendre. »
- « Si le Notification Service tombait, les événements attendraient dans RabbitMQ : on l'a testé avec 20 pannes, aucune n'a été perdue (rapport, figure 5). »

*Transition : « Pour finir, ce que ce projet nous a appris. »*

## 14:00 — Difficultés, limites et conclusion (1 min)

Quatre phrases, sans transition :

- **La leçon** — « Notre plus grosse leçon : une panne en cascade. La Gateway coupait au bout d'1 s alors que le repli de l'Asset Service en prenait plusieurs : toute l'API tombait. Règle retenue : le délai de l'appelant doit dépasser le pire cas de l'appelé. »
- **La difficulté** — « Traduire les erreurs d'un protocole à l'autre : un SOAP Fault ou un statut gRPC doit devenir un code HTTP compréhensible. »
- **Les limites** — « Une seule instance par service et pas de Kubernetes ; le tout premier appel gRPC après le démarrage peut dépasser sa deadline. »
- **Les pistes** — « Kubernetes, des tests de contrat entre services, et une vraie application mobile sur l'API GraphQL. Merci, place à vos questions. »

## Si quelque chose casse

| Problème | Réaction (sans s'arrêter de parler) |
|---|---|
| `504` au premier appel | Normal à froid : relancer. D'où le préchauffage 30 minutes avant. |
| `401` dans le terminal | Le jeton a expiré (15 min) : `source scripts/lib/auth.sh` |
| Un service `unhealthy` | `docker compose restart <service>` et passer à la partie suivante |
| Le front-end ne répond plus | Montrer la même opération dans Swagger |
| Docker ou la machine sature | Ouvrir [CAPTURES.pdf](CAPTURES.pdf) : mêmes étapes, captures de la vraie stack |

**Avant de commencer** : AST-009 doit être « Affecté » (données propres : `docker compose down -v` puis `up -d`), le préchauffage doit avoir été fait sur **un autre** équipement (par exemple AST-008), et l'étiquette `AST-2026-100` ne doit pas déjà exister.

## Annexe — Parcours par rôle, avec un vrai email (10 min)

Le parcours d'une panne vu par les trois rôles : **l'employé déclare, l'agent IT répare, l'administrateur fait ce que l'agent n'a pas le droit de faire**. Un email de l'employé arrive en direct sur un vrai téléphone.

**Comptes** (mot de passe = identifiant) :

| Compte | Rôle | Ce qu'il montre |
|---|---|---|
| `employe` / `employe` | EMPLOYEE | Rania Trabelsi, employée n° 7, détentrice du laptop AST-006 |
| `agent` / `agent` | IT_AGENT | gère le parc, mais les suppressions sont refusées (403) |
| `admin` / `admin` | ADMIN | tout, y compris les suppressions |

**Préparation**

- Deux fenêtres sur http://localhost:5173 : une normale (`employe`) et une privée (`agent`, puis `admin`). Les mises à jour passent de l'une à l'autre sans recharger.
- Relais Gmail de MailHog configuré dans `.env` (`MAILHOG_RELAY_USER`, `MAILHOG_RELAY_PASSWORD`), avec `MAILHOG_RELAY_TO` = votre adresse personnelle, puis `docker compose up -d --force-recreate mailhog`.
- AST-006 ne doit pas être « En maintenance » ; l'équipement « Écran test démo » ne doit pas exister.

**Étape 0 — `employe` : activer l'email** (à refaire après chaque `docker compose down -v`)

Cloche → ⚙️ **Préférences de notification** → activer **Par email** → adresse : votre adresse personnelle → **Enregistrer**.

**Acte 1 — `employe` (Rania, comptable à Sfax)**

1. Le menu est réduit : pas de **Employés** ni **Affectations**, réservés au service IT.

    ![Menu réduit au portail employé](captures/18-portail-mes-equipements.png)

2. **Mes équipements** : le laptop **AST-006** (HP ProBook 450 G10).
3. **Déclarer une panne** sur AST-006 : « L'écran reste noir au démarrage » → valider.
    *Résultat : garantie vérifiée (SOAP), demande ouverte (gRPC), l'équipement passe « En maintenance ».*

    ![Déclarer une panne](captures/09-front-declarer-panne.png)

4. **Mes tickets** : la demande, « Ouverte ».

    ![Mes tickets](captures/19-portail-mes-tickets.png)

**Acte 2 — `agent` (service IT), fenêtre privée**

5. La cloche : « Nouvelle demande de maintenance ».

    ![La cloche du service IT](captures/17-front-notifications.png)

6. **Interventions** → la demande de Rania → **Planifier une intervention** (demain 09:00).

    ![Intervention planifiée](captures/11-front-intervention-planifiee.png)

7. **Démarrer**.

    ![Intervention en cours](captures/12-front-intervention-en-cours.png)

8. Discussion : « Technicien en route, remplacement de la nappe écran » → **Envoyer**.
    *Dans la fenêtre de Rania, statut et message apparaissent sans recharger.*

    ![Discussion](captures/14-front-messagerie.png)

9. **Terminer** : l'équipement redevient disponible.

    ![Intervention terminée](captures/13-front-intervention-terminee.png)

10. **Équipements** → **Nouvel équipement** « Écran test démo » → **Supprimer**.
    *Résultat : refusé (403). La Gateway l'interdit au rôle IT_AGENT, pas seulement l'interface.*

**Acte 3 — `admin` (même fenêtre privée, après déconnexion)**

11. « Écran test démo » → **Supprimer** → confirmer : la suppression passe.
12. **Tableau de bord** : les indicateurs du parc.

    ![Tableau de bord](captures/03-front-tableau-de-bord.png)

**Retour à `employe`, puis le vrai email**

13. **Mes tickets** : la demande est « Terminée », avec son historique et la discussion.
14. Onglet **MailHog** (http://localhost:8025) : les emails de l'IT (adressés à `service-it@assetpilot.local`) et ceux de Rania (adressés à votre adresse personnelle).

    ![Emails dans MailHog](captures/41-mailhog-email.png)

15. Ouvrir « Intervention terminée » de Rania → **Release** → serveur **gmail** → confirmer.
    *Résultat : l'email arrive sur le téléphone, à montrer au jury (penser au dossier « Courrier indésirable »).*

**Emails envoyés**

| Étape | Événement | Service IT | Rania (étape 0 faite) |
|---|---|---|---|
| 3 | Panne déclarée | « Nouvelle demande de maintenance » | « Demande de maintenance enregistrée » |
| 6 | Intervention planifiée | « Intervention planifiée » | « Intervention planifiée » |
| 7 | Intervention démarrée | — | « Intervention en cours » |
| 9 | Intervention terminée | « Intervention terminée » | « Intervention terminée » |
| 10–11 | Création, suppression | — | — |

**À dire** — « Chaque rôle ne voit que ce dont il a besoin, et la Gateway applique les mêmes règles que l'interface. Par défaut, seul le service IT reçoit des emails ; l'employé choisit lui-même son canal. MailHog garde tous les emails de la démo, et le bouton Release en renvoie un vers une vraie boîte. »
