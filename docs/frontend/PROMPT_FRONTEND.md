# Prompt — Front-end AssetPilot (parties terminées)

> À coller tel quel dans un agent de code (Claude Code ou autre), lancé à la racine du dépôt `AssetPilot_SOA`.

---

## Rôle et objectif

Tu es développeur front-end senior. Construis le front-end web d'**AssetPilot**, une application de gestion de parc informatique bâtie en SOA : un Asset Service REST, un Warranty Service SOAP, un Maintenance Service gRPC et une API Gateway. Le front-end ne parle **qu'à la Gateway**, en REST/JSON : les appels SOAP et gRPC sont faits côté serveur par l'Asset Service.

Couvre uniquement les fonctionnalités **déjà livrées** côté back-end, décrites ci-dessous. N'invente aucun endpoint, aucun champ et aucune valeur d'énumération. Si un besoin n'est pas couvert par l'API, contourne-le côté client comme indiqué, ou signale-le dans le README du front. Ne modifie jamais le back-end.

## Contraintes techniques

Stack imposée (versions stables actuelles) :

| Besoin | Outil |
|---|---|
| Base | **Vite + React 19 + TypeScript** (`npm create vite@latest frontend -- --template react-ts`) |
| Appels API et cache | **TanStack Query v5**, avec un client `fetch` typé maison (pas d'axios) |
| Navigation | **React Router v7**, en mode bibliothèque (`createBrowserRouter`), pages en lazy loading |
| Formulaires | **React Hook Form + Zod** (`@hookform/resolvers`) |
| Interface | **MUI v7** (`@mui/material`, `@mui/icons-material`), tableaux avec **MUI X DataGrid** (version gratuite), dates avec les composants natifs `type="date"` / `type="datetime-local"`, notifications avec **notistack** |
| Tests | **Vitest + React Testing Library + MSW** |

- Dossier **`frontend/`** à la racine du dépôt, à créer sur une branche **`feature/frontend`** depuis `develop`. Gestionnaire de paquets : **npm**.
- Interface en **français**. Dates affichées en `fr-FR` (`Intl.DateTimeFormat`), sans bibliothèque de dates.
- URL de l'API dans `.env` / `.env.example` : `VITE_API_URL=http://localhost:8083/api/v1`, lue via `import.meta.env`. Le serveur de dev tourne sur le port **5173** (défaut de Vite), déjà autorisé par le CORS de la Gateway. Ne passe pas par un proxy Vite : appelle la Gateway directement, c'est son CORS qui est démontré.
- TypeScript `strict: true`, aucun `any`. Les types et les schémas Zod sont strictement alignés sur les DTO ci-dessous. Un schéma Zod par DTO de requête, et les types de requête sont déduits avec `z.infer`.
- **Pas de bibliothèque d'état global** (ni Redux ni Zustand) : l'état serveur passe par TanStack Query, l'état local par `useState`. Seul le suivi des interventions (voir plus bas) est persisté en `localStorage`.
- Thème MUI clair sobre (`createTheme`, un seul fichier). Les couleurs de statut sont définies **une seule fois** dans une table de correspondance, et réutilisées par un composant `<StatusBadge>` (un `Chip` MUI) partout.

## Priorité : la démo d'abord

Le front-end sert la démonstration du projet : il n'est pas noté pour lui-même. Livre dans cet ordre, et chaque étape doit être utilisable avant de passer à la suivante :

1. **Lot 1 — démo** : mise en page et navigation, liste et fiche équipement avec la garantie, déclaration de panne avec le ticket et le bandeau UNKNOWN, détail d'une intervention avec ses transitions et le suivi en direct par SSE, modification d'un équipement avec le dialogue de conflit 412, affectation et restitution.
2. **Lot 2 — complet** : CRUD complet des équipements et des employés, liste des affectations, liste des interventions suivies, tableau de bord.
3. **Lot 3 — finitions** : tests restants, Dockerfile optionnel.

## Lancer le back-end pour tester

```bash
docker compose up -d --build --wait      # à la racine du dépôt
```

- Gateway : http://localhost:8083
- Swagger UI : http://localhost:8083/swagger-ui.html
- Spécification de référence : `docs/openapi/openapi.yaml` (source de vérité en cas de doute)
- Grafana : http://localhost:3001
- Des données de démonstration sont chargées au démarrage (équipements, employés, garanties).

## Contrat de l'API (base `http://localhost:8083/api/v1`)

### Énumérations

| Énumération | Valeurs |
|---|---|
| `EquipmentType` | LAPTOP, DESKTOP, MONITOR, PRINTER, SERVER, PHONE, TABLET, NETWORK, OTHER |
| `EquipmentStatus` | AVAILABLE, ASSIGNED, IN_MAINTENANCE, RETIRED (seuls AVAILABLE et RETIRED sont modifiables à la main ; ASSIGNED et IN_MAINTENANCE sont posés par le serveur) |
| `AssignmentStatus` | ACTIVE, RETURNED |
| Garantie `status` | ACTIVE, EXPIRED, VOIDED, PENDING, NOT_FOUND, UNKNOWN |
| `coverageType` | STANDARD, PREMIUM, EXTENDED, PARTS_ONLY, LABOR_ONLY |
| Demande de maintenance `status` | UNSPECIFIED, OPEN, SCHEDULED, RESOLVED, CANCELLED |
| Intervention `status` | SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED |

### Équipements

| Méthode | Route | Corps / paramètres | Réponse |
|---|---|---|---|
| GET | `/equipments?status=&type=&q=&page=&size=&sort=` | filtres, recherche, tri et pagination optionnels | `EquipmentResponse[]` ; total dans `X-Total-Count` / `X-Total-Pages` |
| GET | `/equipments/{id}` | — | `EquipmentResponse` + en-tête **`ETag`** |
| POST | `/equipments` | `EquipmentRequest` | 201 + `Location` + `ETag` |
| PUT | `/equipments/{id}` | `EquipmentRequest` + en-tête **`If-Match` obligatoire** | 200 + nouvel `ETag` |
| DELETE | `/equipments/{id}` | en-tête **`If-Match` obligatoire** | 204 |

- `EquipmentRequest` : `assetTag`*, `name`*, `type`*, `serialNumber`*, `brand`, `model`, `purchaseDate` (`YYYY-MM-DD`), `status` (AVAILABLE ou RETIRED seulement).
- `EquipmentResponse` : `id`, `assetTag`, `name`, `type`, `brand`, `model`, `serialNumber`, `purchaseDate`, `status`.

**Verrouillage optimiste, à respecter impérativement :**
- Garde l'`ETag` reçu au GET de l'équipement (exemple `"equipment-42-v3"`, guillemets compris). Renvoie-le tel quel dans `If-Match` sur PUT et DELETE. Après un PUT réussi, remplace-le par le nouvel `ETag`.
- Lis l'en-tête avec `response.headers.get('ETag')` dans le client `fetch`. La Gateway l'expose au navigateur via CORS. La requête de détail renvoie `{ data, etag }`, et c'est cette paire qui est mise en cache par TanStack Query (clé `['equipment', id]`).
- La mutation de mise à jour envoie l'ETag du cache. En cas de succès, elle écrit la nouvelle paire `{ data, etag }` dans le cache (`setQueryData`) et invalide la liste `['equipments']`. Ne fais **pas** de retry automatique sur 412, 428 ou 409 (`retry: false` pour les mutations, et pas de retry sur les erreurs 4xx pour les requêtes).
- `428` : `If-Match` absent, c'est un bug du front.
- `400` : `If-Match` mal formé.
- `412` : quelqu'un a modifié l'équipement entre-temps. Affiche un dialogue « Cet équipement a été modifié par quelqu'un d'autre » avec deux choix : **Recharger** (relit l'équipement, son ETag, et réinitialise le formulaire) ou **Annuler**. N'écrase jamais silencieusement.
- Pour une liste, relis l'équipement par `GET /equipments/{id}` avant de le modifier ou de le supprimer : la liste ne fournit pas d'ETag.

### Employés

| Méthode | Route | Notes |
|---|---|---|
| GET / POST | `/employees` | `EmployeeRequest` : `firstName`*, `lastName`*, `email`* (unique), `department`, `jobTitle` |
| GET / PUT / DELETE | `/employees/{id}` | pas d'ETag ; une écriture concurrente répond `409 Conflit de concurrence` : propose de recharger |

`EmployeeResponse` : `id`, `firstName`, `lastName`, `email`, `department`, `jobTitle`.

### Affectations

| Méthode | Route | Notes |
|---|---|---|
| GET | `/assignments?employeeId=&equipmentId=&status=` | historique filtrable |
| POST | `/assignments` | `AssignmentRequest` : `equipmentId`*, `employeeId`*, `assignedAt` (date, défaut aujourd'hui), `notes` |
| PATCH | `/assignments/{id}/return` | `ReturnAssignmentRequest` : `returnedAt` (date), `notes` ; restitution |
| GET / DELETE | `/assignments/{id}` | supprimer une affectation **active** est refusé (409) : il faut d'abord la restituer |

`AssignmentResponse` : `id`, `equipmentId`, `assetTag`, `employeeId`, `employeeName`, `assignedAt`, `returnedAt`, `status`, `notes`.

Règles métier renvoyées en **409** (afficher le `detail` du serveur) :
- seul un équipement AVAILABLE peut être affecté ;
- une affectation déjà clôturée ne se restitue pas une seconde fois ;
- la date de retour ne peut pas précéder la date d'affectation ;
- un équipement ASSIGNED ou IN_MAINTENANCE ne peut pas changer de statut à la main ;
- un équipement en maintenance, ou qui a déjà eu une affectation (même restituée), ne peut pas être supprimé : propose plutôt de le mettre hors service (RETIRED) ;
- un employé qui a une affectation active ne peut pas être supprimé ;
- `assetTag`, `serialNumber` et `email` sont uniques.

### Garantie (SOAP côté serveur)

| Méthode | Route | Réponse |
|---|---|---|
| GET | `/equipments/{id}/warranty` | `WarrantyCoverage` : `assetTag`, `covered`, `status`, `expiryDate`, `coverageType`, `message`, `verified` |
| GET | `/equipments/{id}/warranty/details` | `WarrantyDetails` : `id`, `assetTag`, `contractNumber`, `provider`, `startDate`, `endDate`, `status`, `coverageType`, `slaLevel`, `terms`, `supportContact` |

- `status = NOT_FOUND` : l'équipement n'a pas de contrat. C'est un cas normal, à afficher comme une information.
- `status = UNKNOWN` avec `verified = false` : le Warranty Service est en panne et c'est la réponse de repli (Resilience4j). Affiche un bandeau orange « Garantie non vérifiable pour le moment ». Ce n'est pas une erreur bloquante.

### Maintenance (gRPC côté serveur)

| Méthode | Route | Corps | Réponse |
|---|---|---|---|
| POST | `/equipments/{id}/maintenance-requests` | `CreateMaintenanceRequest` : `description`*, `scheduledAt` (ISO date-time, optionnel : planifie l'intervention tout de suite) | `MaintenanceTicket` : `equipmentId`, `assetTag`, `warranty` (WarrantyCoverage), `maintenanceRequest`, `intervention` (null si pas planifiée) |
| POST | `/maintenance-requests/{requestId}/interventions` | `ScheduleInterventionRequest` : `scheduledAt`* | `InterventionInfo` |
| GET | `/interventions/{interventionId}` | — | `InterventionInfo` : `id`, `maintenanceRequestId`, `assetTag`, `scheduledAt`, `status` |
| PATCH | `/interventions/{interventionId}/status` | `{ "status": "IN_PROGRESS" \| "COMPLETED" \| "CANCELLED" }` | `InterventionInfo` |
| GET | `/interventions/{interventionId}/status-stream` | — | flux **SSE** (`text/event-stream`) |

- `MaintenanceRequestInfo` : `id`, `assetTag`, `description`, `createdAt`, `status`.
- Les identifiants de demande et d'intervention sont des **chaînes**.
- Transitions autorisées : SCHEDULED → IN_PROGRESS ou CANCELLED ; IN_PROGRESS → COMPLETED ou CANCELLED. Une transition interdite répond 409 (`remoteCode: FAILED_PRECONDITION`). N'affiche que les boutons des transitions valides.
- Déclarer une panne fait passer l'équipement à IN_MAINTENANCE.

**Limite de l'API à contourner :** aucune route ne liste les demandes de maintenance ni les interventions. Garde chaque `MaintenanceTicket` et chaque `InterventionInfo` reçus dans un service persisté en `localStorage`, avec leur équipement. Relis l'état à jour de chaque intervention par `GET /interventions/{id}` à l'ouverture de l'écran. Permets aussi de rechercher une intervention par son identifiant. Explique cette limite dans le README du front.

**Suivi en temps réel (SSE) :**

```
event: status
data: {"interventionId":"INT-010","previousStatus":"SCHEDULED","currentStatus":"IN_PROGRESS","changedAt":"2026-12-10T09:00:00Z"}

event: error
data: {"service":"Maintenance Service","code":"UNAVAILABLE","message":"Service indisponible"}
```

- Écris un hook `useInterventionStream(interventionId)` qui renvoie `{ events, state }`, où `state` vaut `'connecting' | 'open' | 'done' | 'error'`. Il ouvre un `EventSource` dans un `useEffect`, écoute les événements nommés `status` et `error` (`addEventListener`, pas `onmessage`), et le **ferme dans la fonction de nettoyage**. Le hook doit fonctionner sous `StrictMode`, qui monte deux fois les composants en développement : une seule connexion doit rester ouverte.
- À chaque événement `status`, mets aussi à jour le cache TanStack Query de l'intervention (`['intervention', id]`).
- Un événement nommé `error` (envoyé par le serveur) est différent de l'erreur réseau native de l'`EventSource`. Traite les deux, mais distingue-les dans l'interface.
- Le serveur ferme le flux quand l'intervention est COMPLETED ou CANCELLED, ou après un événement `error`. Dans ces cas, ne te reconnecte pas en boucle : ferme l'`EventSource` côté client.
- Affiche une frise chronologique des changements de statut qui se met à jour en direct.

### Format des erreurs (Problem Details, RFC 7807)

```json
{ "type": "about:blank", "title": "Précondition non satisfaite", "status": 412,
  "detail": "L'équipement a changé depuis sa dernière lecture",
  "instance": "/api/v1/equipments/1", "timestamp": "2026-11-25T13:27:22Z",
  "errors": { "assetTag": "ne doit pas être vide" },
  "service": "maintenance-service", "remoteCode": "FAILED_PRECONDITION" }
```

Seuls `title`, `status` et `detail` sont toujours présents. Le client `fetch` unique (`lib/api.ts`) transforme toute réponse non 2xx en une classe `ApiError` typée, qui porte le `ProblemDetail`. Un gestionnaire central, branché sur le `QueryCache` et le `MutationCache` de TanStack Query, s'en sert pour les notifications ; les formulaires gèrent eux-mêmes 400 et 412. Comportement attendu :
- **400** avec `errors` : reporter chaque message sur le champ du formulaire correspondant (`setError` de React Hook Form) ;
- **404** : « introuvable », avec retour à la liste ;
- **409** : afficher `detail` ;
- **412** : dialogue de rechargement (voir plus haut) ;
- **503** avec `remoteCode: CIRCUIT_OPEN` : « Service temporairement indisponible, réessayez dans quelques secondes ». Le circuit breaker se referme seul après environ 15 s ;
- **503 / 504** : indiquer le service en cause (`service`) ;
- **réseau / 0** : « Gateway injoignable ».

## Écrans à livrer

1. **Tableau de bord**
   - Cartes de comptage par statut d'équipement (calculées depuis `GET /equipments`).
   - Affectations actives.
   - Dernières interventions suivies.
   - Lien vers Grafana (http://localhost:3001).
2. **Équipements**
   - Liste : table triable, filtres `status` et `type` envoyés au serveur, recherche locale sur assetTag, nom et numéro de série, puce de statut colorée.
   - Formulaire de création et de modification avec validation alignée sur le serveur.
   - Suppression avec confirmation, en respectant `If-Match`.
3. **Fiche équipement**, organisée en onglets :
   - détails ;
   - garantie (couverture, plus détails du contrat au clic) ;
   - historique des affectations (`GET /assignments?equipmentId=`) ;
   - maintenance : bouton « Déclarer une panne », dialogue avec description et date planifiée optionnelle, affichage du ticket renvoyé avec la garantie vérifiée ou le bandeau de repli ;
   - actions : affecter, restituer, mettre hors service (RETIRED), remettre AVAILABLE.
4. **Employés** : liste, recherche, formulaire, fiche avec ses affectations actives et passées.
5. **Affectations** : liste filtrable (employé, équipement, statut). Création via un formulaire qui ne propose que les équipements AVAILABLE. Restitution par un dialogue (date et notes).
6. **Interventions** :
   - liste des interventions suivies (voir la limite ci-dessus) ;
   - détail avec boutons de transition valides et planification d'une intervention pour une demande sans intervention ;
   - **suivi en direct** par SSE avec la frise chronologique et un indicateur « connecté / terminé / erreur ».

## Qualité attendue

Architecture, organisée par fonctionnalité :

```
frontend/src/
  lib/            api.ts (client fetch + ApiError), queryClient.ts, format.ts (dates fr-FR)
  types/          DTO et énumérations de l'API
  components/     StatusBadge, ConfirmDialog, ConflictDialog (412), PageHeader, EmptyState
  features/
    equipments/   api.ts (requêtes + mutations), schemas.ts (Zod), pages/, components/
    employees/  assignments/  warranty/  maintenance/  dashboard/
  routes.tsx      routes avec lazy loading
```

- Chaque fonctionnalité expose ses hooks (`useEquipments`, `useUpdateEquipment`…) ; les composants n'appellent jamais `fetch` directement. La gestion de l'ETag est entièrement encapsulée dans `features/equipments/api.ts`.
- Clés de requête centralisées par fonctionnalité. Après chaque mutation, invalide **précisément** ce qui change. Par exemple, une affectation invalide la liste des affectations, l'équipement concerné et la liste des équipements, car son statut passe à ASSIGNED.
- États de chargement (squelettes), d'erreur et de liste vide sur chaque écran. Boutons désactivés pendant l'envoi (`isPending`) pour éviter les doubles soumissions.
- Accessibilité : libellés de formulaire, contraste, navigation au clavier (les composants MUI le gèrent si on les utilise correctement).
- ESLint (config Vite) + Prettier ; `npm run lint` sans erreur.
- Tests (Vitest + React Testing Library, API simulée par **MSW**), au minimum sur :
  - la mise à jour d'un équipement : l'ETag est bien envoyé dans `If-Match`, un 412 affiche le dialogue de conflit, puis « Recharger » relit l'équipement ;
  - le client `api.ts` : conversion en `ApiError`, report des `errors` d'un 400 sur les champs ;
  - le hook SSE : traitement des événements `status`, fermeture au démontage et à COMPLETED (EventSource simulé) ;
  - le bandeau de garantie UNKNOWN.
- `npm run build`, `npm run lint` et `npm test` doivent passer.
- `frontend/README.md` : installation, `npm run dev`, prérequis (back-end via Docker), variables `.env`, écrans livrés, limite de l'API sur les interventions.
- Optionnel : `frontend/Dockerfile` multi-stage (build Node puis Nginx, avec un repli SPA `try_files $uri /index.html`). Ajoute alors un service `frontend` dans `docker-compose.yml`, servi sur le port hôte **5173** pour rester dans les origines CORS autorisées. Ne le fais qu'après que le reste fonctionne.

## Démonstration à rendre possible (Suivi / soutenance)

1. Créer un équipement, l'affecter à un employé, le restituer.
2. Ouvrir le même équipement dans deux onglets, le modifier dans le premier, puis dans le second : le dialogue « modifié par quelqu'un d'autre » apparaît (412).
3. Déclarer une panne avec une date planifiée : le ticket affiche la garantie vérifiée par SOAP et l'intervention créée par gRPC.
4. Ouvrir le suivi en direct de l'intervention, puis la passer à IN_PROGRESS puis COMPLETED depuis un autre onglet : la frise se met à jour en temps réel.
5. Faire `docker compose stop warranty-service`, puis déclarer une panne : bandeau « Garantie non vérifiable » (UNKNOWN), la demande est quand même créée. Ensuite, la fiche garantie affiche le message « Service temporairement indisponible » (circuit ouvert).

## Livraison

- Commits petits et clairs au format `feat(frontend): …`, sans mention d'outil d'IA dans les messages.
- Avant de terminer : `npm run build`, `npm run lint`, `npm test`, puis vérification manuelle des 5 scénarios ci-dessus avec le back-end démarré.
- Termine par un résumé : écrans livrés, ce qui a été testé, et toute incohérence trouvée entre l'API réelle et ce prompt.
