# Sprint 2 — Mohamed Triki (chef de projet · Maintenance Service, gRPC)

**Période :** 23/11 → 29/11/2026 · **Suivi 2 :** 29/11

## 1. Suivi 2 : ce que tu présentes

| Point du Suivi 2 | À montrer | Éléments |
|---|---|---|
| gRPC unaire | `CreateMaintenanceRequest`, `ScheduleIntervention`, `UpdateInterventionStatus` avec `grpcurl` | US-013, US-014 ✅ |
| gRPC streaming | `TrackInterventionStatus` ouvert dans un terminal, changement de statut dans un autre → l'événement arrive en direct | US-015 ✅ |
| Statuts et deadlines | Transition interdite → `FAILED_PRECONDITION` ; identifiant inconnu → `NOT_FOUND` ; deadline de 3 s côté client | US-016 ✅ |
| Appel réel REST → gRPC | `POST /api/v1/equipments/3/maintenance-requests` → demande créée dans le Maintenance Service | US-021 ✅ |
| Résilience (en avance) | `docker compose stop warranty-service` → repli `UNKNOWN`, circuit `OPEN` dans `/actuator/circuitbreakers` | US-031 🟣 |

```bash
grpcurl -plaintext localhost:9090 list
grpcurl -plaintext -d '{"asset_id":"AST-001","description":"Test"}' \
  localhost:9090 assetpilot.maintenance.v1.MaintenanceService/CreateMaintenanceRequest
grpcurl -plaintext -d '{"intervention_id":"<id>"}' \
  localhost:9090 assetpilot.maintenance.v1.MaintenanceService/TrackInterventionStatus
```

**Questions à préparer :** pourquoi gRPC pour la maintenance (échange interne, performant, flux continu) ; différence entre unaire et server-streaming ; rôle du deadline ; règles d'évolution du `.proto` (numéros de champs, `reserved`, passage en v2) ; pourquoi la création n'est pas rejouée par le retry.

## 2. Cette semaine (rôle de chef de projet)

- [ ] Faire relire puis fusionner la PR #10 (`feature/resilience4j`) → US-031 Terminée
- [ ] Puis la PR #11 (`docs/backlog-repartition`), et lancer `node scripts/backlog/backlog.mjs sync`
- [ ] Clore US-003 (backlog et GitHub Projects) une fois la synchronisation faite
- [ ] Valider la démo de panne avec Docker démarré (README, section Résilience)
- [ ] Organiser la répétition commune du Suivi 2

## 3. Sprints suivants : les tâches les plus complexes et importantes

| Sprint | ID | Tâche | Pts | Complexité | Branche suggérée |
|---|---|---|---:|---|---|
| S3 | US-026 | Un test d'intégration par style de service (REST, SOAP, gRPC + Gateway) | 5 | ⭐⭐⭐ | `feature/integration-tests` |
| S3 | US-054 | Validation XSD et journalisation des messages SOAP (intercepteurs) | 3 | ⭐⭐ | `feature/soap-interceptors` |
| S3 | US-048 | Journaliser les requêtes traversant la Gateway | 2 | ⭐ | `feature/gateway-logging` |
| S3 | US-037 | Regrouper les contrats dans `docs/contracts` | 2 | ⭐ | `feature/contracts` |
| S3 | US-025 | Tests unitaires : partie Maintenance | — | ⭐ | `feature/unit-tests-maintenance` |
| S4 | US-044 | Images Docker plus légères (les 4 services) | 3 | ⭐⭐ | `feature/docker-images` |
| S4 | US-062 | Supervision avec Prometheus et Grafana | 7 | ⭐⭐⭐ | `feature/monitoring` |
| S4 | US-045 | Script de démo de la panne du Warranty Service | 1 | ⭐ | `feature/demo-resilience` |
| S4 | US-030 | Configuration et Actuator : partie Maintenance | — | ⭐ | — |
| S5 | US-033 / 034 / 035 | README, rapport et démo, en équipe | — | — | — |

US-054 et US-048 touchent le Warranty Service et la Gateway : préviens Ibrahim et Omar avant de commencer, et demande-leur de relire ces PR.

## 4. Innovation et créativité (en plus du minimum)

Les tâches ci-dessus sont ton **travail minimum**. Chaque innovation que tu réalises s’ajoute en plus à ta contribution : attribue-la-toi avant de commencer (`node scripts/backlog/backlog.mjs set <ID> --assignee <toi> --status in-progress`).

En S5, ton lot est léger : c'est le moment de prendre une tâche d'innovation (par exemple US-042 RabbitMQ).
