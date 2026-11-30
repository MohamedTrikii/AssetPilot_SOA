# Contribuer à AssetPilot — notre Scrum

Équipe de quatre : Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa.
Le backlog est versionné dans [docs/backlog/backlog.json](docs/backlog/backlog.json) et publié sur GitHub (Issues, milestones, labels).

## Artefacts

| Artefact | Où |
|---|---|
| Product Backlog | [docs/backlog/PRODUCT_BACKLOG.md](docs/backlog/PRODUCT_BACKLOG.md) et les Issues GitHub |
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

## Cycle d'une tâche

1. Prendre une Issue du sprint et se l'affecter ; passer le statut à `in-progress` :
   `node scripts/backlog/backlog.mjs set US-XXX --status in-progress --branch feature/xxx`
2. Créer la branche depuis `develop` : `feature/…`, `fix/…`, `docs/…` ou `test/…`.
3. Ouvrir une Pull Request **vers `develop`** avec `Closes #<numéro>` (modèle de PR) ; statut `in-review`.
4. La CI doit être verte et un autre membre relit la PR.
5. Après fusion : statut `done`, puis `render` et `sync` pour mettre à jour les fichiers et les Issues.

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
