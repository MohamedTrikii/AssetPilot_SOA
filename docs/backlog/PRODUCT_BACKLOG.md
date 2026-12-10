# Product Backlog — AssetPilot

> Fichier **généré** depuis [backlog.json](backlog.json) par `node scripts/backlog/backlog.mjs render` — ne pas modifier à la main.
> Comment ajouter un élément ou un membre : [README.md](README.md).

## Vue d’ensemble

- **85** éléments, **350** points — **79** terminés (315 pts, 90 %)
- Statuts : ⚪ Backlog (0) · 🔵 À faire (6) · 🟡 En cours (0) · 🟣 En revue (0) · 🔴 Bloquée (0) · 🟢 Terminée (79)

## Équipe et charge

| Membre | GitHub | Rôle | Éléments | Points | Terminés | Fait (part) | Reste à faire (part) | Total (part) |
|---|---|---|---:|---:|---:|---:|---:|---:|
| Mohamed Triki | @MohamedTrikii | Maintenance Service (gRPC) | 50 | 237 | 47 | 165,3 | 16,0 | **181,3** |
| Omar Ezzeddine | @oyr1234 | API Gateway | 24 | 83 | 22 | 36,5 | 7,0 | **43,5** |
| Ibrahim Ben Abdallah | @Ibrahim5501 | Warranty Service (SOAP) | 31 | 107 | 30 | 59,8 | 5,0 | **64,8** |
| Yessine Koubaa | @yesinekoubaa | Asset Service (REST) | 28 | 106 | 26 | 53,3 | 7,0 | **60,3** |

_Un élément affecté à plusieurs membres est une tâche collective ; le premier nommé est le responsable principal._  
_Éléments et Points comptent chaque tâche partagée en entier. « Fait » et « Reste à faire » donnent la part réelle de chacun (tâche partagée divisée entre ses membres)._

> **Travail minimum du projet.** Les tâches de l’essentiel exigé par l’énoncé sont réparties équitablement entre les membres, chacun dans son domaine. Les tâches d’innovation et de créativité (épic EP-11) s’ajoutent en plus : chaque innovation réalisée augmente la contribution du membre qui la prend.

## Sprints

| Sprint | Période | Objectif | Éléments | Points |
|---|---|---|---:|---:|
| **Sprint 0 – Préparation** | 2026-10-27 → 2026-11-14 | Dépôt GitHub organisé, branches initialisées, backlog et répartition validés, structures de base des composants. | 2 | 4 |
| **Sprint 1 – Architecture & REST** | 2026-11-15 → 2026-11-22 | Architecture et configuration initiales ; Asset Service REST avec OpenAPI ; contrats XSD et .proto ; Gateway initialisée. | 10 | 33 |
| **Sprint 2 – SOAP, gRPC & appels** | 2026-11-23 → 2026-11-29 | Opérations SOAP et SOAP Fault ; RPC gRPC unaire et streaming ; appels interservices réels. | 10 | 40 |
| **Sprint 3 – Intégration & qualité** | 2026-11-30 → 2026-12-06 | Routes Gateway finalisées, intégration des composants, tests unitaires et d'intégration. | 15 | 48 |
| **Sprint 4 – Docker & résilience** | 2026-12-07 → 2026-12-13 | Dockerfiles multi-stage, Docker Compose, configuration externalisée, healthchecks, Actuator et résilience. | 17 | 64 |
| **Sprint 5 – Finalisation** | 2026-12-14 → 2026-12-30 | Tests finaux, documentation, rapport de 8 à 12 pages, collection de tests et démonstration. | 25 | 126 |
| **Sprint 6 – Évolutions** | 2026-12-31 → 2027-01-13 | Réaliser les perspectives du rapport final : QR code et application mobile, déploiement Kubernetes, alertes Prometheus, tests de contrat entre services, et le license-service reporté du Sprint 5. | 6 | 35 |

## Couverture de la grille d’évaluation

| Critère | Barème | Éléments | Terminés | Restants |
|---|---:|---|---:|---|
| C1 — Conception et découpage en services | 3 | US-004, US-020, US-021, US-022, US-023, US-024, US-037, US-055, US-056, US-077 | 10/10 | ✅ |
| C2 — Service(s) REST | 3 | US-007, US-008, US-009, US-010, US-011, US-012, US-047, US-057, US-058, US-059, US-060, US-063, US-077, US-078 | 13/14 | US-078 |
| C3 — Service gRPC | 2.5 | US-005, US-013, US-014, US-015, US-016, US-021, US-076, US-078 | 7/8 | US-078 |
| C4 — Service SOAP | 2.5 | US-006, US-017, US-018, US-019, US-020, US-052, US-053, US-054, US-076, US-078 | 9/10 | US-078 |
| C5 — Docker et orchestration | 3 | US-028, US-029, US-036, BUG-001, US-044, US-049, US-051 | 7/7 | ✅ |
| C6 — Cloud-native et résilience | 3 | US-030, US-031, US-032, US-036, US-043, US-045, US-046, US-048, US-055, US-062, US-075, BUG-002, US-076, US-077 | 14/14 | ✅ |
| C7 — Qualité du code et tests | 1.5 | US-001, US-002, US-003, US-025, US-026, US-038, US-039, US-041, US-050, US-061 | 10/10 | ✅ |
| C8 — Documentation et soutenance | 1.5 | US-027, US-033, US-034, US-035, US-037, US-050, US-051, US-056, US-063, US-064 | 10/10 | ✅ |
| BONUS — Bonus (jusqu’à +2, à démontrer) | 2 | US-039, US-040, US-041, US-042, US-043, US-065, US-066, US-067, US-068, US-069, US-070, US-071, US-072, US-073, US-075, US-076, US-077, US-078, US-079, US-080, US-081, US-082, US-083 | 17/23 | US-078, US-079, US-080, US-081, US-082, US-083 |

## Backlog complet par partie

_Chaque partie du projet (épic) avec ses tâches et leur(s) responsable(s)._

### EP-01 — Organisation du projet et dépôt GitHub

Dépôt structuré, stratégie de branches, backlog et suivi Agile sur GitHub Projects.  
Composant : Infra / Docker / CI · 3 éléments · 7 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-001 | Initialiser le dépôt GitHub | Tâche technique | Must have | 2 | S0 | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B01 |
| US-002 | Définir la stratégie de branches et les règles de Pull Request | Tâche technique | Must have | 2 | S0 | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B02 |
| US-003 | Mettre en place le Product Backlog et le tableau GitHub Projects | Tâche technique | Must have | 3 | S1 | Mohamed Triki | 🟢 Terminée | B01, B02 |

### EP-02 — Architecture et contrats interservices

Architecture microservices, contrats OpenAPI, .proto et XSD/WSDL versionnés.  
Composant : Documentation / Livrables · 5 éléments · 13 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-004 | Définir l'architecture et les flux interservices | Tâche technique | Must have | 3 | S1 | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B03 |
| US-005 | Définir le contrat .proto versionné du Maintenance Service | Tâche technique | Must have | 3 | S1 | Mohamed Triki | 🟢 Terminée | B06 |
| US-006 | Définir le contrat XSD contract-first du Warranty Service | Tâche technique | Must have | 3 | S1 | Ibrahim Ben Abdallah | 🟢 Terminée | B07 |
| US-007 | Exporter et versionner la spécification OpenAPI | Tâche technique | Must have | 2 | S1 | Yessine Koubaa, Mohamed Triki | 🟢 Terminée | B05 |
| US-037 | Regrouper les contrats dans docs/contracts (OpenAPI, .proto, XSD, WSDL) | Tâche technique | Must have | 2 | S3 | Ibrahim Ben Abdallah | 🟢 Terminée | B16 |

### EP-03 — Asset Service — API REST

Gestion des équipements, employés et affectations via une API REST /api/v1 documentée OpenAPI.  
Composant : Asset Service (REST) · 8 éléments · 30 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-008 | Gérer les équipements (CRUD Equipment) | User story | Must have | 5 | S1 | Yessine Koubaa | 🟢 Terminée | B04 |
| US-009 | Gérer les employés (CRUD Employee) | User story | Must have | 3 | S1 | Yessine Koubaa | 🟢 Terminée | B04 |
| US-010 | Affecter et restituer un équipement (Assignment) | User story | Must have | 5 | S1 | Yessine Koubaa | 🟢 Terminée | B04 |
| US-011 | Valider les entrées et centraliser la gestion des erreurs | User story | Must have | 3 | S1 | Yessine Koubaa | 🟢 Terminée | B05 |
| US-012 | Paginer et filtrer les listes d'équipements | User story | Could have | 3 | S3 | Mohamed Triki | 🟢 Terminée |  |
| US-057 | Gérer les modifications concurrentes (verrouillage optimiste et ETag) | User story | Should have | 5 | S4 | Yessine Koubaa | 🟢 Terminée |  |
| US-058 | Compléter la documentation OpenAPI | User story | Must have | 3 | S3 | Yessine Koubaa | 🟢 Terminée |  |
| US-059 | Consulter l'historique des affectations | User story | Should have | 3 | S3 | Yessine Koubaa | 🟢 Terminée |  |

### EP-04 — Maintenance Service — gRPC

Demandes de maintenance, planification des interventions et suivi des statuts en streaming.  
Composant : Maintenance Service (gRPC) · 4 éléments · 16 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-013 | Créer une demande de maintenance (RPC unaire) | User story | Must have | 3 | S2 | Mohamed Triki | 🟢 Terminée | B09 |
| US-014 | Planifier une intervention et gérer son cycle de vie | User story | Must have | 5 | S2 | Mohamed Triki | 🟢 Terminée | B09 |
| US-015 | Suivre les changements de statut en streaming | User story | Must have | 5 | S2 | Mohamed Triki | 🟢 Terminée | B09 |
| US-016 | Gérer les codes de statut gRPC et les deadlines | Tâche technique | Must have | 3 | S2 | Mohamed Triki | 🟢 Terminée | B09 |

### EP-05 — Warranty Service — SOAP

Vérification et consultation des garanties auprès d'un système partenaire simulé (contract-first).  
Composant : Warranty Service (SOAP) · 6 éléments · 20 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-017 | Vérifier la couverture d'une garantie (CheckWarranty) | User story | Must have | 3 | S2 | Ibrahim Ben Abdallah | 🟢 Terminée | B10 |
| US-018 | Consulter les détails d'une garantie (GetWarrantyDetails) | User story | Must have | 3 | S2 | Ibrahim Ben Abdallah | 🟢 Terminée | B10 |
| US-019 | Renvoyer des SOAP Faults métier | User story | Must have | 3 | S2 | Ibrahim Ben Abdallah | 🟢 Terminée | B10 |
| US-052 | Enregistrer une garantie (opération SOAP RegisterWarranty) | User story | Should have | 5 | S3 | Ibrahim Ben Abdallah | 🟢 Terminée |  |
| US-053 | Lister les garanties qui expirent bientôt (opération SOAP ListExpiringWarranties) | User story | Should have | 3 | S3 | Ibrahim Ben Abdallah | 🟢 Terminée |  |
| US-054 | Valider et journaliser les messages SOAP (intercepteurs) | User story | Should have | 3 | S3 | Ibrahim Ben Abdallah | 🟢 Terminée |  |

### EP-06 — Communications interservices

Appels réels Asset → Warranty (SOAP) et Asset → Maintenance (gRPC) avec gestion des erreurs.  
Composant : Asset Service (REST) · 5 éléments · 23 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-020 | Appeler le Warranty Service depuis le Asset Service (SOAP) | User story | Must have | 5 | S2 | Yessine Koubaa, Ibrahim Ben Abdallah, Mohamed Triki | 🟢 Terminée | B11 |
| US-021 | Appeler le Maintenance Service depuis le Asset Service (gRPC) | User story | Must have | 5 | S2 | Yessine Koubaa, Mohamed Triki | 🟢 Terminée | B11 |
| US-022 | Déclarer une panne de bout en bout | User story | Must have | 5 | S2 | Yessine Koubaa, Mohamed Triki, Ibrahim Ben Abdallah | 🟢 Terminée | B11 |
| US-055 | Enregistrer la garantie à la création d'un équipement (Asset → Warranty RegisterWarranty) | User story | Should have | 5 | S4 | Ibrahim Ben Abdallah | 🟢 Terminée |  |
| US-060 | Exposer en REST les garanties qui expirent bientôt | User story | Should have | 3 | S4 | Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée |  |

### EP-07 — API Gateway

Point d'entrée unique, routage vers les services, CORS.  
Composant : API Gateway · 6 éléments · 19 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-023 | Initialiser Spring Cloud Gateway et les premières routes | Tâche technique | Must have | 3 | S1 | Omar Ezzeddine | 🟢 Terminée | B08 |
| US-024 | Finaliser le routage, CORS et l'exposition de Swagger via la Gateway | Tâche technique | Must have | 3 | S3 | Omar Ezzeddine, Mohamed Triki | 🟢 Terminée | B12 |
| US-046 | Résilience au niveau de la Gateway (timeouts et circuit breaker avec repli) | User story | Must have | 5 | S4 | Omar Ezzeddine | 🟢 Terminée |  |
| US-047 | Réponses d'erreur homogènes de la Gateway | User story | Should have | 3 | S3 | Omar Ezzeddine | 🟢 Terminée |  |
| US-048 | Journaliser les requêtes traversant la Gateway | User story | Should have | 2 | S3 | Omar Ezzeddine | 🟢 Terminée |  |
| BUG-002 | La Gateway coupe à 1 s et masque les SOAP Faults (panne en cascade) | Anomalie | Must have | 3 | S5 | Mohamed Triki, Omar Ezzeddine | 🟢 Terminée |  |

### EP-08 — Qualité et tests

