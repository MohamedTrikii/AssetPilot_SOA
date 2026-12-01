# Bilan de l'équipe — AssetPilot

> Fichier **généré** depuis [../backlog.json](../backlog.json) par `node scripts/backlog/backlog.mjs render` — ne pas modifier à la main.
> Détail de chaque membre : [CONTRIBUTIONS.md](CONTRIBUTIONS.md).

## Avancement global

| Indicateur | Valeur |
|---|---:|
| Tâches terminées | 60 / 76 (79 %) |
| Points terminés | 242 / 296 (82 %) |
| ⚪ Backlog | 2 |
| 🔵 À faire | 10 |
| 🟡 En cours | 3 |
| 🟣 En revue | 1 |
| 🟢 Terminée | 60 |

## Ce que chacun a fait

| Membre | Rôle | Résumé (mots-clés) |
|---|---|---|
| **Mohamed Triki** | Maintenance Service (gRPC) | Maintenance gRPC (unaire, streaming, statuts, deadlines) · Resilience4j · PostgreSQL et Flyway · Prometheus et Grafana · RabbitMQ et Notification Service · Keycloak · front-end React · CI GitHub Actions · traçage Jaeger · outbox · messagerie |
| **Omar Ezzeddine** | API Gateway | API Gateway : routage, CORS, Swagger · circuit breaker et repli 503 · erreurs Problem Details · journal des requêtes |
| **Ibrahim Ben Abdallah** | Warranty Service (SOAP) | Warranty SOAP : XSD, WSDL, SOAP Fault · RegisterWarranty, ListExpiringWarranties · intercepteurs SOAP · garantie à la création · Newman · démo de panne |
| **Yessine Koubaa** | Asset Service (REST) | Asset REST : équipements, employés, affectations · OpenAPI · verrouillage optimiste et ETag · historique des affectations · tests WebMvc · guide API front-end · recommandations |

_Mots-clés : champ keywords de chaque membre dans backlog.json. Détail tâche par tâche : [CONTRIBUTIONS.md](CONTRIBUTIONS.md)._

## Travail minimum par membre

Le travail exigé par le sujet : son service, la Gateway, les tests, Docker, la documentation. Une tâche partagée est divisée entre ses membres.

| Membre | Rôle | Tâches terminées | Points faits | Points attribués | Avancement | Part de l'équipe | Reste à faire |
|---|---|---:|---:|---:|---:|---:|---|
| **Mohamed Triki** | Maintenance Service (gRPC) | 24 / 28 | 60,3 | 65,3 | 92 % | 35 % | US-033, US-034, US-035, US-038 |
| **Omar Ezzeddine** | API Gateway | 14 / 21 | 22 | 35 | 63 % | 13 % | US-033, US-034, US-035, US-038, US-044, US-049, US-051 |
| **Ibrahim Ben Abdallah** | Warranty Service (SOAP) | 22 / 28 | 43,3 | 52,3 | 83 % | 25 % | US-033, US-034, US-035, US-037, US-056, US-060 |
| **Yessine Koubaa** | Asset Service (REST) | 21 / 25 | 45,3 | 50,3 | 90 % | 27 % | US-033, US-034, US-035, US-060 |
| **Équipe** | | 48 / 59 | 171 | 206 | 83 % | 100 % | |

## Innovation par membre (en plus du travail minimum)

Tâches libres de l'épic EP-11 : chacun choisit de les prendre, elles s'ajoutent à sa contribution sans entrer dans la comparaison ci-dessus.

| Membre | Tâches terminées | Points faits | Tâches |
|---|---:|---:|---|
| **Mohamed Triki** | 11 / 15 | 65,5 | US-039, US-040, US-042, US-043, US-064, US-065, US-066, US-067, US-068, US-069, US-075 |
| **Omar Ezzeddine** | 0 / 0 | 0 | — |
| **Ibrahim Ben Abdallah** | 1 / 1 | 2,5 | US-068 |
| **Yessine Koubaa** | 1 / 1 | 3 | US-074 |

_Les points sont l'estimation de l'effort de chaque tâche (backlog.json), pas un temps passé ni une note._

## Par sprint

| Sprint | Période | Tâches terminées | Points terminés |
|---|---|---:|---:|
| Sprint 0 – Préparation | 2026-10-27 → 2026-11-14 | 2 / 2 | 4 / 4 (100 %) |
| Sprint 1 – Architecture & REST | 2026-11-15 → 2026-11-22 | 10 / 10 | 33 / 33 (100 %) |
| Sprint 2 – SOAP, gRPC & appels | 2026-11-23 → 2026-11-29 | 10 / 10 | 40 / 40 (100 %) |
| Sprint 3 – Intégration & qualité | 2026-11-30 → 2026-12-06 | 12 / 15 | 40 / 48 (83 %) |
| Sprint 4 – Docker & résilience | 2026-12-07 → 2026-12-13 | 14 / 17 | 55 / 64 (86 %) |
| Sprint 5 – Finalisation | 2026-12-14 → 2026-12-30 | 12 / 22 | 70 / 107 (65 %) |

## Obligatoire restant (Must have)

| ID | Tâche | Responsable(s) | Statut |
|---|---|---|---|
| US-033 | Compléter le README | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟡 En cours |
| US-034 | Rédiger le rapport final (8 à 12 pages) | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🔵 À faire |
| US-035 | Préparer la démonstration et la soutenance | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🔵 À faire |
| US-037 | Regrouper les contrats dans docs/contracts (OpenAPI, .proto, XSD, WSDL) | Ibrahim Ben Abdallah | 🔵 À faire |
| US-038 | Tester les routes de la Gateway | Omar Ezzeddine, Mohamed Triki | 🟡 En cours |
| US-051 | Tester le lancement sur une machine neuve et écrire le guide de dépannage | Omar Ezzeddine | 🔵 À faire |
| US-056 | Schéma d'architecture final | Ibrahim Ben Abdallah | 🟡 En cours |
