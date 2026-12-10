# Soutenance AssetPilot — guide de l'équipe (US-035)

Soutenance le **10/12/2026** : 15 minutes de démonstration, puis questions individuelles sur papier.
La démonstration est faite par **une seule personne** ; le scénario pas à pas (clics, commandes, phrases clés, transitions) est dans [SCENARIO_DEMO.pdf](SCENARIO_DEMO.pdf). Le membre responsable de chaque partie (pour les questions individuelles) est dans l'[annexe B.3 du rapport](../rapport/ANNEXES.md#b3-parties-de-la-soutenance-et-responsables). Ce document donne les commandes, la liste de vérification, le plan B et les questions types.

---

## 1. La veille

- [ ] Sur le PC de démonstration, Docker Desktop à jour et un fichier `%UserProfile%\.wslconfig` :
  ```
  [wsl2]
  memory=6GB
  swap=8GB
  ```
  puis `wsl --shutdown` et redémarrer Docker Desktop.
- [ ] `git pull` sur `develop`, puis **construire les images à l'avance** (16 minutes sans cache, un service à la fois) :
  ```powershell
  foreach ($s in 'warranty-service','maintenance-service','notification-service','audit-service','reporting-service','asset-service','gateway') { docker compose build $s }
  ```
- [ ] `docker compose pull` (images PostgreSQL, RabbitMQ, Keycloak, Prometheus, Grafana, Jaeger, MailHog).
- [ ] Dans `frontend/` : `npm ci`.
- [ ] Une répétition complète, chronométrée (15 minutes), avec la panne simulée.

## 2. Trente minutes avant

1. Fermer les applications gourmandes (autres fenêtres VS Code, projets qui tournent, onglets inutiles). La stack utilise environ 3,5 Go.
   Aucun autre projet Docker ne doit tourner : `docker ps` ne doit lister que des conteneurs `assetpilot-*`. Un autre projet peut occuper un port d'AssetPilot (constaté : 8180, celui de Keycloak) et lui prendre la mémoire nécessaire.
