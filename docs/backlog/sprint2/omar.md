# Sprint 2 — Omar Ezzeddine (API Gateway)

**Période :** 23/11 → 29/11/2026 · **Suivi 2 :** 29/11

## 1. Suivi 2 : ce que tu présentes

| Point du Suivi 2 | À montrer |
|---|---|
| Point d'entrée unique | Toutes les démos passent par la Gateway : `http://localhost:8083` |
| Routage REST | `GET /api/v1/equipments` via la Gateway → Asset Service |
| Routage SOAP | `POST /ws` (CheckWarranty) et `GET /ws/warranties.wsdl` via la Gateway → Warranty Service |
| Swagger via la Gateway | `http://localhost:8083/swagger-ui.html` (serveur « Via l'API Gateway ») |

**Questions à préparer :** rôle d'une API Gateway (point d'entrée unique, CORS, découplage du client) ; pourquoi le gRPC n'est pas routé par la Gateway (appel interne entre services) ; découverte des services par le DNS de Docker Compose (`http://asset-service:8081`) ; configuration par variables d'environnement (`ASSET_SERVICE_URL`, `CORS_ALLOWED_ORIGINS`).

## 2. Cette semaine

- [ ] Relire la PR #10 (`feature/resilience4j`)
- [ ] Vérifier que toutes les routes de la Gateway répondent avec `docker compose up --build`

## 3. Sprints suivants

| Sprint | ID | Tâche | Pts | Complexité | Branche suggérée |
|---|---|---|---:|---|---|
| S3 | US-024 | Finaliser le routage, CORS et l'exposition de Swagger via la Gateway | 3 | ⭐⭐ | `feature/gateway-routing` |
| S3 | US-025 | Tests unitaires : partie Gateway | — | ⭐ | — |
| S3 | US-026 | Écrire au moins un test d'intégration par style de service | 5 | ⭐⭐⭐ | `feature/integration-tests` |
| S3 | US-027 | Fournir une collection Postman et des scripts curl / grpcurl | 2 | ⭐ | `feature/postman` |
| S3 | US-038 | Tester les routes de la Gateway | 3 | ⭐⭐ | `feature/gateway-tests` |
| S3 | US-047 | Réponses d'erreur homogènes de la Gateway | 3 | ⭐⭐ | `feature/gateway-errors` |
| S3 | US-048 | Journaliser les requêtes traversant la Gateway | 2 | ⭐ | `feature/gateway-logging` |
| S4 | US-030 | Configuration et Actuator : partie Gateway | — | ⭐ | — |
| S4 | US-044 | Alléger les images Docker des services | 3 | ⭐⭐ | `feature/docker-images` |
| S4 | US-046 | Résilience au niveau de la Gateway (timeouts et circuit breaker avec repli) | 5 | ⭐⭐⭐ | `feature/gateway-resilience` |
| S4 | US-049 | Durcir le docker-compose.yml | 3 | ⭐⭐ | `feature/compose-hardening` |
| S5 | US-051 | Tester le lancement sur une machine neuve et écrire le guide de dépannage | 2 | ⭐ | `docs/troubleshooting` |
| S5 | US-033 / 034 / 035 | README, rapport et démo, en équipe | — | — | — |

Ta charge totale sur le projet (travail fait + reste à faire) : **42,8 pts**.

Pour US-046, appuie-toi sur US-031 (Resilience4j dans l'Asset Service).

## 4. Innovation et créativité (en plus du minimum)

Les tâches ci-dessus sont ton **travail minimum**. Chaque innovation que tu réalises s’ajoute en plus à ta contribution : attribue-la-toi avant de commencer (`node scripts/backlog/backlog.mjs set <ID> --assignee <toi> --status in-progress`).

À choisir dans le backlog quand l'essentiel avance bien (par exemple US-040 JWT sur la Gateway).
