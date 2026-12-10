# Bilan de l'équipe — AssetPilot

> Fichier **généré** depuis [../backlog.json](../backlog.json) par `node scripts/backlog/backlog.mjs render` — ne pas modifier à la main.
> Détail de chaque membre : [CONTRIBUTIONS.md](CONTRIBUTIONS.md).

## Avancement global

| Indicateur | Valeur |
|---|---:|
| Tâches terminées | 79 / 85 (93 %) |
| Points terminés | 315 / 350 (90 %) |
| 🔵 À faire | 6 |
| 🟢 Terminée | 79 |

## Ce que chacun a fait

| Membre | Rôle | Résumé (mots-clés) |
|---|---|---|
| **Mohamed Triki** | Maintenance Service (gRPC) | Maintenance gRPC (unaire, streaming, statuts, deadlines) · Resilience4j · PostgreSQL et Flyway · Prometheus et Grafana · RabbitMQ et Notification Service · Keycloak · front-end React · CI GitHub Actions · traçage Jaeger · outbox · messagerie |
| **Omar Ezzeddine** | API Gateway | API Gateway : routage, CORS, Swagger · circuit breaker et repli 503 · erreurs Problem Details · journal des requêtes |
| **Ibrahim Ben Abdallah** | Warranty Service (SOAP) | Warranty SOAP : XSD, WSDL, SOAP Fault · RegisterWarranty, ListExpiringWarranties · intercepteurs SOAP · garantie à la création · contrats regroupés (docs/contracts) · Newman · Testcontainers PostgreSQL · démo de panne |
| **Yessine Koubaa** | Asset Service (REST) | Asset REST : équipements, employés, affectations · OpenAPI · verrouillage optimiste et ETag · historique des affectations · tests WebMvc · guide API front-end · recommandations |

_Mots-clés : champ keywords de chaque membre dans backlog.json. Détail tâche par tâche : [CONTRIBUTIONS.md](CONTRIBUTIONS.md)._

## Travail minimum par membre

Le travail exigé par le sujet : son service, la Gateway, les tests, Docker, la documentation. Une tâche partagée est divisée entre ses membres.

| Membre | Rôle | Tâches terminées | Points faits | Points attribués | Avancement | Part de l'équipe | Reste à faire |
|---|---|---:|---:|---:|---:|---:|---|
| **Mohamed Triki** | Maintenance Service (gRPC) | 30 / 31 | 69,8 | 73,8 | 95 % | 33 % | US-081 |
| **Omar Ezzeddine** | API Gateway | 22 / 24 | 36,5 | 43,5 | 84 % | 17 % | US-081, US-082 |
| **Ibrahim Ben Abdallah** | Warranty Service (SOAP) | 28 / 29 | 52,3 | 57,3 | 91 % | 25 % | US-083 |
| **Yessine Koubaa** | Asset Service (REST) | 25 / 25 | 50,3 | 50,3 | 100 % | 24 % | — |
| **Équipe** | | 60 / 63 | 209 | 225 | 93 % | 100 % | |

## Innovation par membre (en plus du travail minimum)

Tâches libres de l'épic EP-11 : chacun choisit de les prendre, elles s'ajoutent à sa contribution sans entrer dans la comparaison ci-dessus.

| Membre | Tâches terminées | Points faits | Tâches |
|---|---:|---:|---|
| **Mohamed Triki** | 17 / 19 | 95,5 | US-039, US-040, US-042, US-043, US-064, US-065, US-066, US-067, US-068, US-069, US-070, US-071, US-072, US-073, US-075, US-076, US-077 |
| **Omar Ezzeddine** | 0 / 0 | 0 | — |
| **Ibrahim Ben Abdallah** | 2 / 2 | 7,5 | US-041, US-068 |
| **Yessine Koubaa** | 1 / 3 | 3 | US-074 |

_Les points sont l'estimation de l'effort de chaque tâche (backlog.json), pas un temps passé ni une note._

## Par sprint

| Sprint | Période | Tâches terminées | Points terminés |
|---|---|---:|---:|
| Sprint 0 – Préparation | 2026-10-27 → 2026-11-14 | 2 / 2 | 4 / 4 (100 %) |
| Sprint 1 – Architecture & REST | 2026-11-15 → 2026-11-22 | 10 / 10 | 33 / 33 (100 %) |
| Sprint 2 – SOAP, gRPC & appels | 2026-11-23 → 2026-11-29 | 10 / 10 | 40 / 40 (100 %) |
| Sprint 3 – Intégration & qualité | 2026-11-30 → 2026-12-06 | 15 / 15 | 48 / 48 (100 %) |
| Sprint 4 – Docker & résilience | 2026-12-07 → 2026-12-13 | 17 / 17 | 64 / 64 (100 %) |
| Sprint 5 – Finalisation | 2026-12-14 → 2026-12-30 | 25 / 25 | 126 / 126 (100 %) |
| Sprint 6 – Évolutions | 2026-12-31 → 2027-01-13 | 0 / 6 | 0 / 35 (0 %) |

## Obligatoire restant (Must have)

_Tout le travail obligatoire est terminé._