2. Partir de données propres : `docker compose down -v`, puis `docker compose up -d`.
3. Attendre que tout soit `healthy` (2 à 3 minutes) : `docker compose ps`.
4. Front-end : `cd frontend; npm run dev`, puis se connecter sur http://localhost:5173 (compte d'un membre, rôle ADMIN).
5. **Préchauffer** les services : déclarer une panne une fois depuis le front-end. Le tout premier appel gRPC après le démarrage peut dépasser la deadline de 3 s (504) ; les suivants répondent en quelques millisecondes.
6. Ouvrir les onglets dans cet ordre :

   | Onglet | URL |
   |---|---|
   | Front-end | http://localhost:5173 |
   | Swagger (choisir « Via l'API Gateway ») | http://localhost:8083/swagger-ui.html |
   | WSDL | http://localhost:8083/ws/warranties.wsdl |
   | Grafana (tableau AssetPilot) | http://localhost:3001 |
   | Jaeger | http://localhost:16686 |
   | MailHog | http://localhost:8025 |
   | GraphiQL (tableau de bord, requête préremplie) | http://localhost:8087/graphiql?query=%7B%20dashboard%20%7B%20equipmentCount%20totalFailures%20%7D%20%7D |

7. Ouvrir un terminal **Git Bash** à la racine du projet et charger le jeton Keycloak : `source scripts/lib/auth.sh`. Ensuite, chaque `curl` vers la Gateway porte le jeton automatiquement. Sans cela, la Gateway répond `401`.

## 3. Déroulé et commandes

### 0:00 — Problème et architecture (2 min)

- Le schéma du README ([source](../architecture/architecture.mmd)) : 6 services métier + Gateway, une base par service, REST / SOAP / gRPC / RabbitMQ / GraphQL.
- `docker compose ps` : tout est `healthy` ; Grafana : tous les services `UP`.

### 2:00 — Asset Service, REST (3 min)

- Swagger via la Gateway ; inventaire du parc dans le front-end.
- Erreurs propres (Problem Details) :
  ```bash
  curl -s -o /dev/null -w '%{http_code}\n' localhost:8083/api/v1/equipments/99999          # 404
  curl -s -X POST localhost:8083/api/v1/equipments -H 'Content-Type: application/json' -d '{}'   # 400 + champs invalides
  ```
- ETag et verrouillage optimiste : une mise à jour avec un `If-Match` périmé est refusée (`412`), sans `If-Match` (`428`).

### 5:00 — Warranty Service, SOAP (3 min)

- WSDL via la Gateway ; XSD écrit avant le code (*contract-first*).
- `CheckWarranty` sur `AST-001`, puis SOAP Fault `WARRANTY_NOT_FOUND` sur `AST-005` :
  ```bash
  curl -s -X POST localhost:8083/ws -H 'Content-Type: text/xml' -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:v1="http://assetpilot.com/warranty/v1"><soapenv:Body><v1:CheckWarrantyRequest><v1:assetId>AST-005</v1:assetId></v1:CheckWarrantyRequest></soapenv:Body></soapenv:Envelope>'
  ```

### 8:00 — Maintenance gRPC, Audit et Reporting (3 min)

- Déclarer une panne dans le front-end : REST → SOAP (garantie) → gRPC (demande) → RabbitMQ (notification et email dans MailHog).
- Suivi en direct de l'intervention (streaming gRPC relayé en SSE) ; transition interdite → `409` (`FAILED_PRECONDITION` côté gRPC).
- Jaeger : la trace de la déclaration traverse Gateway, Asset, Warranty et Maintenance.
- GraphiQL : `{ dashboard { equipmentCount totalFailures } }` ; le journal d'audit est une chaîne SHA-256 vérifiable.

### 11:00 — Gateway et résilience (3 min)

```bash
./scripts/demo-resilience.sh
```
Le script arrête `warranty-service`, déclare des pannes (acceptées avec la garantie `UNKNOWN`, le repli), montre le circuit `OPEN` dans Actuator puis le relance (`HALF_OPEN` puis `CLOSED`). Pendant ce temps, Grafana montre `warranty-service` à `DOWN` puis le circuit en rouge.

À montrer aussi : `docker compose stop asset-service`, puis `GET /api/v1/equipments` via la Gateway → `503` Problem Details (repli de la Gateway) ; `docker compose start asset-service`.

### 14:00 — Difficultés, limites, pistes (1 min)

Voir la section 6 du rapport : premier appel « à froid », panne en cascade corrigée, dépendance absente seulement en production, BUG-001 ; une seule instance par service, pas de Kubernetes.

## 4. Plan B

| Problème pendant la démo | Réaction |
|---|---|
| Un service `unhealthy` | `docker compose restart <service>`, et continuer avec la partie suivante pendant qu'il redémarre |
| `504` au premier appel | Normal à froid : relancer l'appel |
| `401` dans le terminal | `source scripts/lib/auth.sh` n'a pas été chargé (ou jeton expiré après 15 min : le recharger) |
| Docker plante ou la machine sature | Basculer sur [CAPTURES.pdf](CAPTURES.pdf) ([source](CAPTURES.md)) : 30 captures de la vraie stack, une partie par service et par technologie, dans l'ordre de ce déroulé |
| Le front-end ne répond plus | Montrer la même chose avec Swagger ou `curl` |

## 5. Questions types (chacun doit savoir répondre à toutes)

**Protocoles**

- *Pourquoi REST pour l'Asset Service ?* Ressources CRUD exposées au front-end : HTTP, JSON, codes standard, cache et outillage (OpenAPI, Swagger).
- *Pourquoi SOAP pour le Warranty Service ?* Il simule un système partenaire : contrat strict (XSD → WSDL) écrit avant le code, validation du message, erreurs typées par SOAP Fault.
- *Pourquoi gRPC pour la Maintenance ?* Appels internes rapides et typés (Protocol Buffers, HTTP/2), **streaming** du statut d'une intervention, deadlines et codes de statut gRPC.
- *Unaire vs streaming ?* Unaire : une requête, une réponse (`CreateMaintenanceRequest`). Streaming serveur : une requête, un flux de réponses (`TrackInterventionStatus`).
- *Que se passe-t-il quand la deadline gRPC de 3 s est dépassée ?* L'appel échoue en `DEADLINE_EXCEEDED`, l'Asset Service le traduit en `504` propre, au lieu d'attendre indéfiniment.
- *Comment versionne-t-on les contrats ?* Package `v1` dans les `.proto` et namespace `.../warranty/v1` dans le XSD ; préfixe `/api/v1` en REST. Une rupture de contrat ferait une `v2` à côté.
- *SOAP Fault vs erreur HTTP ?* Le Fault est dans l'enveloppe SOAP, avec un code métier (`WARRANTY_NOT_FOUND`) défini dans le contrat ; le client le reçoit comme une exception typée.

**Résilience**

- *Timeout, retry, circuit breaker : à quoi sert chacun ?* Timeout : ne pas attendre un service lent (SOAP 2 s de connexion / 3 s de lecture, deadline gRPC 3 s). Retry : absorber une erreur passagère (3 tentatives, 300 ms puis backoff exponentiel). Circuit breaker : arrêter d'appeler un service en panne (ouvert à 50 % d'échecs sur 10 appels, 15 s avant `HALF_OPEN`).
- *Les trois états du circuit ?* `CLOSED` (appels normaux), `OPEN` (appels coupés, repli immédiat), `HALF_OPEN` (quelques appels d'essai ; succès → `CLOSED`, échec → `OPEN`).
- *Quel est le repli ?* Côté Asset : la déclaration est acceptée avec une garantie `UNKNOWN`. Côté Gateway : un `503` Problem Details qui nomme le service indisponible.
- *Pourquoi ne perd-on pas d'événement quand le Notification Service est arrêté ?* Outbox transactionnelle (l'événement est écrit dans la même transaction que la donnée, puis publié), files RabbitMQ durables, DLQ ; à son retour, le service consomme ce qui s'est accumulé. Chaque notification garde l'identifiant de l'événement, ce qui évite les doublons.

