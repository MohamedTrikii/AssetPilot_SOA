<style>h2{break-before:page} h2:first-of-type{break-before:auto} h3,h4{break-after:avoid} table{page-break-inside:avoid} pre{font-size:8.5pt;white-space:pre-wrap}</style>

# AssetPilot — Scénario de la démonstration

**Soutenance du 10/12/2026** · 15 minutes de démonstration · **un seul présentateur**, aux commandes du début à la fin · tout se passe sur la vraie stack Docker.
Préparation (la veille, 30 minutes avant) et questions types : [guide de soutenance](SOUTENANCE.md). Si la machine lâche : [CAPTURES.pdf](CAPTURES.pdf), dans le même ordre que ce scénario.

## Le fil rouge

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
2. Terminal : `docker compose ps` → tous les conteneurs `healthy`.
3. Grafana, tableau « AssetPilot » : tous les services `UP`, tous les circuits `CLOSED`.

**À dire**

- « Le suivi du parc se faisait dans des tableurs : on ne savait pas qui détient quel portable, les garanties expiraient sans prévenir, et une panne déclarée à Sfax se perdait entre deux appels. »
- « Six services métier, un par domaine, chacun avec **sa propre base** ; une Gateway comme point d'entrée unique ; Keycloak pour la connexion. »
- « Chaque protocole a une raison : **REST** pour le navigateur, **SOAP** pour le fournisseur de garanties, **gRPC** entre services internes, **RabbitMQ** pour ce qui ne doit pas bloquer l'utilisateur, **GraphQL** pour le tableau de bord. »

*Transition : « Commençons par le cœur du parc : l'inventaire. »*

## 2:00 — Asset Service, REST (3 min)

**À l'écran**

1. Front-end → **Équipements** : l'inventaire, la recherche (taper « Lenovo »), le filtre par statut.
2. **Nouvel équipement** : étiquette `AST-2026-100`, numéro de série `SN-2026-100`, nom « Portable Dell Latitude 5550 », marque Dell → **Créer**.
    *Résultat : notification « Équipement créé », fiche « Disponible ».*

3. Onglet **Swagger** (serveur « Via l'API Gateway ») : les ressources `equipments`, `employees`, `assignments`.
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

2. Menu **Garanties** : garanties expirées et bientôt expirées (`ListExpiringWarranties`), bouton **Renouveler**.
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

2. Cliquer sur l'intervention : page **Suivi en temps réel**, statut `Planifiée`.
3. Terminal : tenter de clôturer directement (copier l'identifiant depuis l'URL) :

        curl -s -X PATCH localhost:8083/api/v1/interventions/<id>/status -H 'Content-Type: application/json' -d '{"status":"COMPLETED"}'

    *Résultat : **409** « Transition interdite : SCHEDULED -> COMPLETED » (`FAILED_PRECONDITION` côté gRPC).*

4. Retour au front-end : **Démarrer** → la transition `Planifiée → En cours` apparaît **sans recharger la page**.
5. Discussion : écrire « Technicien sur place : remplacement du clavier en cours. » → **Envoyer**.
6. **Terminer** → `Terminée`, plus aucune action possible.
7. La cloche : « Nouvelle demande de maintenance », « Intervention planifiée », « Intervention terminée ». Onglet **MailHog** : les emails correspondants.
8. Onglet **Jaeger** : la trace de la déclaration (étape 1) → **7 services** : Gateway → Asset → Warranty (SOAP) → Maintenance (gRPC) → Notification, Audit, Reporting.
9. Onglet **GraphiQL** (requête déjà remplie) → ▶ : les chiffres du tableau de bord, mis à jour par la panne qu'on vient de déclarer.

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

2. **Panne du serveur de garanties** :

        ./scripts/demo-resilience.sh

    Le script arrête `warranty-service`, déclare des pannes (toutes acceptées, garantie `UNKNOWN`), affiche le circuit `OPEN`, relance le service puis montre `HALF_OPEN` → `CLOSED`.
    **Pendant ce temps, montrer Grafana** : `warranty-service` passe `DOWN`, le circuit `warranty` passe au rouge puis revient au vert.

3. **Panne de l'Asset Service** :

        docker compose stop asset-service
        curl -s localhost:8083/api/v1/equipments          # 503 Problem Details, immédiat
        docker compose start asset-service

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
