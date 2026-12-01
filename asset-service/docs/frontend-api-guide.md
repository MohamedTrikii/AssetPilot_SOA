# Guide d'utilisation de l'API REST Asset Service

Ce guide décrit le contrat exposé par le code actuel de l'Asset Service. Les exemples utilisent `fetch` dans un navigateur et supposent que les services sont démarrés.

## 1. Prérequis et adresses

L'interface web doit appeler de préférence la Gateway :

```js
const api = "http://localhost:8083/api/v1";
```

L'Asset Service peut aussi être appelé directement :

```js
const apiDirect = "http://localhost:8081/api/v1";
```

Documentation interactive et contrat OpenAPI :

| Accès | Gateway | Asset Service direct |
|---|---|---|
| Swagger UI | `http://localhost:8083/swagger-ui.html` | `http://localhost:8081/swagger-ui.html` |
| OpenAPI JSON | `http://localhost:8083/v3/api-docs` | `http://localhost:8081/v3/api-docs` |
| OpenAPI YAML | `http://localhost:8083/v3/api-docs.yaml` | `http://localhost:8081/v3/api-docs.yaml` |

Dans ces adresses, `localhost` désigne la machine où tourne le navigateur, pas nécessairement celle où tourne le serveur web du frontend. Pour une interface ouverte sur un autre ordinateur, remplacez `localhost` par le nom ou l'adresse réseau du serveur AssetPilot joignable depuis cet ordinateur.

## 2. Endpoints

