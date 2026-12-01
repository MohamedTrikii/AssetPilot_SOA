# Contribuer à AssetPilot — notre Scrum

Équipe de quatre : Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa.
Le backlog est versionné dans [docs/backlog/backlog.json](docs/backlog/backlog.json) et publié sur GitHub (Issues, milestones, labels) et sur le tableau Kanban [AssetPilot SOA — Scrum](https://github.com/users/MohamedTrikii/projects/6).

## Artefacts

| Artefact | Où |
|---|---|
| Product Backlog | [docs/backlog/PRODUCT_BACKLOG.md](docs/backlog/PRODUCT_BACKLOG.md), les Issues GitHub et la vue *Product Backlog* du [tableau](https://github.com/users/MohamedTrikii/projects/6) |
| Tableau Kanban | [GitHub Projects n°6](https://github.com/users/MohamedTrikii/projects/6) : colonnes Backlog → Todo → In Progress → In Review → Done (+ Blocked) |
| Sprint Backlog | [docs/backlog/sprints/](docs/backlog/sprints/) et un milestone GitHub par sprint |
| Incrément | la branche `develop`, puis un commit « Sprint N » sur `main` à la fin de chaque sprint |
| Bilan de l'équipe | [docs/backlog/sprint2/BILAN_EQUIPE.md](docs/backlog/sprint2/BILAN_EQUIPE.md) et [CONTRIBUTIONS.md](docs/backlog/sprint2/CONTRIBUTIONS.md) |

## Cérémonies

| Cérémonie | Quand | Ce qu'on fait |
|---|---|---|
| Planification de sprint | début de sprint | choisir les éléments, les estimer (points), les affecter ; les reporter dans `backlog.json` |
| Daily | chaque jour, 10 minutes | hier, aujourd'hui, blocages ; compte rendu court dans les Discussions GitHub (catégorie Daily) |
| Revue de sprint | fin de sprint | démontrer l'incrément ; écrire la revue dans le champ `review` du sprint |
| Rétrospective | après la revue | ce qui a marché, ce qui est à améliorer, actions ; dans le même champ `review` |

## Tableau Kanban (GitHub Projects)

- **Une carte = une Issue.** Chaque user story ou tâche est une *sous-issue* de son épic : la barre de progression de l'épic se remplit toute seule.
- **Champs** : Status, Priority (MoSCoW), Story points, Sprint (itération), Item type, Component, Epic, Branch. Les dépendances sont des liens *Blocked by* entre Issues.
- **Vues** : Kanban (par statut), Sprint courant (par membre), Product Backlog (par priorité), Roadmap (par sprint), Épics, Mes tâches.
- **Limite de travail en cours (WIP)** : 2 cartes *In Progress* par personne au maximum.
- Les champs sont remplis par `node scripts/backlog/backlog.mjs sync --project 6` à partir de `backlog.json` : changer le statut dans le JSON plutôt que de déplacer la carte à la main (sinon le prochain `sync` la remettra à sa place).

## Cycle d'une tâche

1. Prendre une Issue du sprint et se l'affecter ; passer le statut à `in-progress` :
   `node scripts/backlog/backlog.mjs set US-XXX --status in-progress --branch feature/xxx`
2. Créer la branche depuis `develop` : `feature/…`, `fix/…`, `docs/…` ou `test/…`.
3. Ouvrir une Pull Request **vers `develop`** avec `Closes #<numéro>` (modèle de PR) ; statut `in-review`.
4. La CI doit être verte et un autre membre relit la PR.
5. Après fusion : statut `done` (et `--pr <numéro>` pour garder le lien), puis `render` et `sync --project 6` pour mettre à jour les fichiers, les Issues et le tableau.

## Définition de « terminé » (Definition of Done)

Une tâche est terminée quand :

- les critères d'acceptation de l'Issue sont remplis ;
- les tests unitaires ou d'intégration de la partie modifiée existent et passent ;
- la CI est verte (5 services, front-end, images Docker, backlog) ;
- les contrats (OpenAPI, `.proto`, XSD) et le README sont à jour si besoin ;
- la PR a été relue par un autre membre et fusionnée dans `develop` ;
- le statut est `done` dans le backlog.

## Branches et commits

- `main` : un commit par sprint (incrément livré) ; jamais de travail direct.
- `develop` : intégration continue, uniquement par Pull Request.
- Messages de commit : [Conventional Commits](https://www.conventionalcommits.org/) (`feat(asset): …`, `fix(gateway): …`, `docs(backlog): …`).
- Travail à deux : ajouter `Co-authored-by: Prénom Nom <email>` en fin de message de commit.