**Docker et cloud-native**

- *Pourquoi un Dockerfile multi-stage ?* Une étape Maven compile ; l'image finale ne contient que le JRE 17 Alpine et l'application : 21 % plus légère, sans outils de build.
- *Pourquoi un jar en couches ?* Dépendances, loader et code dans des couches Docker séparées : changer le code ne reconstruit que la dernière couche (environ 200 Ko).
- *Comment l'ordre de démarrage est-il garanti ?* Healthchecks (`/actuator/health`, `pg_isready`, RabbitMQ) et `depends_on: condition: service_healthy`.
- *Configuration externalisée, services sans état ?* URL, identifiants et options viennent de variables d'environnement (`.env`) ; aucun état en mémoire : tout est en base ou dans RabbitMQ, on peut recréer un conteneur sans rien perdre.
- *Pourquoi des limites CPU et mémoire ?* Un service qui fuit ne peut pas faire tomber les autres ; la JVM dimensionne son tas sur la limite (75 %).
- *Pourquoi une base par service ?* Autonomie : chaque service possède son schéma (Flyway) et peut évoluer ou tomber sans casser les autres ; les bases ne sont pas exposées hors de Docker.

**Architecture et innovations**

- *Rôle de la Gateway ?* Point d'entrée unique : routage, CORS, validation du jeton Keycloak, circuit breaker par route, erreurs homogènes.
- *Event Sourcing (Audit) ?* On stocke la suite des événements, jamais modifiée (table en ajout seul protégée par un trigger) ; chaque entrée contient le hash de la précédente (chaîne SHA-256), donc une falsification se voit (`VerifyChain`).
- *CQRS (Reporting) ?* Le modèle de lecture (tableau de bord GraphQL) est séparé des modèles d'écriture ; il est mis à jour par les événements et peut être reconstruit en rejouant le journal d'audit (`ReplayEvents`, streaming gRPC).
- *Comment suit-on une requête à travers les services ?* Un identifiant de trace propagé en HTTP, SOAP, gRPC et dans les messages RabbitMQ ; spans visibles dans Jaeger, identifiant de corrélation dans les logs.
- *Comment gère-t-on deux modifications simultanées ?* Verrouillage optimiste : chaque ressource a une version exposée en `ETag` ; une mise à jour avec un `If-Match` périmé est refusée en `412`.