Les chemins ci-dessous sont relatifs à `/api/v1`. Les exemples de réponse indiquent le type du corps, pas une réponse complète. Les erreurs sont détaillées dans la section [Gestion HTTP](#4-gestion-http).

### Équipements

| Méthode et chemin | Paramètres | Corps | Réponse |
|---|---|---|---|
| `GET /equipments` | Facultatifs : `status`, `type`, `q`, `page`, `size`, `sort` | Aucun | `200`, tableau d'équipements et en-têtes `X-Total-Count`, `X-Total-Pages` |
| `GET /equipments/recommendations` | `type` obligatoire ; `limit` facultatif (défaut 10, de 1 à 50) | Aucun | `200`, recommandations classées, éventuellement vides |
| `GET /equipments/{id}` | `id` dans le chemin | Aucun | `200`, équipement et en-tête `ETag` fort |
| `POST /equipments` | Aucun | `EquipmentRequest` | `201`, équipement, `Location` et `ETag` |
| `PUT /equipments/{id}` | `id`; en-tête `If-Match` obligatoire | `EquipmentRequest` | `200`, équipement et nouvel `ETag` |
| `DELETE /equipments/{id}` | `id`; en-tête `If-Match` obligatoire | Aucun | `204`, aucun corps |

`EquipmentRequest` : `assetTag`, `name`, `type`, `serialNumber` sont obligatoires. `brand`, `model`, `purchaseDate`, `status` sont facultatifs. La réponse contient ces champs ainsi que `id`.

**Recherche, tri et pagination de la liste.** `q` cherche sans tenir compte de la casse dans l'étiquette, le nom, le numéro de série, la marque et le modèle (100 caractères au plus ; `%` et `_` sont cherchés tels quels). `sort` vaut `champ,asc` ou `champ,desc`, avec `champ` parmi `id`, `assetTag`, `name`, `type`, `status`, `purchaseDate` (défaut `id,asc`). Sans `page` ni `size`, toute la liste est renvoyée, comme avant. Avec `page` (à partir de 0) et/ou `size` (1 à 100, défaut 20), seule la page demandée est renvoyée. Dans les deux cas, `X-Total-Count` donne le nombre d'équipements qui correspondent aux filtres et `X-Total-Pages` le nombre de pages ; la Gateway expose ces deux en-têtes au navigateur. Une valeur invalide renvoie `400` (Problem Details). Exemple : `GET /equipments?status=AVAILABLE&q=dell&page=0&size=25&sort=assetTag,asc`.

La recommandation ne renvoie que le type demandé au statut `AVAILABLE`. Elle classe les dates d'achat connues de la plus ancienne à la plus récente, puis les dates absentes, et départage les égalités par identifiant croissant. Ce choix favorise la rotation des équipements anciens ; il ne mesure ni qualité, ni état, ni usure. Chaque suggestion contient `rank`, les informations utiles de l'équipement et des motifs (`TYPE_MATCH`, `AVAILABLE`, `PURCHASE_DATE_KNOWN` ou `PURCHASE_DATE_UNKNOWN`). Une date absente est explicitement signalée. La consultation est en lecture seule : elle ne réserve rien, et le POST d'affectation revérifie la disponibilité.

### Employés

| Méthode et chemin | Paramètres | Corps | Réponse |
|---|---|---|---|
| `GET /employees` | Aucun | Aucun | `200`, tableau d'employés |
| `GET /employees/{id}` | `id` dans le chemin | Aucun | `200`, employé |
| `POST /employees` | Aucun | `EmployeeRequest` | `201`, employé et `Location` |
| `PUT /employees/{id}` | `id` dans le chemin | `EmployeeRequest` | `200`, employé |
| `DELETE /employees/{id}` | `id` dans le chemin | Aucun | `204`, aucun corps |

`EmployeeRequest` : `firstName`, `lastName`, `email` sont obligatoires ; `department` et `jobTitle` sont facultatifs. La réponse ajoute `id`.

### Affectations et historique

| Méthode et chemin | Paramètres | Corps | Réponse |
|---|---|---|---|
| `GET /assignments` | Facultatifs : `employeeId`, `equipmentId`, `status` | Aucun | `200`, tableau d'affectations |
| `GET /assignments/{id}` | `id` dans le chemin | Aucun | `200`, affectation |
| `POST /assignments` | Aucun | `AssignmentRequest` | `201`, affectation et `Location` |
| `PATCH /assignments/{id}/return` | `id` dans le chemin | `ReturnAssignmentRequest` facultatif | `200`, affectation clôturée |
| `DELETE /assignments/{id}` | `id` dans le chemin | Aucun | `204`, aucun corps |

`AssignmentRequest` requiert `equipmentId` et `employeeId`. `assignedAt` (date) et `notes` sont facultatifs. `ReturnAssignmentRequest` accepte `returnedAt` et `notes`, tous deux facultatifs ; le corps entier peut être omis. Les réponses d'affectation contiennent notamment `id`, `equipmentId`, `assetTag`, `employeeId`, `employeeName`, `assignedAt`, `returnedAt`, `status` et `notes`.

Sans filtre `status`, la liste inclut les affectations `ACTIVE` et `RETURNED`. Pour consulter l'historique d'un équipement, filtrez avec son `equipmentId`; les affectations supprimées n'y figurent plus. Les filtres présents se combinent avec AND. Un identifiant d'équipement inexistant utilisé comme filtre renvoie `200` et `[]`.

### Garantie (Warranty, relayée par SOAP)

| Méthode et chemin | Paramètres | Corps | Réponse |
|---|---|---|---|
| `GET /equipments/{id}/warranty` | `id` de l'équipement | Aucun | `200`, `WarrantyCoverage` |
| `GET /equipments/{id}/warranty/details` | `id` de l'équipement | Aucun | `200`, `WarrantyDetails` |

`WarrantyCoverage` indique notamment `assetTag`, `covered`, `status`, `expiryDate`, `coverageType`, `message` et `verified`. Une garantie absente est une réponse `200` avec `status: "NOT_FOUND"` ; ce n'est pas une erreur HTTP. `WarrantyDetails` décrit le contrat ; un contrat absent produit un `404`.

### Maintenance (demandes et interventions, relayées par gRPC)

| Méthode et chemin | Paramètres | Corps | Réponse |
|---|---|---|---|
| `POST /equipments/{id}/maintenance-requests` | `id` de l'équipement | `CreateMaintenanceRequest` | `201`, ticket (garantie, demande et intervention éventuellement planifiée) |
| `POST /maintenance-requests/{requestId}/interventions` | `requestId` dans le chemin | `{"scheduledAt":"..."}` | `201`, intervention |
| `GET /interventions/{interventionId}` | `interventionId` dans le chemin | Aucun | `200`, intervention |
| `PATCH /interventions/{interventionId}/status` | `interventionId` dans le chemin | `{"status":"..."}` | `200`, intervention mise à jour |
| `GET /interventions/{interventionId}/status-stream` | `interventionId` dans le chemin | Aucun | `200`, flux `text/event-stream` (SSE), pas du JSON classique |

`CreateMaintenanceRequest` requiert `description`; `scheduledAt` est facultatif. Pour planifier ensuite, `ScheduleInterventionRequest` exige `scheduledAt`. Le changement de statut exige un `status`.

Il n'existe pas d'endpoint REST pour lire directement une demande de maintenance : le ticket de création contient son identifiant, et l'endpoint de lecture porte sur une intervention.

## 3. Exemples JavaScript avec `fetch`

Ces exemples traitent les réponses JSON et `application/problem+json`. Le statut `204` est traité sans lire de JSON.

```js
async function readResponse(response) {
  if (response.status === 204) return null;

  const contentType = response.headers.get("content-type") ?? "";
  const body = contentType.includes("json")
    ? await response.json()
    : await response.text();

  if (!response.ok) {
    if (contentType.includes("application/problem+json") && body && typeof body === "object") {
      const fields = body.errors ? `; champs: ${JSON.stringify(body.errors)}` : "";
      throw new Error(`${body.status ?? response.status} ${body.title ?? response.statusText}: ${body.detail ?? ""}${fields}`);
    }
    throw new Error(`${response.status} ${response.statusText}: ${String(body)}`);
  }
  return body;
}
```

### Consulter et filtrer les équipements

Les filtres disponibles sont `status` et `type`. Construisez la query string avec `URLSearchParams` pour encoder correctement les valeurs.

```js
const api = "http://localhost:8083/api/v1";
const query = new URLSearchParams({ status: "AVAILABLE", type: "LAPTOP" });
const equipments = await readResponse(
  await fetch(`${api}/equipments?${query}`)
);
console.log(equipments); // tableau, éventuellement vide
```

### Recommander des équipements disponibles

`type` est obligatoire et doit être une valeur `EquipmentType`. `limit` est facultatif (10 par défaut, minimum 1, maximum 50). Une absence de candidat renvoie `200` avec `recommendations: []`. Les suggestions sont un instantané consultatif : un équipement peut être affecté entre la lecture et une action ultérieure.

```js
const recommendationQuery = new URLSearchParams({ type: "LAPTOP", limit: "5" });
const result = await readResponse(
  await fetch(`${api}/equipments/recommendations?${recommendationQuery}`)
);
console.log(result.recommendations);
```

Le classement donne priorité aux dates d'achat connues les plus anciennes ; les dates absentes viennent ensuite et les égalités sont départagées par l'identifiant. Cela favorise la rotation des équipements anciens, sans prétendre évaluer leur qualité ou leur usure. Une recommandation ne crée ni réservation ni affectation : l'endpoint de création d'affectation reste responsable du contrôle de disponibilité.

### Créer un équipement

```js
const equipmentInput = {
  assetTag: "AST-FE-101",
  name: "Ordinateur de démonstration",
  type: "LAPTOP",
  brand: "Dell",
  model: "Latitude",
  serialNumber: "SN-FE-101",
  purchaseDate: "2025-01-15",
  status: "AVAILABLE"
};

const createdEquipment = await readResponse(
  await fetch(`${api}/equipments`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(equipmentInput)
  })
);
// Le POST renvoie aussi un ETag dans la réponse HTTP.
```

### Modifier un équipement avec `ETag` et `If-Match`

Lisez d'abord la ressource individuelle, conservez exactement l'ETag reçu (guillemets compris), puis envoyez-le dans `If-Match`. Le corps du `PUT` est un `EquipmentRequest`, pas une réponse contenant `id`.

```js
const id = createdEquipment.id;
const currentResponse = await fetch(`${api}/equipments/${id}`);
const etag = currentResponse.headers.get("ETag");
const currentEquipment = await readResponse(currentResponse);
if (!etag) throw new Error("ETag absent : la mise à jour conditionnelle est impossible.");

const updatedEquipment = await readResponse(
  await fetch(`${api}/equipments/${id}`, {
    method: "PUT",
    headers: {
      "Content-Type": "application/json",
      "If-Match": etag
    },
    body: JSON.stringify({
      assetTag: currentEquipment.assetTag,
      name: "Ordinateur de démonstration mis à jour",
      type: currentEquipment.type,
      brand: currentEquipment.brand,
      model: currentEquipment.model,
      serialNumber: currentEquipment.serialNumber,
      purchaseDate: currentEquipment.purchaseDate,
      status: currentEquipment.status
    })
  })
);
// La réponse contient le nouvel ETag : utilisez-le pour une prochaine écriture.
```

Un `412` ne doit pas provoquer une réécriture automatique. Rechargez la ressource, comparez les données reçues avec les changements locaux, puis demandez une décision avant d'envoyer une nouvelle écriture avec le nouvel ETag.

### Créer un employé

```js
const employee = await readResponse(
  await fetch(`${api}/employees`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      firstName: "Sarra",
      lastName: "Ben Salah",
      email: "sarra.bensalah@example.test",
      department: "Finance",
      jobTitle: "Comptable"
    })
  })
);
```

### Affecter, restituer, puis consulter l'historique

Les identifiants sont ceux reçus dans les réponses. L'exemple utilise un équipement fraîchement créé et disponible ; il ne suppose pas qu'un équipement préexistant est libre.

```js
const assignment = await readResponse(
  await fetch(`${api}/assignments`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      equipmentId: createdEquipment.id,
      employeeId: employee.id,
      assignedAt: "2026-11-24",
      notes: "Démonstration frontend"
    })
  })
);

const returnedAssignment = await readResponse(
  await fetch(`${api}/assignments/${assignment.id}/return`, {
    method: "PATCH",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      returnedAt: "2026-11-25",
      notes: "Matériel restitué"
    })
  })
);

const historyQuery = new URLSearchParams({
  equipmentId: String(createdEquipment.id)
});
const history = await readResponse(
  await fetch(`${api}/assignments?${historyQuery}`)
);
console.log(returnedAssignment.status); // "RETURNED"
console.log(history); // inclut l'affectation clôturée
```

## 4. Gestion HTTP

Vérifiez `response.ok` après chaque `fetch` (ou utilisez un helper équivalent à `readResponse`). Les erreurs de l'Asset Service sont normalement renvoyées en `application/problem+json`, avec les champs Problem Details `type`, `title`, `status`, `detail`, `instance` et `timestamp`. Selon l'erreur, elles peuvent aussi contenir `errors` (validation), ou `service` et `remoteCode` (service distant). Certains champs peuvent être absents.

Ne faites pas `response.json()` après un `204 No Content` : cette réponse n'a pas de corps.

| HTTP | Signification dans l'API |
|---|---|
| `400 Bad Request` | JSON illisible, champ invalide, enum ou filtre inconnu, date invalide, type absent/invalide ou limite de recommandation invalide, ou `If-Match` mal formé. `errors` peut préciser les champs rejetés. |
| `404 Not Found` | Ressource demandée absente (par exemple équipement ou employé), intervention/demande distante absente, ou contrat absent pour `/warranty/details`. Une liste filtrée sans résultat reste `200 []`. |
| `409 Conflict` | Règle métier ou unicité violée (équipement non disponible, email/tag/numéro de série déjà utilisé, suppression interdite, restitution incohérente), ou conflit de verrouillage optimiste non conditionnel. |
| `412 Precondition Failed` | `If-Match` ne correspond plus à la version de l'équipement. Rechargez et comparez les données ; ne remplacez pas silencieusement les modifications d'un autre utilisateur et ne réessayez pas automatiquement. |
| `428 Precondition Required` | `If-Match` absent sur `PUT` ou `DELETE /equipments/{id}`. |

Les appels distants exposent également ces erreurs :

- **Maintenance Service (gRPC)** : `NOT_FOUND` → 404, `INVALID_ARGUMENT` → 400, `FAILED_PRECONDITION` ou `ALREADY_EXISTS` → 409, `UNAVAILABLE` → 503, `DEADLINE_EXCEEDED` → 504 ; les autres statuts gRPC sont traduits en 502. La réponse Problem Details fournit `service: "maintenance-service"` et le statut gRPC dans `remoteCode`.
- **Warranty Service (SOAP)** : faute `WARRANTY_NOT_FOUND` → 404 lorsqu'une ressource de contrat est attendue ; `INVALID_WARRANTY_REQUEST` → 400 ; service inaccessible → 503 (`UNAVAILABLE`), timeout → 504 (`TIMEOUT`), réponse/faute SOAP non reconnue → 502 (par exemple `SOAP_ERROR`). `service` vaut `"warranty-service"` ; `remoteCode` donne le code distant.
- **Circuit distant ouvert** : réponse immédiate 503 avec `remoteCode: "CIRCUIT_OPEN"`.
- Les erreurs inattendues de l'Asset Service peuvent produire `500`.

Particularité : l'absence de garantie lors de `GET /equipments/{id}/warranty` est un résultat normal `200` avec `status: "NOT_FOUND"`. Lors de la création d'une demande de maintenance, une vérification de garantie distante qui échoue après les tentatives peut être remplacée par une couverture `UNKNOWN` (`verified: false`) ; la demande peut tout de même être créée si le Maintenance Service répond.

## 5. Concurrence et ETag

- `GET /equipments/{id}` renvoie un ETag fort. `POST /equipments` en renvoie également un pour l'objet créé ; `PUT /equipments/{id}` renvoie le nouvel ETag.
- Seuls `PUT /equipments/{id}` et `DELETE /equipments/{id}` exigent actuellement `If-Match`. Un `GET` de liste ne fournit pas un ETag par élément. Les endpoints Employee, Assignment, Warranty et Maintenance n'utilisent pas ces préconditions HTTP.
- Gardez la valeur ETag exactement comme reçue, y compris les guillemets, et transmettez-la telle quelle dans `If-Match`. La Gateway expose l'en-tête `ETag` au navigateur.
- `If-Match: *` est accepté par l'API mais vérifie seulement que la ressource existe ; il ne protège pas contre l'écrasement d'une version ancienne. Préférez la valeur forte renvoyée par le serveur.
- `@Version` est le verrouillage optimiste interne à la persistance. Il existe sur les équipements, employés et affectations ; ce n'est pas à lui seul un en-tête HTTP. La précondition HTTP `If-Match` / `ETag` n'est proposée que pour les écritures d'équipement documentées ci-dessus. Une collision optimiste sans cette précondition est renvoyée en `409`.

## 6. Formats, règles et filtres

- **Dates calendrier** : `purchaseDate`, `assignedAt`, `returnedAt`, `expiryDate`, `startDate` et `endDate` utilisent `YYYY-MM-DD` sans heure ni fuseau. Les dates saisies (`purchaseDate`, `assignedAt`, `returnedAt`) ne peuvent pas être dans le futur ; `returnedAt` ne peut pas précéder `assignedAt`. Les exemples `2025-01-15`, `2026-11-24` et `2026-11-25` respectent ces règles au 25 novembre 2026.
- **Instants** : les champs d'horodatage (`scheduledAt`, `createdAt`, `changedAt`) sont des timestamps ISO 8601 avec fuseau, par exemple `2026-12-10T09:00:00Z`. `scheduledAt` doit être strictement dans le futur au moment de la requête ; utilisez `Z` ou un décalage explicite, pas une heure locale sans fuseau. La réponse est normalisée en instant.
- **Enums** : les valeurs sont sensibles à la casse. `EquipmentType` : `LAPTOP`, `DESKTOP`, `MONITOR`, `PRINTER`, `SERVER`, `PHONE`, `TABLET`, `NETWORK`, `OTHER`. `EquipmentStatus` : `AVAILABLE`, `ASSIGNED`, `IN_MAINTENANCE`, `RETIRED`. Statut d'affectation : `ACTIVE`, `RETURNED`. Statut d'intervention : `SCHEDULED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`.
- **Statut équipement** : une création sans `status` démarre en `AVAILABLE`. Seuls `AVAILABLE` et `RETIRED` sont positionnables manuellement ; `ASSIGNED` et `IN_MAINTENANCE` sont gérés par les flux d'affectation et de maintenance. Tenter de les positionner manuellement est une règle métier (`409`).
- **Champs obligatoires et limites principales** : `assetTag` (1–64 caractères, motif `^[A-Za-z0-9-_]+$` : lettres, chiffres, tiret et souligné), `name` (1–120), `type`, `serialNumber` (1–80) ; `firstName` et `lastName` (1–60), `email` valide (max. 120) ; `description` de panne (1–1000). Les notes d'affectation et les champs optionnels ont également des longueurs maximales : voir Swagger/OpenAPI. `assetTag`, numéro de série et email doivent être uniques.
- **Filtres** : équipements : `status`, `type` ; affectations : `employeeId`, `equipmentId`, `status`. Les filtres d'affectation se combinent. Les employés n'ont pas de filtre de liste.
- **Recommandations** : `GET /equipments/recommendations` requiert `type` et limite la réponse à 50 éléments au plus. Les équipements indisponibles sont exclus ; cette lecture ne réserve pas un équipement.
- **Pagination** : les endpoints de liste exposés ici renvoient des tableaux sans paramètres de pagination. La recommandation utilise une limite (`limit`) et non une pagination.

## 7. Streaming SSE

Le flux envoie des événements applicatifs `status` contenant `interventionId`, `previousStatus`, `currentStatus`, `changedAt`. En cas de panne gRPC après l'ouverture, le serveur envoie un événement applicatif `error` contenant `service`, `code` et `message`, puis ferme le flux.

L'événement applicatif nommé `error` est un `MessageEvent` avec des données. L'erreur réseau de l'API navigateur est un événement `error` natif, sans ces données ; par défaut `EventSource` peut tenter une reconnexion. Exemple fermant le flux à un statut terminal ou à toute erreur pour éviter une reconnexion automatique :

```js
const source = new EventSource(
  `${api}/interventions/${encodeURIComponent(interventionId)}/status-stream`
);

source.addEventListener("status", (event) => {
  const update = JSON.parse(event.data);
  renderStatus(update);
  if (update.currentStatus === "COMPLETED" || update.currentStatus === "CANCELLED") {
    source.close();
  }
});

source.addEventListener("error", (event) => {
  if (event instanceof MessageEvent && event.data) {
    const problem = JSON.parse(event.data); // erreur applicative transmise par le serveur
    showMaintenanceError(problem);
  } else {
    showConnectionError(); // erreur réseau/protocole du navigateur
  }
  source.close(); // désactive la reconnexion automatique ; une reprise peut être déclenchée par l'utilisateur
});

function disposeMaintenanceView() {
  source.close(); // appeler au démontage de l'interface
}
```

Avant l'ouverture du flux, l'endpoint peut encore répondre avec un statut HTTP Problem Details, notamment 404 ou une erreur distante 502/503/504. Après l'ouverture, les erreurs gRPC deviennent l'événement SSE `error` et non une nouvelle réponse HTTP.

## 8. CORS

La configuration actuelle de la Gateway autorise par défaut les origines suivantes :

- `http://localhost:3000`
- `http://localhost:4200`
- `http://localhost:5173`

La liste est surchargeable via `CORS_ALLOWED_ORIGINS`. Les méthodes autorisées incluent `GET`, `POST`, `PUT`, `PATCH`, `DELETE` et `OPTIONS`; les en-têtes de requête sont acceptés (`*`). `Location` et `ETag` sont exposés au JavaScript, notamment pour récupérer l'ETag et le renvoyer en `If-Match`. Les identifiants CORS sont activés.

Le CORS est configuré sur la Gateway, pas sur l'Asset Service direct. Un frontend navigateur doit donc normalement utiliser l'adresse Gateway. Le schéma, l'hôte et le port de l'origine doivent correspondre à la configuration : `127.0.0.1`, `localhost`, un autre port ou HTTPS constituent des origines distinctes. Vérifiez la configuration si le frontend utilise une autre origine. Un appel `curl` peut afficher une réponse serveur, mais ne valide pas l'application des restrictions CORS par un navigateur.

## 9. Scénario de démonstration complet

Le scénario crée son propre équipement et son propre employé, puis récupère leurs identifiants depuis les réponses. Il ne dépend donc pas de la disponibilité de l'équipement 1 (ni d'un équipement préexistant).