Tests unitaires, tests d'intégration par style de service, collection Postman / scripts.  
Composant : Infra / Docker / CI · 7 éléments · 26 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-025 | Écrire les tests unitaires de chaque service | Tâche technique | Must have | 5 | S3 | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B13 |
| US-026 | Écrire au moins un test d'intégration par style de service | Tâche technique | Must have | 5 | S3 | Omar Ezzeddine, Mohamed Triki, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B13 |
| US-027 | Fournir une collection Postman et des scripts curl / grpcurl | Tâche technique | Must have | 2 | S3 | Omar Ezzeddine, Ibrahim Ben Abdallah | 🟢 Terminée | B13, B16 |
| US-038 | Tester les routes de la Gateway | Tâche technique | Must have | 3 | S3 | Omar Ezzeddine, Mohamed Triki | 🟢 Terminée | B13 |
| US-050 | Exécuter automatiquement la collection Postman (Newman) | User story | Should have | 3 | S4 | Ibrahim Ben Abdallah | 🟢 Terminée |  |
| US-061 | Tester la couche web de l'Asset Service (@WebMvcTest) | User story | Should have | 3 | S3 | Yessine Koubaa | 🟢 Terminée |  |
| US-083 | Tests de contrat entre services (REST, SOAP, gRPC) | User story | Should have | 5 | S6 | Ibrahim Ben Abdallah | 🔵 À faire |  |

### EP-09 — Conteneurisation et résilience

Docker multi-stage, Compose, configuration externalisée, supervision et résilience.  
Composant : Infra / Docker / CI · 13 éléments · 51 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-028 | Créer un Dockerfile multi-stage par service | Tâche technique | Must have | 3 | S4 | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B14 |
| US-029 | Orchestrer les services avec Docker Compose | Tâche technique | Must have | 3 | S4 | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B14 |
| US-030 | Configuration externalisée, services sans état et Actuator | Tâche technique | Must have | 3 | S4 | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B15 |
| US-031 | Résilience avec Resilience4j (timeout, retry avec backoff, circuit breaker et repli) | User story | Must have | 8 | S4 | Mohamed Triki | 🟢 Terminée | B15 |
| US-032 | Ajouter un identifiant de corrélation dans les logs | Tâche technique | Could have | 3 | S4 | Mohamed Triki | 🟢 Terminée | B15 |
| US-036 | Migrer les bases H2 vers PostgreSQL (une base par service) | User story | Should have | 5 | S4 | Mohamed Triki | 🟢 Terminée | B14, B15 |
| BUG-001 | Les garanties du Warranty Service sont perdues à chaque redémarrage Docker | Anomalie | Must have | 1 | S4 | Mohamed Triki, Ibrahim Ben Abdallah | 🟢 Terminée |  |
| US-044 | Alléger les images Docker des services | User story | Should have | 3 | S4 | Omar Ezzeddine | 🟢 Terminée |  |
| US-045 | Script de démonstration de la panne du Warranty Service | User story | Must have | 1 | S4 | Ibrahim Ben Abdallah | 🟢 Terminée |  |
| US-049 | Durcir le docker-compose.yml | User story | Should have | 3 | S4 | Omar Ezzeddine | 🟢 Terminée |  |
| US-062 | Supervision des services avec Prometheus et Grafana | User story | Should have | 7 | S4 | Mohamed Triki | 🟢 Terminée |  |
| US-081 | Déploiement Kubernetes : plusieurs instances et sondes de santé | User story | Could have | 8 | S6 | Mohamed Triki, Omar Ezzeddine | 🔵 À faire |  |
| US-082 | Alertes Prometheus : prévenir l'équipe avant les utilisateurs | User story | Should have | 3 | S6 | Omar Ezzeddine | 🔵 À faire |  |

### EP-10 — Documentation et livraison

README, rapport, démonstration et soutenance.  
Composant : Documentation / Livrables · 6 éléments · 20 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-033 | Compléter le README | Tâche technique | Must have | 3 | S5 | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B16 |
| US-034 | Rédiger le rapport final (8 à 12 pages) | Tâche technique | Must have | 8 | S5 | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B16 |
| US-035 | Préparer la démonstration et la soutenance | Tâche technique | Must have | 3 | S5 | Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa | 🟢 Terminée | B16 |
| US-051 | Tester le lancement sur une machine neuve et écrire le guide de dépannage | User story | Must have | 2 | S5 | Omar Ezzeddine | 🟢 Terminée |  |
| US-056 | Schéma d'architecture final | User story | Must have | 2 | S5 | Ibrahim Ben Abdallah | 🟢 Terminée |  |
| US-063 | Guide d'utilisation de l'API REST pour le front-end | User story | Should have | 2 | S5 | Yessine Koubaa | 🟢 Terminée |  |

### EP-11 — Innovation et créativité (en plus du travail minimum)

Fonctionnalités bonus, au-delà du minimum exigé. Libres : chaque membre choisit ou propose une innovation, se l’attribue avant de commencer, et elle s’ajoute à sa contribution. Bonus valorisés jusqu’à +2 points, à condition d’être démontrés.  
Composant : Infra / Docker / CI · 22 éléments · 125 pts

| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |
|---|---|---|---|---:|---|---|---|---|
| US-039 | Pipeline CI GitHub Actions (build + tests Maven de chaque service) | Tâche technique | Could have | 3 | S4 | Mohamed Triki | 🟢 Terminée |  |
| US-040 | Sécuriser la Gateway avec JWT | User story | Could have | 5 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-041 | Tests d'intégration avec Testcontainers (PostgreSQL) | User story | Could have | 5 | S5 | Ibrahim Ben Abdallah | 🟢 Terminée |  |
| US-042 | Publier un événement « intervention terminée » via RabbitMQ | User story | Could have | 8 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-043 | Traçage distribué (Micrometer Tracing + OpenTelemetry) | User story | Could have | 5 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-064 | Front-end web React pour la démonstration | User story | Could have | 8 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-065 | Comptes employé et service IT : authentification Keycloak avec rôles | User story | Could have | 8 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-066 | Nouveau microservice notification-service (gRPC) | User story | Could have | 8 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-067 | Diffuser les événements métier via RabbitMQ (exchange assetpilot.events) | User story | Could have | 5 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-068 | Notifications en temps réel dans le frontend | User story | Could have | 5 | S5 | Mohamed Triki, Ibrahim Ben Abdallah | 🟢 Terminée |  |
| US-069 | Messagerie employé ↔ service IT attachée aux interventions | User story | Could have | 8 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-070 | Portail employé : mes équipements, déclarer une panne, mes tickets | User story | Could have | 5 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-071 | Escalade automatique des tickets non pris en charge | User story | Could have | 3 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-072 | Alerte d’expiration de garantie et notifications par email | User story | Could have | 3 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-073 | Supervision de RabbitMQ et démonstration de résilience des notifications | User story | Could have | 3 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-074 | Recommander des équipements disponibles lors d'une affectation | User story | Could have | 3 | S5 | Yessine Koubaa | 🟢 Terminée |  |
| US-075 | Outbox transactionnelle pour les événements RabbitMQ | User story | Could have | 5 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-076 | Nouveau microservice audit-service : journal d'audit infalsifiable (Event Sourcing) | User story | Could have | 8 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-077 | Nouveau microservice reporting-service : tableau de bord GraphQL alimenté par CQRS | User story | Could have | 8 | S5 | Mohamed Triki | 🟢 Terminée |  |
| US-078 | Nouveau microservice license-service : gestion des licences logicielles (REST HATEOAS, gRPC, SOAP) | User story | Could have | 8 | S6 | Mohamed Triki | 🔵 À faire |  |
| US-079 | Étiquette QR code pour chaque équipement | User story | Should have | 3 | S6 | Yessine Koubaa | 🔵 À faire |  |
| US-080 | Application mobile : scanner un équipement pour ouvrir sa fiche ou déclarer une panne | User story | Could have | 8 | S6 | Mohamed Triki, Yessine Koubaa | 🔵 À faire |  |

## Tâches de chaque membre

### Mohamed Triki — Maintenance Service (gRPC)

50 éléments (28 individuels, 22 partagés) · 237 pts · 47 terminés

| ID | Tâche | Partie | Sprint | Pts | Avec | Statut |
|---|---|---|---|---:|---|---|
| US-001 | Initialiser le dépôt GitHub | Organisation du projet et dépôt GitHub | S0 | 2 | toute l’équipe | 🟢 Terminée |
| US-002 | Définir la stratégie de branches et les règles de Pull Request | Organisation du projet et dépôt GitHub | S0 | 2 | toute l’équipe | 🟢 Terminée |
| US-003 | Mettre en place le Product Backlog et le tableau GitHub Projects | Organisation du projet et dépôt GitHub | S1 | 3 | — | 🟢 Terminée |
| US-005 | Définir le contrat .proto versionné du Maintenance Service | Architecture et contrats interservices | S1 | 3 | — | 🟢 Terminée |
| US-004 | Définir l'architecture et les flux interservices | Architecture et contrats interservices | S1 | 3 | toute l’équipe | 🟢 Terminée |
| US-007 | Exporter et versionner la spécification OpenAPI | Architecture et contrats interservices | S1 | 2 | Yessine Koubaa | 🟢 Terminée |
| US-013 | Créer une demande de maintenance (RPC unaire) | Maintenance Service — gRPC | S2 | 3 | — | 🟢 Terminée |
| US-014 | Planifier une intervention et gérer son cycle de vie | Maintenance Service — gRPC | S2 | 5 | — | 🟢 Terminée |
| US-015 | Suivre les changements de statut en streaming | Maintenance Service — gRPC | S2 | 5 | — | 🟢 Terminée |
| US-016 | Gérer les codes de statut gRPC et les deadlines | Maintenance Service — gRPC | S2 | 3 | — | 🟢 Terminée |
| US-020 | Appeler le Warranty Service depuis le Asset Service (SOAP) | Communications interservices | S2 | 5 | Yessine Koubaa, Ibrahim Ben Abdallah | 🟢 Terminée |
| US-021 | Appeler le Maintenance Service depuis le Asset Service (gRPC) | Communications interservices | S2 | 5 | Yessine Koubaa | 🟢 Terminée |
| US-022 | Déclarer une panne de bout en bout | Communications interservices | S2 | 5 | Yessine Koubaa, Ibrahim Ben Abdallah | 🟢 Terminée |
| US-012 | Paginer et filtrer les listes d'équipements | Asset Service — API REST | S3 | 3 | — | 🟢 Terminée |
| US-024 | Finaliser le routage, CORS et l'exposition de Swagger via la Gateway | API Gateway | S3 | 3 | Omar Ezzeddine | 🟢 Terminée |
| US-025 | Écrire les tests unitaires de chaque service | Qualité et tests | S3 | 5 | toute l’équipe | 🟢 Terminée |
| US-026 | Écrire au moins un test d'intégration par style de service | Qualité et tests | S3 | 5 | toute l’équipe | 🟢 Terminée |
| US-038 | Tester les routes de la Gateway | Qualité et tests | S3 | 3 | Omar Ezzeddine | 🟢 Terminée |
| US-031 | Résilience avec Resilience4j (timeout, retry avec backoff, circuit breaker et repli) | Conteneurisation et résilience | S4 | 8 | — | 🟢 Terminée |
| US-032 | Ajouter un identifiant de corrélation dans les logs | Conteneurisation et résilience | S4 | 3 | — | 🟢 Terminée |
| US-036 | Migrer les bases H2 vers PostgreSQL (une base par service) | Conteneurisation et résilience | S4 | 5 | — | 🟢 Terminée |
| US-039 | Pipeline CI GitHub Actions (build + tests Maven de chaque service) | Innovation et créativité (en plus du travail minimum) | S4 | 3 | — | 🟢 Terminée |
| US-062 | Supervision des services avec Prometheus et Grafana | Conteneurisation et résilience | S4 | 7 | — | 🟢 Terminée |
| BUG-001 | Les garanties du Warranty Service sont perdues à chaque redémarrage Docker | Conteneurisation et résilience | S4 | 1 | Ibrahim Ben Abdallah | 🟢 Terminée |
| US-028 | Créer un Dockerfile multi-stage par service | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-029 | Orchestrer les services avec Docker Compose | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-030 | Configuration externalisée, services sans état et Actuator | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-040 | Sécuriser la Gateway avec JWT | Innovation et créativité (en plus du travail minimum) | S5 | 5 | — | 🟢 Terminée |
| US-042 | Publier un événement « intervention terminée » via RabbitMQ | Innovation et créativité (en plus du travail minimum) | S5 | 8 | — | 🟢 Terminée |
| US-043 | Traçage distribué (Micrometer Tracing + OpenTelemetry) | Innovation et créativité (en plus du travail minimum) | S5 | 5 | — | 🟢 Terminée |
| US-064 | Front-end web React pour la démonstration | Innovation et créativité (en plus du travail minimum) | S5 | 8 | — | 🟢 Terminée |
| US-065 | Comptes employé et service IT : authentification Keycloak avec rôles | Innovation et créativité (en plus du travail minimum) | S5 | 8 | — | 🟢 Terminée |
| US-066 | Nouveau microservice notification-service (gRPC) | Innovation et créativité (en plus du travail minimum) | S5 | 8 | — | 🟢 Terminée |
| US-067 | Diffuser les événements métier via RabbitMQ (exchange assetpilot.events) | Innovation et créativité (en plus du travail minimum) | S5 | 5 | — | 🟢 Terminée |
| US-069 | Messagerie employé ↔ service IT attachée aux interventions | Innovation et créativité (en plus du travail minimum) | S5 | 8 | — | 🟢 Terminée |
| US-070 | Portail employé : mes équipements, déclarer une panne, mes tickets | Innovation et créativité (en plus du travail minimum) | S5 | 5 | — | 🟢 Terminée |
| US-071 | Escalade automatique des tickets non pris en charge | Innovation et créativité (en plus du travail minimum) | S5 | 3 | — | 🟢 Terminée |
| US-072 | Alerte d’expiration de garantie et notifications par email | Innovation et créativité (en plus du travail minimum) | S5 | 3 | — | 🟢 Terminée |
| US-073 | Supervision de RabbitMQ et démonstration de résilience des notifications | Innovation et créativité (en plus du travail minimum) | S5 | 3 | — | 🟢 Terminée |
| US-075 | Outbox transactionnelle pour les événements RabbitMQ | Innovation et créativité (en plus du travail minimum) | S5 | 5 | — | 🟢 Terminée |
| US-076 | Nouveau microservice audit-service : journal d'audit infalsifiable (Event Sourcing) | Innovation et créativité (en plus du travail minimum) | S5 | 8 | — | 🟢 Terminée |
| US-077 | Nouveau microservice reporting-service : tableau de bord GraphQL alimenté par CQRS | Innovation et créativité (en plus du travail minimum) | S5 | 8 | — | 🟢 Terminée |
| BUG-002 | La Gateway coupe à 1 s et masque les SOAP Faults (panne en cascade) | API Gateway | S5 | 3 | Omar Ezzeddine | 🟢 Terminée |
| US-033 | Compléter le README | Documentation et livraison | S5 | 3 | toute l’équipe | 🟢 Terminée |
| US-034 | Rédiger le rapport final (8 à 12 pages) | Documentation et livraison | S5 | 8 | toute l’équipe | 🟢 Terminée |
| US-035 | Préparer la démonstration et la soutenance | Documentation et livraison | S5 | 3 | toute l’équipe | 🟢 Terminée |
| US-068 | Notifications en temps réel dans le frontend | Innovation et créativité (en plus du travail minimum) | S5 | 5 | Ibrahim Ben Abdallah | 🟢 Terminée |
| US-078 | Nouveau microservice license-service : gestion des licences logicielles (REST HATEOAS, gRPC, SOAP) | Innovation et créativité (en plus du travail minimum) | S6 | 8 | — | 🔵 À faire |
| US-080 | Application mobile : scanner un équipement pour ouvrir sa fiche ou déclarer une panne | Innovation et créativité (en plus du travail minimum) | S6 | 8 | Yessine Koubaa | 🔵 À faire |
| US-081 | Déploiement Kubernetes : plusieurs instances et sondes de santé | Conteneurisation et résilience | S6 | 8 | Omar Ezzeddine | 🔵 À faire |

