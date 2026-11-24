# Sprint 2 — Feuilles de route individuelles

**Période :** 23/11/2026 → 29/11/2026 · **Livrable : Suivi 2** (remise le 29/11) — SOAP Fault, gRPC, appels réels entre services.

Les 10 éléments du Sprint 2 sont terminés (voir [../sprints/S2.md](../sprints/S2.md)). Cette semaine sert donc à :

1. **réussir le Suivi 2** : chacun sait montrer et expliquer sa partie, et répondre sur les trois protocoles ;
2. **fusionner le travail en revue** (PR #10 `feature/resilience4j`, puis PR #11 `docs/backlog-repartition`) ;
3. **préparer le Sprint 3** en démarrant les tâches prioritaires.

## Principe de répartition des sprints suivants

Dans chaque sprint, les membres reçoivent des tâches de **même complexité et de même importance**. Les tâches les plus complexes ou les plus importantes vont à **Mohamed (chef de projet)**.

> **Travail minimum du projet.** Cette répartition couvre l’essentiel exigé par l’énoncé. Les tâches d’innovation et de créativité s’ajoutent en plus : chaque innovation réalisée augmente la contribution du membre qui la prend.

| Sprint | Mohamed (tâches lourdes) | Omar | Ibrahim | Yessine |
|---|---|---|---|---|
| **S3** (30/11 → 06/12) | US-026 Tests d'intégration par style · US-054 Intercepteurs SOAP · US-048 Logs Gateway · US-037 Contrats | US-024 Routage Gateway · US-038 Tests des routes · US-047 Erreurs Gateway | US-052 `RegisterWarranty` · US-053 `ListExpiringWarranties` · US-027 Postman / grpcurl | US-058 OpenAPI · US-059 Historique · US-061 `@WebMvcTest` |
| **S4** (07/12 → 13/12) | US-062 Prometheus + Grafana · US-044 Images légères · US-045 Script de panne | US-046 Résilience Gateway · US-049 Compose renforcé | US-055 Asset → `RegisterWarranty` · US-050 Newman | US-057 ETag / `@Version` · US-060 Garanties qui expirent |
| **S5** (14/12 → 30/12) | Innovation (au choix) | US-051 Machine neuve | US-056 Schéma d'architecture | US-063 Guide de l'API |

Tâches communes, chacun sur son service : US-025 Tests unitaires (S3), US-030 Configuration et Actuator (S4), US-033 README, US-034 Rapport et US-035 Démo (S5).

| Membre | Feuille de route |
|---|---|
| Mohamed Triki | [mohamed.md](mohamed.md) |
| Omar Ezzeddine | [omar.md](omar.md) |
| Ibrahim Ben Abdallah | [ibrahim.md](ibrahim.md) |
| Yessine Koubaa | [yessine.md](yessine.md) |

## Règles communes

- Une branche `feature/<sujet>` par tâche, partie de `develop` ; PR vers `develop` relue par un autre membre.
- **Commiter depuis son propre compte GitHub** : l'historique Git compte dans la note individuelle.
- Avant de commencer : `node scripts/backlog/backlog.mjs set <ID> --status in-progress --branch feature/<sujet>`
- Après le merge : `node scripts/backlog/backlog.mjs set <ID> --status done --commit <sha>`

## Répétition commune du Suivi 2

À faire ensemble avant le 29/11 :

```bash
docker compose up --build        # tout doit être UP en une commande
```

Puis dans Postman (collection [`postman/AssetPilot.postman_collection.json`](../../../postman/AssetPilot.postman_collection.json)) : dossiers **4** (Asset → Warranty SOAP), **5** (Asset → Warranty → Maintenance gRPC) et **6** (SOAP direct, dont le SOAP Fault), ainsi que les commandes `grpcurl` du README.