```js
const api = "http://localhost:8083/api/v1";
const suffix = Date.now();

const equipment = await readResponse(
  await fetch(`${api}/equipments`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      assetTag: `AST-FE-${suffix}`,
      name: "Matériel de démonstration frontend",
      type: "LAPTOP",
      brand: "Dell",
      model: "Latitude",
      serialNumber: `SN-FE-${suffix}`,
      purchaseDate: "2025-01-15",
      status: "AVAILABLE"
    })
  })
);

const employee = await readResponse(
  await fetch(`${api}/employees`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      firstName: "Frontend",
      lastName: "Demo",
      email: `frontend.${suffix}@example.test`,
      department: "IT",
      jobTitle: "Démonstration"
    })
  })
);

const assignment = await readResponse(
  await fetch(`${api}/assignments`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      equipmentId: equipment.id,
      employeeId: employee.id,
      assignedAt: "2026-11-24",
      notes: "Scénario de démonstration"
    })
  })
);

const returned = await readResponse(
  await fetch(`${api}/assignments/${assignment.id}/return`, {
    method: "PATCH",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      returnedAt: "2026-11-25",
      notes: "Restitution de démonstration"
    })
  })
);

const history = await readResponse(
  await fetch(`${api}/assignments?${new URLSearchParams({
    equipmentId: String(equipment.id)
  })}`)
);

console.log({ equipment, employee, assignment, returned, history });
```

Ce scénario suppose que les ressources de démonstration ne sont exécutées qu'une fois : les valeurs uniques évitent normalement les collisions lors d'exécutions répétées. Il dépend néanmoins de la disponibilité des services appelés par la Gateway.