### Omar Ezzeddine — API Gateway

24 éléments (8 individuels, 16 partagés) · 83 pts · 22 terminés

| ID | Tâche | Partie | Sprint | Pts | Avec | Statut |
|---|---|---|---|---:|---|---|
| US-001 | Initialiser le dépôt GitHub | Organisation du projet et dépôt GitHub | S0 | 2 | toute l’équipe | 🟢 Terminée |
| US-002 | Définir la stratégie de branches et les règles de Pull Request | Organisation du projet et dépôt GitHub | S0 | 2 | toute l’équipe | 🟢 Terminée |
| US-023 | Initialiser Spring Cloud Gateway et les premières routes | API Gateway | S1 | 3 | — | 🟢 Terminée |
| US-004 | Définir l'architecture et les flux interservices | Architecture et contrats interservices | S1 | 3 | toute l’équipe | 🟢 Terminée |
| US-047 | Réponses d'erreur homogènes de la Gateway | API Gateway | S3 | 3 | — | 🟢 Terminée |
| US-048 | Journaliser les requêtes traversant la Gateway | API Gateway | S3 | 2 | — | 🟢 Terminée |
| US-024 | Finaliser le routage, CORS et l'exposition de Swagger via la Gateway | API Gateway | S3 | 3 | Mohamed Triki | 🟢 Terminée |
| US-025 | Écrire les tests unitaires de chaque service | Qualité et tests | S3 | 5 | toute l’équipe | 🟢 Terminée |
| US-026 | Écrire au moins un test d'intégration par style de service | Qualité et tests | S3 | 5 | toute l’équipe | 🟢 Terminée |
| US-027 | Fournir une collection Postman et des scripts curl / grpcurl | Qualité et tests | S3 | 2 | Ibrahim Ben Abdallah | 🟢 Terminée |
| US-038 | Tester les routes de la Gateway | Qualité et tests | S3 | 3 | Mohamed Triki | 🟢 Terminée |
| US-044 | Alléger les images Docker des services | Conteneurisation et résilience | S4 | 3 | — | 🟢 Terminée |
| US-046 | Résilience au niveau de la Gateway (timeouts et circuit breaker avec repli) | API Gateway | S4 | 5 | — | 🟢 Terminée |
| US-049 | Durcir le docker-compose.yml | Conteneurisation et résilience | S4 | 3 | — | 🟢 Terminée |
| US-028 | Créer un Dockerfile multi-stage par service | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-029 | Orchestrer les services avec Docker Compose | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-030 | Configuration externalisée, services sans état et Actuator | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-051 | Tester le lancement sur une machine neuve et écrire le guide de dépannage | Documentation et livraison | S5 | 2 | — | 🟢 Terminée |
| BUG-002 | La Gateway coupe à 1 s et masque les SOAP Faults (panne en cascade) | API Gateway | S5 | 3 | Mohamed Triki | 🟢 Terminée |
| US-033 | Compléter le README | Documentation et livraison | S5 | 3 | toute l’équipe | 🟢 Terminée |
| US-034 | Rédiger le rapport final (8 à 12 pages) | Documentation et livraison | S5 | 8 | toute l’équipe | 🟢 Terminée |
| US-035 | Préparer la démonstration et la soutenance | Documentation et livraison | S5 | 3 | toute l’équipe | 🟢 Terminée |
| US-082 | Alertes Prometheus : prévenir l'équipe avant les utilisateurs | Conteneurisation et résilience | S6 | 3 | — | 🔵 À faire |
| US-081 | Déploiement Kubernetes : plusieurs instances et sondes de santé | Conteneurisation et résilience | S6 | 8 | Mohamed Triki | 🔵 À faire |

### Ibrahim Ben Abdallah — Warranty Service (SOAP)

31 éléments (14 individuels, 17 partagés) · 107 pts · 30 terminés

| ID | Tâche | Partie | Sprint | Pts | Avec | Statut |
|---|---|---|---|---:|---|---|
| US-001 | Initialiser le dépôt GitHub | Organisation du projet et dépôt GitHub | S0 | 2 | toute l’équipe | 🟢 Terminée |
| US-002 | Définir la stratégie de branches et les règles de Pull Request | Organisation du projet et dépôt GitHub | S0 | 2 | toute l’équipe | 🟢 Terminée |
| US-006 | Définir le contrat XSD contract-first du Warranty Service | Architecture et contrats interservices | S1 | 3 | — | 🟢 Terminée |
| US-004 | Définir l'architecture et les flux interservices | Architecture et contrats interservices | S1 | 3 | toute l’équipe | 🟢 Terminée |
| US-017 | Vérifier la couverture d'une garantie (CheckWarranty) | Warranty Service — SOAP | S2 | 3 | — | 🟢 Terminée |
| US-018 | Consulter les détails d'une garantie (GetWarrantyDetails) | Warranty Service — SOAP | S2 | 3 | — | 🟢 Terminée |
| US-019 | Renvoyer des SOAP Faults métier | Warranty Service — SOAP | S2 | 3 | — | 🟢 Terminée |
| US-020 | Appeler le Warranty Service depuis le Asset Service (SOAP) | Communications interservices | S2 | 5 | Yessine Koubaa, Mohamed Triki | 🟢 Terminée |
| US-022 | Déclarer une panne de bout en bout | Communications interservices | S2 | 5 | Yessine Koubaa, Mohamed Triki | 🟢 Terminée |
| US-037 | Regrouper les contrats dans docs/contracts (OpenAPI, .proto, XSD, WSDL) | Architecture et contrats interservices | S3 | 2 | — | 🟢 Terminée |
| US-052 | Enregistrer une garantie (opération SOAP RegisterWarranty) | Warranty Service — SOAP | S3 | 5 | — | 🟢 Terminée |
| US-053 | Lister les garanties qui expirent bientôt (opération SOAP ListExpiringWarranties) | Warranty Service — SOAP | S3 | 3 | — | 🟢 Terminée |
| US-054 | Valider et journaliser les messages SOAP (intercepteurs) | Warranty Service — SOAP | S3 | 3 | — | 🟢 Terminée |
| US-025 | Écrire les tests unitaires de chaque service | Qualité et tests | S3 | 5 | toute l’équipe | 🟢 Terminée |
| US-026 | Écrire au moins un test d'intégration par style de service | Qualité et tests | S3 | 5 | toute l’équipe | 🟢 Terminée |
| US-027 | Fournir une collection Postman et des scripts curl / grpcurl | Qualité et tests | S3 | 2 | Omar Ezzeddine | 🟢 Terminée |
| US-045 | Script de démonstration de la panne du Warranty Service | Conteneurisation et résilience | S4 | 1 | — | 🟢 Terminée |
| US-050 | Exécuter automatiquement la collection Postman (Newman) | Qualité et tests | S4 | 3 | — | 🟢 Terminée |
| US-055 | Enregistrer la garantie à la création d'un équipement (Asset → Warranty RegisterWarranty) | Communications interservices | S4 | 5 | — | 🟢 Terminée |
| BUG-001 | Les garanties du Warranty Service sont perdues à chaque redémarrage Docker | Conteneurisation et résilience | S4 | 1 | Mohamed Triki | 🟢 Terminée |
| US-028 | Créer un Dockerfile multi-stage par service | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-029 | Orchestrer les services avec Docker Compose | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-030 | Configuration externalisée, services sans état et Actuator | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-060 | Exposer en REST les garanties qui expirent bientôt | Communications interservices | S4 | 3 | Yessine Koubaa | 🟢 Terminée |
| US-041 | Tests d'intégration avec Testcontainers (PostgreSQL) | Innovation et créativité (en plus du travail minimum) | S5 | 5 | — | 🟢 Terminée |
| US-056 | Schéma d'architecture final | Documentation et livraison | S5 | 2 | — | 🟢 Terminée |
| US-033 | Compléter le README | Documentation et livraison | S5 | 3 | toute l’équipe | 🟢 Terminée |
| US-034 | Rédiger le rapport final (8 à 12 pages) | Documentation et livraison | S5 | 8 | toute l’équipe | 🟢 Terminée |
| US-035 | Préparer la démonstration et la soutenance | Documentation et livraison | S5 | 3 | toute l’équipe | 🟢 Terminée |
| US-068 | Notifications en temps réel dans le frontend | Innovation et créativité (en plus du travail minimum) | S5 | 5 | Mohamed Triki | 🟢 Terminée |
| US-083 | Tests de contrat entre services (REST, SOAP, gRPC) | Qualité et tests | S6 | 5 | — | 🔵 À faire |

### Yessine Koubaa — Asset Service (REST)

28 éléments (11 individuels, 17 partagés) · 106 pts · 26 terminés

| ID | Tâche | Partie | Sprint | Pts | Avec | Statut |
|---|---|---|---|---:|---|---|
| US-001 | Initialiser le dépôt GitHub | Organisation du projet et dépôt GitHub | S0 | 2 | toute l’équipe | 🟢 Terminée |
| US-002 | Définir la stratégie de branches et les règles de Pull Request | Organisation du projet et dépôt GitHub | S0 | 2 | toute l’équipe | 🟢 Terminée |
| US-008 | Gérer les équipements (CRUD Equipment) | Asset Service — API REST | S1 | 5 | — | 🟢 Terminée |
| US-009 | Gérer les employés (CRUD Employee) | Asset Service — API REST | S1 | 3 | — | 🟢 Terminée |
| US-010 | Affecter et restituer un équipement (Assignment) | Asset Service — API REST | S1 | 5 | — | 🟢 Terminée |
| US-011 | Valider les entrées et centraliser la gestion des erreurs | Asset Service — API REST | S1 | 3 | — | 🟢 Terminée |
| US-004 | Définir l'architecture et les flux interservices | Architecture et contrats interservices | S1 | 3 | toute l’équipe | 🟢 Terminée |
| US-007 | Exporter et versionner la spécification OpenAPI | Architecture et contrats interservices | S1 | 2 | Mohamed Triki | 🟢 Terminée |
| US-020 | Appeler le Warranty Service depuis le Asset Service (SOAP) | Communications interservices | S2 | 5 | Ibrahim Ben Abdallah, Mohamed Triki | 🟢 Terminée |
| US-021 | Appeler le Maintenance Service depuis le Asset Service (gRPC) | Communications interservices | S2 | 5 | Mohamed Triki | 🟢 Terminée |
| US-022 | Déclarer une panne de bout en bout | Communications interservices | S2 | 5 | Mohamed Triki, Ibrahim Ben Abdallah | 🟢 Terminée |
| US-058 | Compléter la documentation OpenAPI | Asset Service — API REST | S3 | 3 | — | 🟢 Terminée |
| US-059 | Consulter l'historique des affectations | Asset Service — API REST | S3 | 3 | — | 🟢 Terminée |
| US-061 | Tester la couche web de l'Asset Service (@WebMvcTest) | Qualité et tests | S3 | 3 | — | 🟢 Terminée |
| US-025 | Écrire les tests unitaires de chaque service | Qualité et tests | S3 | 5 | toute l’équipe | 🟢 Terminée |
| US-026 | Écrire au moins un test d'intégration par style de service | Qualité et tests | S3 | 5 | toute l’équipe | 🟢 Terminée |
| US-057 | Gérer les modifications concurrentes (verrouillage optimiste et ETag) | Asset Service — API REST | S4 | 5 | — | 🟢 Terminée |
| US-028 | Créer un Dockerfile multi-stage par service | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-029 | Orchestrer les services avec Docker Compose | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-030 | Configuration externalisée, services sans état et Actuator | Conteneurisation et résilience | S4 | 3 | toute l’équipe | 🟢 Terminée |
| US-060 | Exposer en REST les garanties qui expirent bientôt | Communications interservices | S4 | 3 | Ibrahim Ben Abdallah | 🟢 Terminée |
| US-063 | Guide d'utilisation de l'API REST pour le front-end | Documentation et livraison | S5 | 2 | — | 🟢 Terminée |
| US-074 | Recommander des équipements disponibles lors d'une affectation | Innovation et créativité (en plus du travail minimum) | S5 | 3 | — | 🟢 Terminée |
| US-033 | Compléter le README | Documentation et livraison | S5 | 3 | toute l’équipe | 🟢 Terminée |
| US-034 | Rédiger le rapport final (8 à 12 pages) | Documentation et livraison | S5 | 8 | toute l’équipe | 🟢 Terminée |
| US-035 | Préparer la démonstration et la soutenance | Documentation et livraison | S5 | 3 | toute l’équipe | 🟢 Terminée |
| US-079 | Étiquette QR code pour chaque équipement | Innovation et créativité (en plus du travail minimum) | S6 | 3 | — | 🔵 À faire |
| US-080 | Application mobile : scanner un équipement pour ouvrir sa fiche ou déclarer une panne | Innovation et créativité (en plus du travail minimum) | S6 | 8 | Mohamed Triki | 🔵 À faire |

