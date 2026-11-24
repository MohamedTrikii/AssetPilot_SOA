# Sprint 2 — Yessine Koubaa (Asset Service, REST)

**Période :** 23/11 → 29/11/2026 · **Suivi 2 :** 29/11

## 1. Suivi 2 : ce que tu présentes

| Point du Suivi 2 | À montrer | Éléments |
|---|---|---|
| Flux de bout en bout | `POST /api/v1/equipments/1/maintenance-requests` avec `scheduledAt` → vérification SOAP, puis demande et intervention gRPC, équipement `IN_MAINTENANCE` | US-022 ✅ |
| Appel REST → SOAP | `GET /api/v1/equipments/{id}/warranty` et `/warranty/details` | US-020 ✅ |
| Appel REST → gRPC | `PATCH /api/v1/interventions/{id}/status` → statut mis à jour, équipement libéré à `COMPLETED` | US-021 ✅ |
| Erreurs traduites | SOAP Fault `WARRANTY_NOT_FOUND` → `covered=false` ; gRPC `NOT_FOUND` → 404 ; `FAILED_PRECONDITION` → 409 ; Problem Details (RFC 7807) | US-011 ✅ |
| Suivi temps réel | `GET /api/v1/interventions/{id}/status-stream` (SSE alimenté par le streaming gRPC) | US-015 ✅ |

**Questions à préparer :** pourquoi REST pour les clients web et mobiles ; verbes et codes HTTP utilisés (201, 204, 400, 404, 409, 503) ; validation des entrées (`@Valid`) et `@RestControllerAdvice` ; versionnement `/api/v1` ; correspondance statuts gRPC → HTTP ; ce qui se passe si le Warranty Service est arrêté (repli `UNKNOWN`).

## 2. Cette semaine

- [ ] Relire la PR #10 (`feature/resilience4j`) : elle touche l'Asset Service
- [ ] Rejouer le dossier 5 de Postman de bout en bout et vérifier les réponses

## 3. Sprints suivants

| Sprint | ID | Tâche | Pts | Complexité | Branche suggérée |
|---|---|---|---:|---|---|
| S3 | US-025 | Tests unitaires : partie Asset | — | ⭐ | — |
| S3 | US-058 | Compléter la documentation OpenAPI | 3 | ⭐⭐ | `feature/openapi-docs` |
| S3 | US-059 | Consulter l'historique des affectations | 3 | ⭐⭐ | `feature/assignment-history` |
| S3 | US-061 | Tester la couche web de l'Asset Service (@WebMvcTest) | 3 | ⭐⭐ | `feature/web-tests` |
| S4 | US-030 | Configuration et Actuator : partie Asset | — | ⭐ | — |
| S4 | US-057 | Gérer les modifications concurrentes (verrouillage optimiste et ETag) | 5 | ⭐⭐⭐ | `feature/optimistic-locking` |
| S4 | US-060 | Exposer en REST les garanties qui expirent bientôt (avec Ibrahim : il fait l'appel SOAP, toi l'endpoint REST ; attend US-053) | part | ⭐⭐ | `feature/warranty-expiring` |
| S5 | US-063 | Guide d'utilisation de l'API REST pour le front-end | 2 | ⭐ | `docs/api-guide` |
| S5 | US-033 / 034 / 035 | README, rapport et démo, en équipe | — | — | — |

Ta charge totale sur le projet (travail fait + reste à faire) : **49,1 pts**.

## 4. Innovation et créativité (en plus du minimum)

Les tâches ci-dessus sont ton **travail minimum**. Chaque innovation que tu réalises s’ajoute en plus à ta contribution : attribue-la-toi avant de commencer (`node scripts/backlog/backlog.mjs set <ID> --assignee <toi> --status in-progress`).

À choisir dans le backlog quand l'essentiel avance bien (par exemple US-012 Pagination ou US-043 Traçage distribué).
