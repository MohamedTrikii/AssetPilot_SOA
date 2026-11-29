# Sprint 2 — Feuilles de route individuelles

> **Bilan à jour de l'équipe :** [BILAN_EQUIPE.md](BILAN_EQUIPE.md) (tableau résumé) · [CONTRIBUTIONS.md](CONTRIBUTIONS.md) (ce que chacun a fait). Fichiers générés depuis le backlog.

**Période :** 23/11/2026 → 29/11/2026 · **Livrable : Suivi 2** (remise le 29/11) — SOAP Fault, gRPC, appels réels entre services.

Les 10 éléments du Sprint 2 sont terminés (voir [../sprints/S2.md](../sprints/S2.md)). Cette semaine sert donc à :

1. **réussir le Suivi 2** : chacun sait montrer et expliquer sa partie, et répondre sur les trois protocoles ;
2. **fusionner le travail en revue** (PR #10 `feature/resilience4j`, puis PR #11 `docs/backlog-repartition`) ;
3. **préparer le Sprint 3** en démarrant les tâches prioritaires.

## Principe de répartition des sprints suivants

**Les tâches sont réparties équitablement** entre les quatre membres, chacun dans son domaine.

> **Travail minimum du projet.** Cette répartition couvre l’essentiel exigé par l’énoncé. Les tâches d’innovation et de créativité s’ajoutent en plus : chaque innovation réalisée augmente la contribution du membre qui la prend.

| Sprint | Mohamed | Omar | Ibrahim | Yessine |
|---|---|---|---|---|
| **S3** (30/11 → 06/12) | — | US-024 Finaliser le routage, CORS et l'exposition de Swagger via la Gateway · US-026 Écrire au moins un test d'intégration par style de service · US-027 Fournir une collection Postman et des scripts curl / grpcurl · US-038 Tester les routes de la Gateway · US-047 Réponses d'erreur homogènes de la Gateway · US-048 Journaliser les requêtes traversant la Gateway | US-037 Regrouper les contrats dans docs/contracts · US-052 Enregistrer une garantie · US-053 Lister les garanties qui expirent bientôt · US-054 Valider et journaliser les messages SOAP | US-058 Compléter la documentation OpenAPI · US-059 Consulter l'historique des affectations · US-061 Tester la couche web de l'Asset Service |
| **S4** (07/12 → 13/12) | US-062 Supervision des services avec Prometheus et Grafana | US-044 Alléger les images Docker des services · US-046 Résilience au niveau de la Gateway · US-049 Durcir le docker-compose.yml | US-045 Script de démonstration de la panne du Warranty Service · US-050 Exécuter automatiquement la collection Postman · US-055 Enregistrer la garantie à la création d'un équipement | US-057 Gérer les modifications concurrentes |
| **S5** (14/12 → 30/12) | Innovation (au choix) | US-051 Tester le lancement sur une machine neuve et écrire le guide de dépannage | US-056 Schéma d'architecture final | US-063 Guide d'utilisation de l'API REST pour le front-end |

Tâches communes, chacun sur son service : US-025 Tests unitaires (S3), US-030 Configuration et Actuator (S4), US-033 README (S5). En équipe : US-034 Rapport et US-035 Démo (S5). US-060 se fait en binôme Ibrahim + Yessine (S4).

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