## Détail des éléments

<details><summary><b>US-001</b> — Initialiser le dépôt GitHub</summary>

_En tant qu'équipe, nous voulons un dépôt structuré avec un dossier par service afin de travailler en parallèle sans conflit._

**Épic :** EP-01 · **Sprint :** S0 · **Points :** 2 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C7

**Critères d’acceptation**

- [x] Un dossier par service (asset-service, maintenance-service, warranty-service, gateway)
- [x] .gitignore adapté à Maven / IDE
- [x] README initial présentant le sujet et l'équipe

**Réalisation :** branche `main` · [`2d3f4ff`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/2d3f4ff)

</details>

<details><summary><b>US-002</b> — Définir la stratégie de branches et les règles de Pull Request</summary>

_En tant qu'équipe, nous voulons une stratégie Git Flow simplifiée afin de garder main stable et d'intégrer via develop._

**Épic :** EP-01 · **Sprint :** S0 · **Points :** 2 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C7

**Critères d’acceptation**

- [x] Branches main et develop créées
- [x] Une branche feature/* par composant
- [x] Conventions de nommage des branches et des commits documentées
- [x] Intégration dans develop uniquement par Pull Request relue par au moins un membre

**Réalisation :** branche `docs/scrum-ceremonies` · PR [#43](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/43) · [`53f5d60`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/53f5d60)

</details>

<details><summary><b>US-003</b> — Mettre en place le Product Backlog et le tableau GitHub Projects</summary>

_En tant qu'équipe, nous voulons un backlog versionné et synchronisé avec GitHub Issues afin de suivre l'avancement de chaque sprint._

**Épic :** EP-01 · **Sprint :** S1 · **Points :** 3 · **Responsable(s) :** Mohamed Triki · **Grille :** C7

**Critères d’acceptation**

- [x] Backlog maintenu dans docs/backlog/backlog.json
- [x] Issues, labels et milestones (sprints) générés automatiquement
- [x] Tableau GitHub Projects avec les colonnes Backlog / À faire / En cours / En revue / Terminée / Bloquée
- [x] Modèles d'Issues (story, tâche, bug) disponibles

**Réalisation :** branche `docs/product-backlog` · PR [#8](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/8) · [`5b608b1`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/5b608b1)

</details>

<details><summary><b>US-004</b> — Définir l'architecture et les flux interservices</summary>

_En tant qu'équipe, nous voulons une architecture documentée afin de partager une vision commune des services, ports et flux._

**Épic :** EP-02 · **Sprint :** S1 · **Points :** 3 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C1

**Critères d’acceptation**

- [x] Schéma d'architecture avec au moins 3 services et la Gateway
- [x] Flux Asset → Warranty (SOAP) et Asset → Maintenance (gRPC) décrits
- [x] Ports, bases de données et configuration documentés (docs/architecture-configuration.md)

**Réalisation :** branche `feature/services-integration` · PR [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5)

</details>

<details><summary><b>US-005</b> — Définir le contrat .proto versionné du Maintenance Service</summary>

_En tant que développeur du Asset Service, je veux un contrat .proto versionné afin de générer un client gRPC typé._

**Épic :** EP-02 · **Sprint :** S1 · **Points :** 3 · **Responsable(s) :** Mohamed Triki · **Grille :** C3

**Critères d’acceptation**

- [x] Package assetpilot.maintenance.v1
- [x] Messages et RPC (création, planification, suivi en streaming) définis
- [x] Génération du code via le plugin Maven protobuf
- [x] Évolution du contrat pensée : champs réservés (reserved), pas de renumérotation, nouvelle version = nouveau package v2

**Réalisation :** branche `feature/maintenance-grpc` · PR [#1](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/1), [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`ac60f7b`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/ac60f7b), [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5)

</details>

<details><summary><b>US-006</b> — Définir le contrat XSD contract-first du Warranty Service</summary>

_En tant que partenaire, je veux un contrat XSD défini en premier afin que le WSDL soit généré et stable._

**Épic :** EP-02 · **Sprint :** S1 · **Points :** 3 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C4

**Critères d’acceptation**

- [x] warranty.xsd décrit CheckWarranty et GetWarrantyDetails (requêtes / réponses)
- [x] WSDL généré et exposé par Spring WS
- [x] Types de fautes définis dans le contrat
- [x] WSDL généré exporté dans le dépôt (docs/contracts) et validé

**Réalisation :** branche `feature/warranty-soap` · PR [#2](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/2) · [`d904207`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/d904207)

</details>

<details><summary><b>US-007</b> — Exporter et versionner la spécification OpenAPI</summary>

_En tant que consommateur de l'API, je veux une spécification OpenAPI versionnée afin de connaître le contrat REST sans lancer le service._

**Épic :** EP-02 · **Sprint :** S1 · **Points :** 2 · **Responsable(s) :** Yessine Koubaa, Mohamed Triki · **Grille :** C2

**Critères d’acceptation**

- [x] Swagger UI accessible via la Gateway
- [x] Spécification exportée dans docs/openapi
- [x] Descriptions, exemples et codes d'erreur renseignés
- [x] Spécification à jour avec le code (régénérée à chaque changement d'API)

**Réalisation :** branche `feature/services-integration` · PR [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`07bf25d`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/07bf25d)

</details>

<details><summary><b>US-008</b> — Gérer les équipements (CRUD Equipment)</summary>

_En tant que gestionnaire du parc, je veux créer, consulter, modifier et supprimer des équipements afin de tenir l'inventaire à jour._

**Épic :** EP-03 · **Sprint :** S1 · **Points :** 5 · **Responsable(s) :** Yessine Koubaa · **Grille :** C2

**Critères d’acceptation**

- [x] Endpoints GET/POST/PUT/DELETE sous /api/v1/equipments
- [x] Numéro de série unique, statut (AVAILABLE, ASSIGNED, IN_MAINTENANCE, RETIRED)
- [x] Codes HTTP corrects (201, 204, 404, 409)

**Réalisation :** branche `feature/asset-service` · PR [#5](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/5) · [`9aabd25`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/9aabd25)

</details>

<details><summary><b>US-009</b> — Gérer les employés (CRUD Employee)</summary>

_En tant que gestionnaire du parc, je veux gérer les employés afin de pouvoir leur affecter des équipements._

**Épic :** EP-03 · **Sprint :** S1 · **Points :** 3 · **Responsable(s) :** Yessine Koubaa · **Grille :** C2

**Critères d’acceptation**

- [x] Endpoints CRUD sous /api/v1/employees
- [x] Email unique et validé
- [x] Suppression refusée si l'employé a une affectation active

**Réalisation :** branche `feature/asset-service` · PR [#5](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/5) · [`9aabd25`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/9aabd25)

</details>

<details><summary><b>US-010</b> — Affecter et restituer un équipement (Assignment)</summary>

_En tant que gestionnaire du parc, je veux affecter un équipement à un employé puis enregistrer sa restitution afin de suivre qui détient quoi._

**Épic :** EP-03 · **Sprint :** S1 · **Points :** 5 · **Responsable(s) :** Yessine Koubaa · **Grille :** C2

**Critères d’acceptation**

- [x] Création d'une affectation uniquement si l'équipement est AVAILABLE
- [x] Restitution qui clôture l'affectation et remet l'équipement à AVAILABLE
- [x] Historique des affectations consultable par équipement et par employé

**Réalisation :** branche `feature/asset-service` · PR [#5](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/5) · [`9aabd25`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/9aabd25)

</details>

<details><summary><b>US-011</b> — Valider les entrées et centraliser la gestion des erreurs</summary>

_En tant que client de l'API, je veux des erreurs homogènes et explicites afin de corriger facilement mes requêtes._

**Épic :** EP-03 · **Sprint :** S1 · **Points :** 3 · **Responsable(s) :** Yessine Koubaa · **Grille :** C2

**Critères d’acceptation**

- [x] Bean Validation sur les DTO
- [x] @RestControllerAdvice renvoyant un format d'erreur unique (ProblemDetail)
- [x] Erreurs 400 / 404 / 409 / 503 documentées dans OpenAPI

**Réalisation :** branche `feature/asset-service` · PR [#5](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/5) · [`9aabd25`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/9aabd25)

</details>

<details><summary><b>US-012</b> — Paginer et filtrer les listes d'équipements</summary>

_En tant que gestionnaire du parc, je veux paginer et filtrer les équipements par statut ou type afin de retrouver rapidement un matériel._

**Épic :** EP-03 · **Sprint :** S3 · **Points :** 3 · **Responsable(s) :** Mohamed Triki · **Grille :** C2

**Critères d’acceptation**

- [x] Paramètres page, size, sort
- [x] Filtres status et type
- [x] Réponse paginée documentée dans OpenAPI
- [x] Innovation libre, en plus du travail minimum : à prendre par un membre volontaire (s’attribuer la tâche avant de commencer) ; elle s’ajoute à sa contribution

**Réalisation :** branche `feature/equipment-pagination` · PR [#138](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/138) · [`7d4113a`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/7d4113a)

</details>

<details><summary><b>US-013</b> — Créer une demande de maintenance (RPC unaire)</summary>

_En tant que Asset Service, je veux créer une demande de maintenance via gRPC afin d'enregistrer une panne déclarée._

**Épic :** EP-04 · **Sprint :** S2 · **Points :** 3 · **Responsable(s) :** Mohamed Triki · **Grille :** C3

**Critères d’acceptation**

- [x] RPC CreateMaintenanceRequest
- [x] Validation des champs → INVALID_ARGUMENT
- [x] Demande persistée dans la base propre au service

**Réalisation :** branche `feature/maintenance-grpc` · PR [#1](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/1), [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`ac60f7b`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/ac60f7b), [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5)

</details>

<details><summary><b>US-014</b> — Planifier une intervention et gérer son cycle de vie</summary>

_En tant que technicien, je veux planifier une intervention et faire évoluer son statut afin de suivre la réparation._

**Épic :** EP-04 · **Sprint :** S2 · **Points :** 5 · **Responsable(s) :** Mohamed Triki · **Grille :** C3

**Critères d’acceptation**

- [x] RPC ScheduleIntervention et mise à jour de statut
- [x] Transitions autorisées contrôlées (ex. COMPLETED non modifiable) → FAILED_PRECONDITION
- [x] Ressource inconnue → NOT_FOUND

**Réalisation :** branche `feature/maintenance-grpc` · PR [#1](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/1), [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`ac60f7b`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/ac60f7b), [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5)

</details>

<details><summary><b>US-015</b> — Suivre les changements de statut en streaming</summary>

_En tant que client, je veux m'abonner aux changements de statut d'une intervention afin d'être notifié en temps réel._

**Épic :** EP-04 · **Sprint :** S2 · **Points :** 5 · **Responsable(s) :** Mohamed Triki · **Grille :** C3

**Critères d’acceptation**

- [x] RPC server-streaming de suivi
- [x] Chaque changement de statut est poussé aux abonnés
- [x] Le flux se termine quand l'intervention est COMPLETED ou CANCELLED

**Réalisation :** branche `feature/maintenance-grpc` · PR [#1](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/1), [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`ac60f7b`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/ac60f7b), [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5)

</details>

<details><summary><b>US-016</b> — Gérer les codes de statut gRPC et les deadlines</summary>

_En tant que service appelant, je veux des codes gRPC explicites et des deadlines afin de ne jamais rester bloqué._

**Épic :** EP-04 · **Sprint :** S2 · **Points :** 3 · **Responsable(s) :** Mohamed Triki · **Grille :** C3

**Critères d’acceptation**

- [x] Exceptions métier traduites en Status gRPC
- [x] Deadline configurée côté client (3 s)
- [x] DEADLINE_EXCEEDED / UNAVAILABLE gérés côté appelant
- [x] Deadline aussi sur le RPC en streaming

**Réalisation :** branche `feature/maintenance-grpc` · PR [#1](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/1), [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`ac60f7b`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/ac60f7b), [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5)

</details>

<details><summary><b>US-017</b> — Vérifier la couverture d'une garantie (CheckWarranty)</summary>

_En tant que Asset Service, je veux savoir si un équipement est couvert afin de décider de la prise en charge d'une intervention._

**Épic :** EP-05 · **Sprint :** S2 · **Points :** 3 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C4

**Critères d’acceptation**

- [x] Opération SOAP CheckWarranty conforme au XSD
- [x] Réponse : couvert / non couvert, date de fin
- [x] Testée via SoapUI / Postman

**Réalisation :** branche `feature/warranty-soap` · PR [#2](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/2) · [`d904207`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/d904207)

</details>

<details><summary><b>US-018</b> — Consulter les détails d'une garantie (GetWarrantyDetails)</summary>

_En tant que gestionnaire du parc, je veux consulter les détails d'une garantie afin de connaître le fournisseur, le type et la période de couverture._

**Épic :** EP-05 · **Sprint :** S2 · **Points :** 3 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C4

**Critères d’acceptation**

- [x] Opération SOAP GetWarrantyDetails conforme au XSD
- [x] Données de garanties simulées (partenaire externe)

**Réalisation :** branche `feature/warranty-soap` · PR [#2](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/2) · [`d904207`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/d904207)

</details>

<details><summary><b>US-019</b> — Renvoyer des SOAP Faults métier</summary>

_En tant que client SOAP, je veux des SOAP Faults explicites afin de distinguer une garantie inexistante d'une requête invalide._

**Épic :** EP-05 · **Sprint :** S2 · **Points :** 3 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C4

**Critères d’acceptation**

- [x] Fault WARRANTY_NOT_FOUND
- [x] Fault pour requête invalide
- [x] Détail de la faute structuré et documenté

**Réalisation :** branche `feature/warranty-soap` · PR [#2](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/2) · [`d904207`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/d904207)

</details>

<details><summary><b>US-020</b> — Appeler le Warranty Service depuis le Asset Service (SOAP)</summary>

_En tant que Asset Service, je veux vérifier la garantie via SOAP avant une intervention afin d'indiquer si elle est couverte._

**Épic :** EP-06 · **Sprint :** S2 · **Points :** 5 · **Responsable(s) :** Yessine Koubaa, Ibrahim Ben Abdallah, Mohamed Triki · **Grille :** C1, C4

**Critères d’acceptation**

- [x] Client Spring WS généré depuis le XSD
- [x] WARRANTY_NOT_FOUND → covered=false, status=NOT_FOUND
- [x] Service injoignable / timeout → repli status=UNKNOWN, verified=false

**Dépend de :** US-017, US-019

**Réalisation :** branche `feature/services-integration` · PR [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5)

</details>

<details><summary><b>US-021</b> — Appeler le Maintenance Service depuis le Asset Service (gRPC)</summary>

_En tant que Asset Service, je veux créer et planifier une intervention via gRPC afin de déclencher la maintenance d'un équipement._

**Épic :** EP-06 · **Sprint :** S2 · **Points :** 5 · **Responsable(s) :** Yessine Koubaa, Mohamed Triki · **Grille :** C1, C3

**Critères d’acceptation**

- [x] Client gRPC généré depuis le .proto
- [x] Deadline de 3 s par appel
- [x] Erreurs gRPC traduites en réponses HTTP cohérentes

**Dépend de :** US-013, US-014, US-016

**Réalisation :** branche `feature/services-integration` · PR [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5)

</details>

<details><summary><b>US-022</b> — Déclarer une panne de bout en bout</summary>

_En tant que gestionnaire du parc, je veux déclarer une panne sur un équipement afin que la garantie soit vérifiée et l'intervention créée automatiquement._

**Épic :** EP-06 · **Sprint :** S2 · **Points :** 5 · **Responsable(s) :** Yessine Koubaa, Mohamed Triki, Ibrahim Ben Abdallah · **Grille :** C1

**Critères d’acceptation**

- [x] POST /api/v1/equipments/{id}/maintenance-requests
- [x] Vérification garantie puis création / planification de l'intervention
- [x] Équipement en IN_MAINTENANCE, puis ASSIGNED/AVAILABLE à la clôture

**Dépend de :** US-020, US-021

**Réalisation :** branche `feature/services-integration` · PR [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5)

</details>

<details><summary><b>US-023</b> — Initialiser Spring Cloud Gateway et les premières routes</summary>

_En tant que client, je veux un point d'entrée unique afin de ne pas connaître l'adresse de chaque service._

**Épic :** EP-07 · **Sprint :** S1 · **Points :** 3 · **Responsable(s) :** Omar Ezzeddine · **Grille :** C1

**Critères d’acceptation**

- [x] Projet Gateway Spring Boot 3.3.x
- [x] Route /api/v1/** → Asset Service
- [x] Route /ws/** → Warranty Service

**Réalisation :** branche `feature/api-gateway` · PR [#4](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/4) · [`787d013`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/787d013)

</details>

<details><summary><b>US-024</b> — Finaliser le routage, CORS et l'exposition de Swagger via la Gateway</summary>

_En tant que front-end, je veux accéder à toutes les API et à leur documentation via la Gateway afin de simplifier l'intégration._

**Épic :** EP-07 · **Sprint :** S3 · **Points :** 3 · **Responsable(s) :** Omar Ezzeddine, Mohamed Triki · **Grille :** C1

**Critères d’acceptation**

- [x] Routes /swagger-ui/** et /v3/api-docs/** exposées
- [x] CORS configuré pour le front-end
- [x] URLs des services externalisées (variables d'environnement)
- [x] Tests de routage

**Dépend de :** US-023

**Réalisation :** branche `feature/services-integration` · PR [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5), [`07bf25d`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/07bf25d)

</details>

<details><summary><b>US-025</b> — Écrire les tests unitaires de chaque service</summary>

_En tant qu'équipe, nous voulons des tests unitaires sur la logique métier afin d'éviter les régressions._

**Épic :** EP-08 · **Sprint :** S3 · **Points :** 5 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C7

**Critères d’acceptation**

- [x] Tests des services / règles métier de chaque microservice
- [x] mvn test passe pour chaque module
- [x] Répartition : chacun teste la logique métier de son service — Mohamed → Maintenance · Omar → Gateway · Ibrahim → Warranty · Yessine → Asset

**Réalisation :** branche `feature/asset-service` · PR [#10](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/10), [#20](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/20), [#32](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/32) · [`1acc6b8`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/1acc6b8), [`6013b28`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/6013b28), [`7450ebd`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/7450ebd)

</details>

<details><summary><b>US-026</b> — Écrire au moins un test d'intégration par style de service</summary>

_En tant qu'équipe, nous voulons valider chaque protocole de bout en bout afin de garantir le respect des contrats._

**Épic :** EP-08 · **Sprint :** S3 · **Points :** 5 · **Responsable(s) :** Omar Ezzeddine, Mohamed Triki, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C7

**Critères d’acceptation**

- [x] Test d'intégration REST (MockMvc / WebTestClient)
- [x] Test d'intégration gRPC (serveur in-process)
- [x] Test d'intégration SOAP (MockWebServiceClient)
- [x] Test du flux interservices

**Réalisation :** branche `feature/resilience4j` · PR [#10](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/10), [#20](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/20) · [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5), [`1acc6b8`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/1acc6b8), [`6013b28`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/6013b28)

</details>

<details><summary><b>US-027</b> — Fournir une collection Postman et des scripts curl / grpcurl</summary>

_En tant qu'évaluateur, je veux une collection de tests prête à l'emploi afin de rejouer les scénarios rapidement._

**Épic :** EP-08 · **Sprint :** S3 · **Points :** 2 · **Responsable(s) :** Omar Ezzeddine, Ibrahim Ben Abdallah · **Grille :** C8

**Critères d’acceptation**

- [x] Collection Postman couvrant REST, SOAP et le flux principal
- [x] Exemples grpcurl pour le Maintenance Service

**Réalisation :** branche `feature/warranty-soap` · PR [#16](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/16), [#19](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/19), [#21](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/21) · [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5), [`28bfb5d`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/28bfb5d), [`6956d33`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/6956d33), [`e620bb2`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/e620bb2)

</details>

<details><summary><b>US-028</b> — Créer un Dockerfile multi-stage par service</summary>

_En tant qu'équipe, nous voulons des images légères et reproductibles afin de déployer chaque service de façon identique._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 3 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C5

**Critères d’acceptation**

- [x] Étape build Maven + étape runtime JRE 17 (2 FROM)
- [x] Utilisateur non-root
- [x] Image construite sans dépendance locale

**Réalisation :** branche `feature/services-integration` · PR [#9](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/9) · [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5)

</details>

<details><summary><b>US-029</b> — Orchestrer les services avec Docker Compose</summary>

_En tant qu'évaluateur, je veux lancer toute la plateforme en une commande afin de tester facilement._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 3 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C5

**Critères d’acceptation**

- [x] docker-compose.yml à la racine
- [x] Réseau interne et volumes
- [x] Healthchecks et depends_on: condition: service_healthy
- [x] Lancement validé par « docker compose up » sur une machine neuve, sans manipulation manuelle
- [x] Découverte des services par le DNS de Docker Compose (noms de services, pas d'IP)

**Dépend de :** US-028

**Réalisation :** branche `feature/database-postgresql` · PR [#7](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/7) · [`becc8d5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/becc8d5), [`422407c`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/422407c)

</details>

<details><summary><b>US-030</b> — Configuration externalisée, services sans état et Actuator</summary>

_En tant qu'opérateur, je veux configurer les services par variables d'environnement et surveiller leur santé afin d'exploiter la plateforme._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 3 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C6

**Critères d’acceptation**

- [x] Ports, URLs, identifiants et timeouts injectés par variables d'environnement ou fichier .env
- [x] Fichier .env.example versionné, .env ignoré par git, aucun secret en dur dans le dépôt
- [x] Services sans état (aucune session en mémoire, état uniquement en base)
- [x] Logs sur la sortie standard (pas de fichier de log)
- [x] /actuator/health exposé sur chaque service et utilisé par les healthchecks
- [x] Répartition : chacun vérifie son service (variables d'environnement, aucun secret en dur, Actuator, logs sur stdout)

**Réalisation :** branche `feature/database-postgresql` · PR [#7](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/7) · [`422407c`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/422407c)

</details>

<details><summary><b>US-031</b> — Résilience avec Resilience4j (timeout, retry avec backoff, circuit breaker et repli)</summary>

_En tant qu'utilisateur, je veux que la plateforme reste utilisable quand un service tombe afin de ne pas bloquer la déclaration de pannes._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 8 · **Responsable(s) :** Mohamed Triki · **Grille :** C6

**Critères d’acceptation**

- [x] Dépendance resilience4j-spring-boot3 dans le Asset Service
- [x] Timeout explicite sur tous les appels réseau (SOAP via WebServiceTemplate, gRPC via deadline, Gateway)
- [x] @Retry avec backoff exponentiel et @CircuitBreaker sur les appels Warranty (SOAP) et Maintenance (gRPC)
- [x] Méthode de repli (fallbackMethod) qui renvoie une réponse dégradée cohérente
- [x] État du circuit breaker visible via /actuator/health ou /actuator/circuitbreakers
- [x] Panne simulée démontrée : docker compose stop warranty-service → la déclaration de panne fonctionne en mode dégradé

**Dépend de :** US-020, US-021

**Réalisation :** branche `feature/resilience4j` · PR [#10](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/10) · [`ab299ae`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/ab299ae), [`1acc6b8`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/1acc6b8), [`5ec991d`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/5ec991d), [`d145cfb`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/d145cfb)

</details>

<details><summary><b>US-032</b> — Ajouter un identifiant de corrélation dans les logs</summary>

_En tant que développeur, je veux suivre une requête à travers les services afin de diagnostiquer plus vite._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 3 · **Responsable(s) :** Mohamed Triki · **Grille :** C6

**Critères d’acceptation**

- [x] En-tête de corrélation propagé par la Gateway et les clients SOAP / gRPC
- [x] Identifiant présent dans les logs (MDC)
- [x] L'identifiant est propagé aux appels sortants : en-tête HTTP du SOAP (WebServiceTemplate) et métadonnée gRPC
- [x] Innovation libre, en plus du travail minimum : à prendre par un membre volontaire (s’attribuer la tâche avant de commencer) ; elle s’ajoute à sa contribution

**Réalisation :** branche `feature/distributed-tracing` · PR [#29](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/29) · [`addf085`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/addf085)

</details>

<details><summary><b>US-033</b> — Compléter le README</summary>

_En tant qu'évaluateur, je veux un README complet afin de comprendre, lancer et tester le projet._

**Épic :** EP-10 · **Sprint :** S5 · **Points :** 3 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C8

**Critères d’acceptation**

- [x] Sujet, architecture, prérequis
- [x] Commandes de lancement et de test
- [x] Ports, URLs et exemples d'appels
- [x] Liens vers les contrats (OpenAPI, .proto, XSD/WSDL)
- [x] Répartition : chacun rédige la section de son service ; relecture croisée avant la remise

**Réalisation :** PR [#136](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/136), [#142](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/142) · [`e385c12`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/e385c12)

</details>

<details><summary><b>US-034</b> — Rédiger le rapport final (8 à 12 pages)</summary>

_En tant qu'équipe, nous voulons un rapport PDF clair afin de justifier nos choix d'architecture et présenter le travail._

**Épic :** EP-10 · **Sprint :** S5 · **Points :** 8 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C8

**Critères d’acceptation**

- [x] Problème traité et découpage en services
- [x] Choix d'architecture et justification de chaque protocole (REST, gRPC, SOAP)
- [x] Difficultés rencontrées, limites et pistes d'amélioration
- [x] 8 à 12 pages, export PDF
- [x] Travail d’équipe : plan, introduction, architecture, difficultés, limites et pistes d’amélioration rédigés ensemble
- [x] Chaque membre rédige la section de son service et de ses tâches (~2,5 pages)
- [x] Relecture croisée : chaque section est relue par un autre membre ; mise en forme et export PDF faits ensemble

</details>

<details><summary><b>US-035</b> — Préparer la démonstration et la soutenance</summary>

_En tant qu'équipe, nous voulons un scénario de démonstration répété afin de tenir les 15 minutes et répondre aux questions individuelles._

**Épic :** EP-10 · **Sprint :** S5 · **Points :** 3 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine, Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C8

**Critères d’acceptation**

- [x] Démonstration de 15 minutes couvrant REST, gRPC (unaire + streaming), SOAP (dont un SOAP Fault)
- [x] Démarrage via « docker compose up » et panne simulée en direct (résilience)
- [x] Chaque membre capable d'expliquer l'ensemble du projet (questions individuelles sur papier)
- [x] Travail d’équipe : scénario de démo construit ensemble et répété au moins deux fois en conditions réelles
- [x] Chaque membre présente sa partie et doit pouvoir expliquer les trois protocoles, la résilience et Docker
- [x] Préparation commune aux questions individuelles (questions types et réponses partagées)

</details>

<details><summary><b>US-036</b> — Migrer les bases H2 vers PostgreSQL (une base par service)</summary>

_En tant qu'équipe, nous voulons une base PostgreSQL par service afin de persister les données de façon fiable (l'énoncé accepte aussi un stockage propre : H2 fichier + volume suffit, PostgreSQL est un plus)._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 5 · **Responsable(s) :** Mohamed Triki · **Grille :** C5, C6

**Critères d’acceptation**

- [x] Driver org.postgresql:postgresql dans asset, maintenance et warranty (H2 conservé pour les tests)
- [x] Un conteneur PostgreSQL par service (assetdb, maintenancedb, warrantydb) avec volume et healthcheck pg_isready
- [x] URL, utilisateur et mot de passe externalisés par variables d'environnement
- [x] depends_on: condition: service_healthy entre chaque service et sa base

**Réalisation :** branche `feature/database-postgresql` · PR [#7](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/7) · [`422407c`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/422407c), [`2ceb2fe`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/2ceb2fe)

</details>

<details><summary><b>BUG-001</b> — Les garanties du Warranty Service sont perdues à chaque redémarrage Docker</summary>

_Dans docker-compose, warranty-service utilise H2 en mémoire avec ddl-auto=create-drop et sans volume._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 1 · **Responsable(s) :** Mohamed Triki, Ibrahim Ben Abdallah · **Grille :** C5

**Critères d’acceptation**

- [x] Données de garanties persistées entre deux redémarrages (volume ou PostgreSQL)

**Réalisation :** branche `feature/database-postgresql` · PR [#7](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/7) · [`422407c`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/422407c)

</details>

<details><summary><b>US-037</b> — Regrouper les contrats dans docs/contracts (OpenAPI, .proto, XSD, WSDL)</summary>

_En tant qu'évaluatrice, je veux trouver tous les contrats au même endroit afin de les vérifier sans lancer les services._

**Épic :** EP-02 · **Sprint :** S3 · **Points :** 2 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C1, C8

**Critères d’acceptation**

- [x] openapi.yaml, maintenance.proto, warranty.xsd et warranty.wsdl présents dans docs/contracts
- [x] Copies embarquées dans asset-service synchronisées avec les originaux
- [x] Liens depuis le README

**Réalisation :** branche `docs/us-037-contracts` · PR [#139](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/139) · [`7f1770d`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/7f1770d)

</details>

<details><summary><b>US-038</b> — Tester les routes de la Gateway</summary>

_En tant qu'équipe, nous voulons vérifier le routage de la Gateway afin de garantir le point d'entrée unique._

**Épic :** EP-08 · **Sprint :** S3 · **Points :** 3 · **Responsable(s) :** Omar Ezzeddine, Mohamed Triki · **Grille :** C7

**Critères d’acceptation**

- [x] Test des routes /api/v1/**, /ws/**, /swagger-ui/**
- [x] Test de la configuration CORS
- [x] Fait : routes /api/v1/**, /ws/** et /v3/api-docs testées (GatewaySecurity*Test, GatewayCircuitBreakerTest) ; CORS testé par GatewayCorsTest (preflight sans jeton, origines refusées, en-têtes exposés ETag / Location / X-Trace-Id)

**Réalisation :** branche `feature/api-gateway` · PR [#32](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/32), [#129](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/129) · [`8ccc994`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/8ccc994)

</details>

<details><summary><b>US-039</b> — Pipeline CI GitHub Actions (build + tests Maven de chaque service)</summary>

_En tant qu'équipe, nous voulons une CI qui construit et teste chaque service à chaque PR afin de détecter les régressions avant la fusion._

**Épic :** EP-11 · **Sprint :** S4 · **Points :** 3 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS, C7

**Critères d’acceptation**

- [x] Workflow par service (matrix) : mvn -B verify
- [x] Build des images Docker
- [x] Badge de statut dans le README
- [x] Innovation libre, en plus du travail minimum : à prendre par un membre volontaire (s’attribuer la tâche avant de commencer) ; elle s’ajoute à sa contribution

**Réalisation :** branche `feature/ci-pipeline` · PR [#28](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/28) · [`8111ce6`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/8111ce6)

</details>

<details><summary><b>US-040</b> — Sécuriser la Gateway avec JWT</summary>

_En tant qu'administrateur, je veux que seules les requêtes authentifiées passent la Gateway afin de protéger les API._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 5 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS

**Critères d’acceptation**

- [x] Validation d'un JWT (Spring Security resource server)
- [x] Clé / issuer injectés par variable d'environnement
- [x] Démontré avec Postman (401 sans jeton, 200 avec)
- [x] Innovation libre, en plus du travail minimum : à prendre par un membre volontaire (s’attribuer la tâche avant de commencer) ; elle s’ajoute à sa contribution

**Réalisation :** branche `feature/keycloak-auth` · PR [#26](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/26) · [`859687a`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/859687a), [`11be3a6`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/11be3a6)

</details>

<details><summary><b>US-041</b> — Tests d'intégration avec Testcontainers (PostgreSQL)</summary>

_En tant qu'équipe, nous voulons tester la persistance contre une vraie base PostgreSQL afin d'éviter les écarts H2 / production._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 5 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** BONUS, C7

**Critères d’acceptation**

- [x] @Testcontainers + PostgreSQLContainer sur au moins un service
- [x] Exécuté par la CI
- [x] Innovation libre, en plus du travail minimum : à prendre par un membre volontaire (s’attribuer la tâche avant de commencer) ; elle s’ajoute à sa contribution

**Dépend de :** US-036

**Réalisation :** branche `feature/us-041-postgresql-testcontainers` · PR [#140](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/140) · [`4433d57`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/4433d57)

</details>

<details><summary><b>US-042</b> — Publier un événement « intervention terminée » via RabbitMQ</summary>

_En tant que Asset Service, je veux être notifié de façon asynchrone de la fin d'une intervention afin de mettre à jour le statut de l'équipement sans appel synchrone._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 8 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS

**Critères d’acceptation**

- [x] Conteneur RabbitMQ dans docker-compose
- [x] Événement publié par Maintenance et consommé par Asset
- [x] Démontré en soutenance

**Réalisation :** branche `feature/notification-service` · PR [#24](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/24) · [`9ae5f19`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/9ae5f19), [`824fac5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/824fac5)

</details>

<details><summary><b>US-043</b> — Traçage distribué (Micrometer Tracing + OpenTelemetry)</summary>

_En tant que développeur, je veux visualiser une requête à travers la Gateway et les services afin de diagnostiquer les lenteurs._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 5 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS, C6

**Critères d’acceptation**

- [x] Micrometer Tracing + exporteur OTLP
- [x] Conteneur Jaeger / Zipkin dans docker-compose
- [x] Trace complète Gateway → Asset → Warranty / Maintenance démontrée
- [x] Innovation libre, en plus du travail minimum : à prendre par un membre volontaire (s’attribuer la tâche avant de commencer) ; elle s’ajoute à sa contribution

**Dépend de :** US-032

**Réalisation :** branche `feature/distributed-tracing` · PR [#29](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/29) · [`addf085`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/addf085), [`e24f4ba`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/e24f4ba)

</details>

<details><summary><b>US-044</b> — Alléger les images Docker des services</summary>

_En tant qu'équipe, je veux des images Docker légères afin d'accélérer le déploiement et de réduire la surface d'attaque._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 3 · **Responsable(s) :** Omar Ezzeddine · **Grille :** C5

**Critères d’acceptation**

- [x] Image d'exécution JRE minimale (Alpine ou distroless) pour chaque service
- [x] Jar Spring Boot en couches (layertools) : dépendances en cache séparé du code
- [x] Taille des images mesurée avant/après et reportée dans le rapport
- [x] docker compose up --build fonctionne toujours, healthchecks UP

**Réalisation :** branche `feature/US-044-049-docker-hardening` · [`c517a4a`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/c517a4a)

</details>

<details><summary><b>US-045</b> — Script de démonstration de la panne du Warranty Service</summary>

_En tant qu'équipe, je veux un script qui simule la panne du Warranty Service afin de démontrer la résilience sans hésitation pendant la soutenance._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 1 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C6

**Critères d’acceptation**

- [x] scripts/demo-resilience.sh et .ps1 : arrêt du Warranty Service, déclarations de panne en mode dégradé (UNKNOWN)
- [x] Affichage de l'état du circuit breaker (CLOSED → OPEN → HALF_OPEN → CLOSED)
- [x] Redémarrage du Warranty Service et retour à la normale vérifié

**Dépend de :** US-031

**Réalisation :** branche `feature/demo-resilience` · PR [#15](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/15) · [`4bbe4f3`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/4bbe4f3)

</details>

<details><summary><b>US-046</b> — Résilience au niveau de la Gateway (timeouts et circuit breaker avec repli)</summary>

_En tant que client de l'API, je veux une réponse rapide et explicite quand un service est en panne afin de ne pas attendre indéfiniment._

**Épic :** EP-07 · **Sprint :** S4 · **Points :** 5 · **Responsable(s) :** Omar Ezzeddine · **Grille :** C6

**Critères d’acceptation**

- [x] Timeouts de connexion et de lecture sur chaque route
- [x] Circuit breaker par route (Asset, Warranty) avec route de repli
- [x] Repli : réponse Problem Details 503 indiquant le service indisponible
- [x] Démontré en arrêtant asset-service ou warranty-service

**Réalisation :** branche `feature/api-gateway` · PR [#32](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/32) · [`7450ebd`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/7450ebd), [`158a19c`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/158a19c)

</details>

<details><summary><b>US-047</b> — Réponses d'erreur homogènes de la Gateway</summary>

_En tant que développeur front-end, je veux que les erreurs de la Gateway aient le même format que celles des services afin de les traiter de façon uniforme._

**Épic :** EP-07 · **Sprint :** S3 · **Points :** 3 · **Responsable(s) :** Omar Ezzeddine · **Grille :** C2

**Critères d’acceptation**

- [x] Route inconnue → 404, service injoignable → 502/503, délai dépassé → 504
- [x] Corps au format Problem Details (RFC 7807), comme l'Asset Service
- [x] Cas couverts par des tests

**Réalisation :** branche `feature/api-gateway` · PR [#32](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/32) · [`7450ebd`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/7450ebd), [`158a19c`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/158a19c)

</details>

<details><summary><b>US-048</b> — Journaliser les requêtes traversant la Gateway</summary>

_En tant qu'exploitant, je veux voir chaque requête dans les logs de la Gateway afin de diagnostiquer rapidement une panne._

**Épic :** EP-07 · **Sprint :** S3 · **Points :** 2 · **Responsable(s) :** Omar Ezzeddine · **Grille :** C6

**Critères d’acceptation**

- [x] Une ligne par requête sur stdout : méthode, chemin, route, statut, durée
- [x] Aucune donnée sensible journalisée (en-tête Authorization masqué)

**Réalisation :** branche `feature/api-gateway` · PR [#32](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/32) · [`7450ebd`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/7450ebd), [`158a19c`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/158a19c)

</details>

<details><summary><b>US-049</b> — Durcir le docker-compose.yml</summary>

_En tant qu'équipe, je veux un Compose proche de la production afin de montrer une orchestration maîtrisée._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 3 · **Responsable(s) :** Omar Ezzeddine · **Grille :** C5

**Critères d’acceptation**

- [x] Limites de mémoire et de CPU pour chaque conteneur
- [x] Ports des bases de données publiés seulement dans un profil ou un fichier dev
- [x] Politique de redémarrage et dépendances vérifiées ; docker compose config sans avertissement

**Réalisation :** branche `feature/US-044-049-docker-hardening` · [`33c99d9`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/33c99d9)

</details>

<details><summary><b>US-050</b> — Exécuter automatiquement la collection Postman (Newman)</summary>

_En tant qu'équipe, je veux lancer tous les scénarios Postman en une commande afin de vérifier l'application avant chaque démo._

**Épic :** EP-08 · **Sprint :** S4 · **Points :** 3 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C7, C8

**Critères d’acceptation**

- [x] scripts/run-api-tests.sh et .ps1 lancent la collection avec Newman (ou npx newman)
- [x] Rapport lisible en sortie ; code de retour non nul en cas d'échec
- [x] Commande documentée dans le README

**Réalisation :** branche `feature/newman` · PR [#16](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/16) · [`e620bb2`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/e620bb2)

</details>

<details><summary><b>US-051</b> — Tester le lancement sur une machine neuve et écrire le guide de dépannage</summary>

_En tant qu'enseignante, je veux lancer le projet sans aide sur ma machine afin de l'évaluer._

**Épic :** EP-10 · **Sprint :** S5 · **Points :** 2 · **Responsable(s) :** Omar Ezzeddine · **Grille :** C5, C8

**Critères d’acceptation**

- [x] git clone + docker compose up --build testé sur une machine sans cache Docker
- [x] Section « Dépannage » du README : ports occupés, mémoire Docker, volumes à réinitialiser

**Réalisation :** branche `docs/US-051-depannage`

</details>

<details><summary><b>US-052</b> — Enregistrer une garantie (opération SOAP RegisterWarranty)</summary>

_En tant que gestionnaire de parc, je veux enregistrer la garantie d'un nouvel équipement afin qu'elle soit vérifiée lors des pannes._

**Épic :** EP-05 · **Sprint :** S3 · **Points :** 5 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C4

**Critères d’acceptation**

- [x] Contract-first : RegisterWarrantyRequest/Response ajoutés au XSD avant le code
- [x] WSDL régénéré et valide ; copie du XSD dans l'Asset Service synchronisée
- [x] SOAP Faults : DUPLICATE_WARRANTY, INVALID_WARRANTY_DATES
- [x] Tests de l'endpoint (succès et faults)

**Réalisation :** branche `feature/warranty-soap` · PR [#13](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/13) · [`c1a166e`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/c1a166e)

</details>

<details><summary><b>US-053</b> — Lister les garanties qui expirent bientôt (opération SOAP ListExpiringWarranties)</summary>

_En tant que gestionnaire de parc, je veux connaître les garanties qui expirent dans les prochains jours afin d'anticiper leur renouvellement._

**Épic :** EP-05 · **Sprint :** S3 · **Points :** 3 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C4

**Critères d’acceptation**

- [x] Contract-first : opération ajoutée au XSD avec le paramètre days
- [x] SOAP Fault INVALID_WARRANTY_REQUEST si days <= 0
- [x] Tests de l'endpoint

**Réalisation :** branche `feature/warranty-soap` · PR [#13](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/13) · [`c1a166e`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/c1a166e)

</details>

<details><summary><b>US-054</b> — Valider et journaliser les messages SOAP (intercepteurs)</summary>

_En tant qu'exploitant, je veux que tout message SOAP non conforme au XSD soit rejeté et que chaque échange soit tracé afin de diagnostiquer les erreurs d'un partenaire._

**Épic :** EP-05 · **Sprint :** S3 · **Points :** 3 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C4

**Critères d’acceptation**

- [x] PayloadValidatingInterceptor : requêtes et réponses validées contre le XSD
- [x] Message invalide → SOAP Fault client explicite
- [x] Journalisation de chaque opération (nom, assetId, durée, résultat) sur stdout

**Réalisation :** branche `feature/warranty-soap` · PR [#14](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/14) · [`e7af24e`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/e7af24e)

</details>

<details><summary><b>US-055</b> — Enregistrer la garantie à la création d'un équipement (Asset → Warranty RegisterWarranty)</summary>

_En tant que gestionnaire de parc, je veux saisir la garantie en même temps que l'équipement afin de ne pas l'oublier._

**Épic :** EP-06 · **Sprint :** S4 · **Points :** 5 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C1, C6

**Critères d’acceptation**

- [x] Champs de garantie optionnels dans la création d'un équipement (REST)
- [x] Appel SOAP RegisterWarranty via WebServiceTemplate, avec timeout
- [x] Retry et circuit breaker « warranty » réutilisés ; repli : équipement créé, garantie marquée à enregistrer
- [x] Test d'intégration avec MockWebServiceServer

**Dépend de :** US-052

**Réalisation :** branche `feature/asset-register-warranty` · PR [#17](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/17) · [`ef0e827`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/ef0e827)

</details>

<details><summary><b>US-056</b> — Schéma d'architecture final</summary>

_En tant que lecteur du rapport, je veux un schéma exact de l'architecture afin de comprendre les services, leurs bases et leurs flux._

**Épic :** EP-10 · **Sprint :** S5 · **Points :** 2 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** C1, C8

**Critères d’acceptation**

- [x] Diagramme : services, bases, Gateway, protocoles et sens des appels
- [x] Source versionnée (Mermaid ou draw.io) et image exportée
- [x] Intégré au README et au rapport
- [x] Schéma ASCII déjà présent dans le README : reste la source Mermaid / draw.io et l'image exportée

</details>

<details><summary><b>US-057</b> — Gérer les modifications concurrentes (verrouillage optimiste et ETag)</summary>

_En tant que gestionnaire de parc, je veux être averti si quelqu'un a modifié un équipement en même temps que moi afin de ne pas écraser ses changements._

**Épic :** EP-03 · **Sprint :** S4 · **Points :** 5 · **Responsable(s) :** Yessine Koubaa · **Grille :** C2

**Critères d’acceptation**

- [x] Champ @Version sur Equipment, Employee et Assignment (migration Flyway)
- [x] En-tête ETag sur GET ; If-Match accepté sur PUT
- [x] Version obsolète → 412 Precondition Failed (ou 409) en Problem Details
- [x] Tests des cas concurrents

**Réalisation :** branche `feature/asset-service` · PR [#19](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/19) · [`83a47cf`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/83a47cf), [`dc4ee87`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/dc4ee87)

</details>

<details><summary><b>US-058</b> — Compléter la documentation OpenAPI</summary>

_En tant que développeur front-end, je veux une spécification OpenAPI complète afin d'intégrer l'API sans lire le code._

**Épic :** EP-03 · **Sprint :** S3 · **Points :** 3 · **Responsable(s) :** Yessine Koubaa · **Grille :** C2

**Critères d’acceptation**

- [x] @ApiResponse pour chaque code renvoyé (200, 201, 204, 400, 404, 409, 503)
- [x] Exemples de requêtes et schéma ProblemDetail documenté
- [x] docs/openapi/openapi.json et .yaml régénérés et à jour

**Réalisation :** branche `feature/asset-service` · PR [#19](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/19) · [`0cace74`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/0cace74), [`6956d33`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/6956d33)

</details>

<details><summary><b>US-059</b> — Consulter l'historique des affectations</summary>

_En tant que gestionnaire de parc, je veux voir l'historique des affectations d'un employé ou d'un équipement afin de savoir qui l'a utilisé._

**Épic :** EP-03 · **Sprint :** S3 · **Points :** 3 · **Responsable(s) :** Yessine Koubaa · **Grille :** C2

**Critères d’acceptation**

- [x] GET /api/v1/employees/{id}/assignments et GET /api/v1/equipments/{id}/assignments
- [x] Tri par date décroissante ; 404 si l'employé ou l'équipement n'existe pas
- [x] Tests et documentation OpenAPI

**Réalisation :** branche `feature/asset-service` · PR [#19](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/19) · [`0cace74`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/0cace74)

</details>

<details><summary><b>US-060</b> — Exposer en REST les garanties qui expirent bientôt</summary>

_En tant que gestionnaire de parc, je veux la liste des équipements dont la garantie expire bientôt afin de planifier leur renouvellement._

**Épic :** EP-06 · **Sprint :** S4 · **Points :** 3 · **Responsable(s) :** Ibrahim Ben Abdallah, Yessine Koubaa · **Grille :** C2

**Critères d’acceptation**

- [x] GET /api/v1/equipments/warranty-expiring?days=30 (validation : 1 à 365)
- [x] Appel SOAP ListExpiringWarranties, résultat enrichi avec les équipements
- [x] 503 explicite si le Warranty Service est indisponible ; test d'intégration
- [x] Répartition : Ibrahim → appel SOAP ListExpiringWarranties côté Asset · Yessine → endpoint REST, validation et tests

**Dépend de :** US-053

**Réalisation :** branche `feature/warranty-expiring-list` · PR [#127](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/127) · [`747d12e`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/747d12e)

</details>

<details><summary><b>US-061</b> — Tester la couche web de l'Asset Service (@WebMvcTest)</summary>

_En tant qu'équipe, je veux des tests rapides des contrôleurs afin de garantir les codes HTTP et le format des erreurs._

**Épic :** EP-08 · **Sprint :** S3 · **Points :** 3 · **Responsable(s) :** Yessine Koubaa · **Grille :** C7

**Critères d’acceptation**

- [x] @WebMvcTest pour chaque contrôleur, services simulés
- [x] Codes HTTP, validation des entrées et Problem Details vérifiés

**Réalisation :** branche `feature/asset-service` · PR [#20](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/20) · [`6013b28`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/6013b28)

</details>

<details><summary><b>US-062</b> — Supervision des services avec Prometheus et Grafana</summary>

_En tant qu'exploitant, je veux suivre l'état et les métriques de tous les services sur un tableau de bord afin de repérer une panne en un coup d'œil._

**Épic :** EP-09 · **Sprint :** S4 · **Points :** 7 · **Responsable(s) :** Mohamed Triki · **Grille :** C6

**Critères d’acceptation**

- [x] Endpoint /actuator/prometheus exposé par les 4 services (Micrometer)
- [x] Prometheus et Grafana ajoutés au docker-compose (réseau dédié, volumes, healthchecks)
- [x] Tableau de bord provisionné : requêtes, erreurs, latence, état des circuit breakers
- [x] Démontré pendant la panne simulée (circuit OPEN visible)

**Réalisation :** branche `feature/monitoring` · PR [#18](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/18) · [`ca8e1b0`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/ca8e1b0), [`50ab360`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/50ab360), [`68d1af0`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/68d1af0)

</details>

<details><summary><b>US-063</b> — Guide d'utilisation de l'API REST pour le front-end</summary>

_En tant que développeur front-end, je veux un guide de l'API afin de l'intégrer sans lire le code._

**Épic :** EP-10 · **Sprint :** S5 · **Points :** 2 · **Responsable(s) :** Yessine Koubaa · **Grille :** C2, C8

**Critères d’acceptation**

- [x] Conventions : URI, verbes, codes HTTP, format Problem Details, versionnement /api/v1
- [x] Exemples curl des scénarios principaux (via la Gateway)
- [x] Intégré au README et relu par un autre membre

**Réalisation :** branche `feature/asset-service` · PR [#20](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/20) · [`41a095f`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/41a095f)

</details>

<details><summary><b>US-064</b> — Front-end web React pour la démonstration</summary>

_En tant qu'utilisateur du parc, je veux une interface web afin de gérer équipements, employés, affectations et maintenances sans passer par curl ni grpcurl._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 8 · **Responsable(s) :** Mohamed Triki · **Grille :** C8

**Critères d’acceptation**

- [x] React + Vite + TypeScript dans frontend/, n'appelle que la Gateway
- [x] Les 5 scénarios de démo du prompt sont réalisables depuis l'interface (affectation, conflit 412, panne, suivi SSE, repli de garantie)
- [x] ETag / If-Match respecté, erreurs Problem Details affichées clairement
- [x] npm run build, npm run lint et npm test passent ; README du front

**Réalisation :** branche `feature/frontend` · PR [#22](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/22) · [`cc965c2`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/cc965c2), [`d5820ac`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/d5820ac)

</details>

<details><summary><b>US-065</b> — Comptes employé et service IT : authentification Keycloak avec rôles</summary>

_En tant qu'utilisateur, je veux me connecter avec un compte employé ou service IT afin de n'accéder qu'aux fonctions et aux données de mon rôle._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 8 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS

**Critères d’acceptation**

- [x] Keycloak dans docker-compose avec un realm AssetPilot importé au démarrage
- [x] Rôles EMPLOYEE, IT_AGENT et ADMIN, avec des comptes de démonstration
- [x] La Gateway valide le jeton JWT et transmet l’identité et les rôles aux services
- [x] Le frontend se connecte via OIDC et adapte les menus au rôle
- [x] Sans jeton : 401 ; rôle insuffisant : 403 (Problem Details)

**Réalisation :** branche `feature/keycloak-auth` · PR [#26](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/26) · [`859687a`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/859687a), [`11be3a6`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/11be3a6), [`b7ad07a`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/b7ad07a)

</details>

<details><summary><b>US-066</b> — Nouveau microservice notification-service (gRPC)</summary>

_En tant que plateforme AssetPilot, je veux un service dédié aux notifications afin de centraliser leur stockage et leur diffusion en temps réel._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 8 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS

**Critères d’acceptation**

- [x] Contrat notification.proto : ListNotifications, MarkAsRead, StreamNotifications (streaming serveur)
- [x] Base PostgreSQL dédiée, Dockerfile multi-stage, healthcheck et Actuator
- [x] Service ajouté à docker-compose, aux scripts start/stop et à la supervision Prometheus
- [x] Tests unitaires et d’intégration (Testcontainers)

**Réalisation :** branche `feature/notification-service` · PR [#24](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/24) · [`401f9a7`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/401f9a7), [`df25e95`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/df25e95)

</details>

<details><summary><b>US-067</b> — Diffuser les événements métier via RabbitMQ (exchange assetpilot.events)</summary>

_En tant qu'employé ou agent IT, je veux être notifié des événements qui me concernent afin de suivre mes équipements et mes tickets sans actualiser la page._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 5 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS

**Critères d’acceptation**

- [x] Exchange topic assetpilot.events avec les routing keys maintenance.request.created, maintenance.intervention.scheduled, .status-changed, .completed, .cancelled, asset.equipment.assigned et .returned (contrat : docs/events/README.md)
- [x] notification-service consomme les événements et crée les notifications des bons destinataires
- [x] File d’erreurs (dead-letter queue), messages idempotents (identifiant d’événement) et nouvelles tentatives
- [x] Si notification-service est arrêté, les événements restent dans RabbitMQ et sont livrés au redémarrage

**Dépend de :** US-042, US-066

**Réalisation :** branche `feature/notification-service` · PR [#24](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/24) · [`824fac5`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/824fac5), [`33ab72e`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/33ab72e)

</details>

<details><summary><b>US-068</b> — Notifications en temps réel dans le frontend</summary>

_En tant qu'utilisateur connecté, je veux voir mes notifications en temps réel afin de réagir rapidement._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 5 · **Responsable(s) :** Mohamed Triki, Ibrahim Ben Abdallah · **Grille :** BONUS

**Critères d’acceptation**

- [x] Le flux gRPC StreamNotifications est relayé vers le navigateur en SSE via la Gateway
- [x] Cloche avec compteur de non-lus, liste des notifications et action « marquer comme lu »
- [x] Reconnexion automatique du flux après une coupure

**Dépend de :** US-065, US-067

**Réalisation :** branche `feature/notifications-frontend` · PR [#27](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/27), [#31](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/31) · [`643c392`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/643c392), [`7869397`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/7869397), [`32d39e6`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/32d39e6)

</details>

<details><summary><b>US-069</b> — Messagerie employé ↔ service IT attachée aux interventions</summary>

_En tant qu'employé, je veux échanger avec le service IT dans le fil de mon intervention afin de suivre et préciser ma demande._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 8 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS

**Critères d’acceptation**

- [x] RPC SendMessage et ListMessages par intervention dans notification-service
- [x] Seuls le demandeur et les agents IT peuvent lire et écrire dans le fil
- [x] Chaque nouveau message notifie l’autre partie en temps réel
- [x] Fil de discussion visible sur la page détail de l’intervention

**Dépend de :** US-065, US-066

**Réalisation :** branche `feature/messaging` · PR [#33](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/33) · [`cb7943f`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/cb7943f)

</details>

<details><summary><b>US-070</b> — Portail employé : mes équipements, déclarer une panne, mes tickets</summary>

_En tant qu'employé, je veux un espace personnel afin de voir mes équipements, déclarer une panne et suivre mes tickets._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 5 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS

**Critères d’acceptation**

- [x] Page « Mes équipements » limitée aux affectations de l’employé connecté
- [x] Déclaration de panne depuis un équipement : intervention créée et service IT notifié
- [x] Page « Mes tickets » avec statut et accès au fil de messages

**Dépend de :** US-065

**Réalisation :** branche `feature/employee-portal` · PR [#134](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/134)

</details>

<details><summary><b>US-071</b> — Escalade automatique des tickets non pris en charge</summary>

_En tant que responsable IT, je veux être alerté quand un ticket n'est pas pris en charge à temps afin de respecter les délais de service._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 3 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS

**Critères d’acceptation**

- [x] Délai configurable ; message différé RabbitMQ (TTL + dead-letter exchange)
- [x] Notification d’escalade envoyée aux agents IT et à l’administrateur
- [x] Aucune escalade si le ticket a changé de statut entre-temps

**Dépend de :** US-067

**Réalisation :** branche `feature/ticket-escalation` · PR [#133](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/133)

</details>

<details><summary><b>US-072</b> — Alerte d’expiration de garantie et notifications par email</summary>

_En tant qu'agent IT, je veux être prévenu avant l'expiration d'une garantie afin de la renouveler à temps._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 3 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS

**Critères d’acceptation**

- [x] Tâche planifiée qui utilise ListExpiringWarranties et publie warranty.expiring
- [x] Envoi d’email en plus de la notification dans l’application ; MailHog dans docker-compose pour la démo
- [x] Préférences de notification par utilisateur (application, email)

**Dépend de :** US-067

**Réalisation :** branche `feature/warranty-expiry-alerts` · PR [#132](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/132), [#135](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/135)

</details>

<details><summary><b>US-073</b> — Supervision de RabbitMQ et démonstration de résilience des notifications</summary>

_En tant qu'équipe, je veux superviser la messagerie et démontrer sa résilience afin de la présenter en soutenance._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 3 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS

**Critères d’acceptation**

- [x] Métriques RabbitMQ (plugin Prometheus) et tableau Grafana des files
- [x] Identifiant de corrélation transmis dans les en-têtes des messages
- [x] Script de démo : arrêt de notification-service, accumulation des messages, livraison au redémarrage

**Dépend de :** US-067

**Réalisation :** branche `feature/rabbitmq-monitoring` · PR [#130](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/130)

</details>

<details><summary><b>US-074</b> — Recommander des équipements disponibles lors d'une affectation</summary>

_En tant qu'agent IT, je veux des suggestions d'équipements disponibles du bon type afin d'affecter plus vite._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 3 · **Responsable(s) :** Yessine Koubaa

**Critères d’acceptation**

- [x] GET /api/v1/equipments/recommendations?type&limit (limite 1..50)
- [x] Suggestions affichées dans la boîte d'affectation du front-end
- [x] Tests unitaires et WebMvc

**Réalisation :** branche `feature/asset-service` · PR [#25](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/25) · [`683388e`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/683388e)

</details>

<details><summary><b>US-075</b> — Outbox transactionnelle pour les événements RabbitMQ</summary>

_En tant qu'équipe, nous voulons enregistrer chaque événement dans la même transaction que la donnée afin de ne perdre aucun événement quand RabbitMQ est indisponible._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 5 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS, C6

**Critères d’acceptation**

- [x] Table outbox (Flyway) écrite dans la transaction métier (Asset et Maintenance)
- [x] Relais planifié qui publie puis marque l'événement comme envoyé, avec reprise après une panne RabbitMQ
- [x] Test d'intégration : RabbitMQ arrêté puis relancé, aucun événement perdu

**Dépend de :** US-066

**Réalisation :** branche `feature/transactional-outbox` · PR [#30](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/30) · [`5592bdc`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/5592bdc)

</details>

<details><summary><b>BUG-002</b> — La Gateway coupe à 1 s et masque les SOAP Faults (panne en cascade)</summary>

_En tant qu'utilisateur, je veux que la panne d'un service ne bloque pas toute l'API et que les erreurs métier SOAP me parviennent._

**Épic :** EP-07 · **Sprint :** S5 · **Points :** 3 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine · **Grille :** C6

**Critères d’acceptation**

- [x] Pendant une panne du Warranty Service, les déclarations via la Gateway sont acceptées (201, garantie UNKNOWN)
- [x] Le circuit assetService de la Gateway ne s'ouvre pas à cause du repli de l'Asset Service
- [x] Un SOAP Fault WARRANTY_NOT_FOUND traverse la Gateway tel quel (HTTP 500)
- [x] Tests GatewayTimeoutTest et GatewaySoapFaultTest

**Réalisation :** PR [#146](https://github.com/MohamedTrikii/AssetPilot_SOA/pull/146) · [`df43b87`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/df43b87), [`39bddbe`](https://github.com/MohamedTrikii/AssetPilot_SOA/commit/39bddbe)

</details>

<details><summary><b>US-076</b> — Nouveau microservice audit-service : journal d'audit infalsifiable (Event Sourcing)</summary>

_En tant que responsable IT, je veux un journal immuable de tous les événements métier (qui a fait quoi, quand) afin de tracer chaque action sur le parc et de prouver qu'aucune trace n'a été modifiée._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 8 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS, C3, C4, C6

**Critères d’acceptation**

- [x] Consommateur RabbitMQ lié à assetpilot.events avec la clé # (tous les événements), idempotent sur l'eventId
- [x] Event Store PostgreSQL append-only (Flyway) : aucun UPDATE ni DELETE, contrôlé par un trigger
- [x] Chaîne de hachage : chaque entrée stocke le SHA-256 de l'entrée précédente ; VerifyChain détecte toute falsification
- [x] gRPC (audit.proto) : QueryAuditTrail (unaire) et ReplayEvents(from) en server streaming
- [x] SOAP (audit.xsd + WSDL) : ExportAuditTrail(période) pour un auditeur externe, réponse signée WS-Security (XML Signature)
- [x] Conteneur Docker, base dédiée, health check, traces Jaeger et métriques Prometheus
- [x] Tests : Testcontainers (PostgreSQL + RabbitMQ), test de falsification détectée, test du replay

**Dépend de :** US-067, US-075

**Réalisation :** branche `feature/US-076-audit-service`

</details>

<details><summary><b>US-077</b> — Nouveau microservice reporting-service : tableau de bord GraphQL alimenté par CQRS</summary>

_En tant que responsable IT, je veux un tableau de bord qui agrège les indicateurs du parc en une seule requête afin de piloter les pannes, les garanties et les licences sans multiplier les appels._

**Épic :** EP-11 · **Sprint :** S5 · **Points :** 8 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS, C1, C2, C6

**Critères d’acceptation**

- [x] Projections CQRS (read models) : stats par équipement, KPI d'intervention (temps moyen, pannes), garanties qui expirent, usage des licences
- [x] Projections mises à jour en continu depuis RabbitMQ et reconstruites par replay via gRPC (Audit.ReplayEvents)
- [x] API GraphQL /graphql (schéma reporting.graphqls) : le client choisit les champs ; DataLoader contre le problème N+1
- [x] Démo : vider les read models puis reconstruire le tableau de bord à l'identique
- [x] Route /graphql exposée par la Gateway, protégée par JWT (rôle IT)
- [x] Page Tableau de bord dans le front React
- [x] Tests : projections (unitaires), requêtes GraphQL (GraphQlTester), rebuild (Testcontainers)

**Dépend de :** US-076

**Réalisation :** branche `feature/US-077-reporting-service`

</details>

<details><summary><b>US-078</b> — Nouveau microservice license-service : gestion des licences logicielles (REST HATEOAS, gRPC, SOAP)</summary>

_En tant que service IT, je veux gérer les licences logicielles (produits, sièges, affectations, échéances) afin de savoir qui utilise quoi et de libérer automatiquement les sièges quand un équipement est retiré._

**Épic :** EP-11 · **Sprint :** S6 · **Points :** 8 · **Responsable(s) :** Mohamed Triki · **Grille :** BONUS, C2, C3, C4

**Critères d’acceptation**

- [ ] REST /api/v1/licenses (OpenAPI) avec HATEOAS niveau 3 : liens affecter / libérer / renouveler selon l'état (DISPONIBLE, AFFECTÉE, EXPIRÉE)
- [ ] gRPC (license.proto) pour Asset : CheckSeats et ReleaseLicensesForEmployee
- [ ] Client SOAP vers un éditeur logiciel externe simulé : ActivateLicense (contrat WSDL/XSD)
- [ ] Événements license.assigned, license.released, license.expiring publiés via l'outbox
- [ ] Saga chorégraphiée : asset.retired consommé, sièges libérés, license.released publié (compensation en cas d'échec)
- [ ] Conteneur Docker, base dédiée, route Gateway, traces et métriques
- [ ] Tests : liens HATEOAS selon l'état, gRPC, saga de bout en bout (Testcontainers)

**Dépend de :** US-067

</details>

<details><summary><b>US-079</b> — Étiquette QR code pour chaque équipement</summary>

_En tant qu'agent IT, je veux imprimer une étiquette QR code pour chaque équipement afin qu'on puisse ouvrir sa fiche en le scannant._

**Épic :** EP-11 · **Sprint :** S6 · **Points :** 3 · **Responsable(s) :** Yessine Koubaa · **Grille :** BONUS

**Critères d’acceptation**

- [ ] GET /api/v1/equipments/{id}/qrcode renvoie une image PNG (contenu : l'URL de la fiche)
- [ ] Bouton « Imprimer l'étiquette » sur la fiche équipement
- [ ] Documenté dans OpenAPI, testé (WebMvc)

</details>

<details><summary><b>US-080</b> — Application mobile : scanner un équipement pour ouvrir sa fiche ou déclarer une panne</summary>

_En tant qu'employé ou technicien, je veux scanner le QR code d'un équipement avec mon téléphone afin de déclarer une panne ou ouvrir sa fiche sans rien taper._

**Épic :** EP-11 · **Sprint :** S6 · **Points :** 8 · **Responsable(s) :** Mohamed Triki, Yessine Koubaa · **Grille :** BONUS

**Critères d’acceptation**

- [ ] Application mobile (PWA ou React Native) branchée sur la même API Gateway
- [ ] Connexion Keycloak (OIDC + PKCE), mêmes rôles que le web
- [ ] Scan QR code / code-barres → fiche de l'équipement ; déclaration de panne en un geste
- [ ] Notifications en temps réel du suivi de l'intervention

**Dépend de :** US-079

</details>

<details><summary><b>US-081</b> — Déploiement Kubernetes : plusieurs instances et sondes de santé</summary>

_En tant qu'équipe d'exploitation, je veux déployer AssetPilot sur Kubernetes afin de lancer plusieurs instances de chaque service et de redémarrer automatiquement celles qui tombent._

**Épic :** EP-09 · **Sprint :** S6 · **Points :** 8 · **Responsable(s) :** Mohamed Triki, Omar Ezzeddine · **Grille :** BONUS

**Critères d’acceptation**

- [ ] Manifests (ou chart Helm) pour les 7 services, les bases, RabbitMQ et Keycloak
- [ ] Sondes liveness et readiness sur /actuator/health
- [ ] Au moins 2 réplicas des services sans état ; démonstration de la perte d'un pod sans coupure
- [ ] Guide de déploiement (minikube ou kind)

</details>

<details><summary><b>US-082</b> — Alertes Prometheus : prévenir l'équipe avant les utilisateurs</summary>

_En tant qu'équipe IT, je veux être alertée automatiquement quand un service tombe ou se dégrade afin d'intervenir avant que les utilisateurs ne s'en rendent compte._

**Épic :** EP-09 · **Sprint :** S6 · **Points :** 3 · **Responsable(s) :** Omar Ezzeddine · **Grille :** BONUS

**Critères d’acceptation**

- [ ] Règles d'alerte : service DOWN, circuit breaker ouvert, file de rejet RabbitMQ non vide, taux d'erreurs 5xx élevé
- [ ] Alertmanager dans Docker Compose, notification par email (MailHog)
- [ ] Démonstration : arrêter un service déclenche l'alerte, le redémarrer la résout

</details>

<details><summary><b>US-083</b> — Tests de contrat entre services (REST, SOAP, gRPC)</summary>

_En tant que développeur, je veux des tests de contrat entre services afin qu'une modification d'un contrat qui casse un consommateur soit détectée en CI._

**Épic :** EP-08 · **Sprint :** S6 · **Points :** 5 · **Responsable(s) :** Ibrahim Ben Abdallah · **Grille :** BONUS

**Critères d’acceptation**

- [ ] Contrats consommateur pour Asset → Warranty (SOAP), Asset → Maintenance et Notification (gRPC), front-end → Gateway (REST)
- [ ] Vérification côté fournisseur dans chaque build
- [ ] La CI échoue si un contrat est rompu

</details>

## Définition de « Terminé » (DoD)

- Code relu et intégré dans `develop` via Pull Request approuvée par au moins un autre membre.
- Tests du composant passants (`mvn test`) et critères d’acceptation satisfaits.
- Contrats (OpenAPI, .proto, XSD/WSDL) et documentation à jour.
