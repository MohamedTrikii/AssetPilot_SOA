# Contributions de chaque membre — AssetPilot

> Fichier **généré** depuis [../backlog.json](../backlog.json) par `node scripts/backlog/backlog.mjs render` — ne pas modifier à la main.
> Tableau résumé : [BILAN_EQUIPE.md](BILAN_EQUIPE.md). Une tâche partagée apparaît chez chacun de ses membres (« avec … »).

## Sommaire

- [Mohamed Triki](#mohamed) — Maintenance Service (gRPC)
- [Omar Ezzeddine](#omar) — API Gateway
- [Ibrahim Ben Abdallah](#ibrahim) — Warranty Service (SOAP)
- [Yessine Koubaa](#yessine) — Asset Service (REST)

<a id="mohamed"></a>

## Mohamed Triki

**Rôle :** Maintenance Service (gRPC) · GitHub @MohamedTrikii  
**En bref :** Maintenance gRPC (unaire, streaming, statuts, deadlines) · Resilience4j · PostgreSQL et Flyway · Prometheus et Grafana · RabbitMQ et Notification Service · Keycloak · front-end React · CI GitHub Actions · traçage Jaeger · outbox · messagerie  
**Travail minimum :** 30 / 31 tâches terminées · 69,8 / 73,8 points (part réelle, tâches partagées divisées)  
**Innovation :** 17 tâche(s) terminée(s) · 95,5 points, en plus du travail minimum

### Terminé — son service et le travail obligatoire

| ID | Tâche | Pts | Réalisée | Branche |
|---|---|---:|---|---|
| US-001 | Initialiser le dépôt GitHub | 2 | avec Omar, Ibrahim, Yessine | main |
| US-002 | Définir la stratégie de branches et les règles de Pull Request | 2 | avec Omar, Ibrahim, Yessine | docs/scrum-ceremonies |
| US-003 | Mettre en place le Product Backlog et le tableau GitHub Projects | 3 | seul | docs/product-backlog |
| US-004 | Définir l'architecture et les flux interservices | 3 | avec Omar, Ibrahim, Yessine | feature/services-integration |
| US-005 | Définir le contrat .proto versionné du Maintenance Service | 3 | seul | feature/maintenance-grpc |
| US-007 | Exporter et versionner la spécification OpenAPI | 2 | avec Yessine | feature/services-integration |
| US-012 | Paginer et filtrer les listes d'équipements | 3 | seul | feature/equipment-pagination |
| US-013 | Créer une demande de maintenance (RPC unaire) | 3 | seul | feature/maintenance-grpc |
| US-014 | Planifier une intervention et gérer son cycle de vie | 5 | seul | feature/maintenance-grpc |
| US-015 | Suivre les changements de statut en streaming | 5 | seul | feature/maintenance-grpc |
| US-016 | Gérer les codes de statut gRPC et les deadlines | 3 | seul | feature/maintenance-grpc |
| US-020 | Appeler le Warranty Service depuis le Asset Service (SOAP) | 5 | avec Yessine, Ibrahim | feature/services-integration |
| US-021 | Appeler le Maintenance Service depuis le Asset Service (gRPC) | 5 | avec Yessine | feature/services-integration |
| US-022 | Déclarer une panne de bout en bout | 5 | avec Yessine, Ibrahim | feature/services-integration |
| US-024 | Finaliser le routage, CORS et l'exposition de Swagger via la Gateway | 3 | avec Omar | feature/services-integration |
| US-025 | Écrire les tests unitaires de chaque service | 5 | avec Omar, Ibrahim, Yessine | feature/asset-service |
| US-026 | Écrire au moins un test d'intégration par style de service | 5 | avec Omar, Ibrahim, Yessine | feature/resilience4j |
| US-028 | Créer un Dockerfile multi-stage par service | 3 | avec Omar, Ibrahim, Yessine | feature/services-integration |
| US-029 | Orchestrer les services avec Docker Compose | 3 | avec Omar, Ibrahim, Yessine | feature/database-postgresql |
| US-030 | Configuration externalisée, services sans état et Actuator | 3 | avec Omar, Ibrahim, Yessine | feature/database-postgresql |
| US-031 | Résilience avec Resilience4j (timeout, retry avec backoff, circuit breaker et repli) | 8 | seul | feature/resilience4j |
| US-032 | Ajouter un identifiant de corrélation dans les logs | 3 | seul | feature/distributed-tracing |
| US-033 | Compléter le README | 3 | avec Omar, Ibrahim, Yessine | — |
| US-034 | Rédiger le rapport final (8 à 12 pages) | 8 | avec Omar, Ibrahim, Yessine | — |
| US-035 | Préparer la démonstration et la soutenance | 3 | avec Omar, Ibrahim, Yessine | — |
| US-036 | Migrer les bases H2 vers PostgreSQL (une base par service) | 5 | seul | feature/database-postgresql |
| BUG-001 | Les garanties du Warranty Service sont perdues à chaque redémarrage Docker | 1 | avec Ibrahim | feature/database-postgresql |
| US-038 | Tester les routes de la Gateway | 3 | avec Omar | feature/api-gateway |
| US-062 | Supervision des services avec Prometheus et Grafana | 7 | seul | feature/monitoring |
| BUG-002 | La Gateway coupe à 1 s et masque les SOAP Faults (panne en cascade) | 3 | avec Omar | — |

### Terminé — innovation (en plus du travail minimum)

| ID | Tâche | Pts | Réalisée | Branche |
|---|---|---:|---|---|
| US-039 | Pipeline CI GitHub Actions (build + tests Maven de chaque service) | 3 | seul | feature/ci-pipeline |
| US-040 | Sécuriser la Gateway avec JWT | 5 | seul | feature/keycloak-auth |
| US-042 | Publier un événement « intervention terminée » via RabbitMQ | 8 | seul | feature/notification-service |
| US-043 | Traçage distribué (Micrometer Tracing + OpenTelemetry) | 5 | seul | feature/distributed-tracing |
| US-064 | Front-end web React pour la démonstration | 8 | seul | feature/frontend |
| US-065 | Comptes employé et service IT : authentification Keycloak avec rôles | 8 | seul | feature/keycloak-auth |
| US-066 | Nouveau microservice notification-service (gRPC) | 8 | seul | feature/notification-service |
| US-067 | Diffuser les événements métier via RabbitMQ (exchange assetpilot.events) | 5 | seul | feature/notification-service |
| US-068 | Notifications en temps réel dans le frontend | 5 | avec Ibrahim | feature/notifications-frontend |
| US-069 | Messagerie employé ↔ service IT attachée aux interventions | 8 | seul | feature/messaging |
| US-070 | Portail employé : mes équipements, déclarer une panne, mes tickets | 5 | seul | feature/employee-portal |
| US-071 | Escalade automatique des tickets non pris en charge | 3 | seul | feature/ticket-escalation |
| US-072 | Alerte d’expiration de garantie et notifications par email | 3 | seul | feature/warranty-expiry-alerts |
| US-073 | Supervision de RabbitMQ et démonstration de résilience des notifications | 3 | seul | feature/rabbitmq-monitoring |
| US-075 | Outbox transactionnelle pour les événements RabbitMQ | 5 | seul | feature/transactional-outbox |
| US-076 | Nouveau microservice audit-service : journal d'audit infalsifiable (Event Sourcing) | 8 | seul | feature/US-076-audit-service |
| US-077 | Nouveau microservice reporting-service : tableau de bord GraphQL alimenté par CQRS | 8 | seul | feature/US-077-reporting-service |

### Reste à faire

| ID | Tâche | Priorité | Statut | Avec |
|---|---|---|---|---|
| US-078 | Nouveau microservice license-service : gestion des licences logicielles (REST HATEOAS, gRPC, SOAP) | Could have | 🔵 À faire | — |
| US-080 | Application mobile : scanner un équipement pour ouvrir sa fiche ou déclarer une panne | Could have | 🔵 À faire | Yessine |
| US-081 | Déploiement Kubernetes : plusieurs instances et sondes de santé | Could have | 🔵 À faire | Omar |

<a id="omar"></a>

## Omar Ezzeddine

**Rôle :** API Gateway · GitHub @oyr1234  
**En bref :** API Gateway : routage, CORS, Swagger · circuit breaker et repli 503 · erreurs Problem Details · journal des requêtes  
**Travail minimum :** 22 / 24 tâches terminées · 36,5 / 43,5 points (part réelle, tâches partagées divisées)  
**Innovation :** 0 tâche(s) terminée(s) · 0 points, en plus du travail minimum

### Terminé — son service et le travail obligatoire

| ID | Tâche | Pts | Réalisée | Branche |
|---|---|---:|---|---|
| US-001 | Initialiser le dépôt GitHub | 2 | avec Mohamed, Ibrahim, Yessine | main |
| US-002 | Définir la stratégie de branches et les règles de Pull Request | 2 | avec Mohamed, Ibrahim, Yessine | docs/scrum-ceremonies |
| US-004 | Définir l'architecture et les flux interservices | 3 | avec Mohamed, Ibrahim, Yessine | feature/services-integration |
| US-023 | Initialiser Spring Cloud Gateway et les premières routes | 3 | seul | feature/api-gateway |
| US-024 | Finaliser le routage, CORS et l'exposition de Swagger via la Gateway | 3 | avec Mohamed | feature/services-integration |
| US-025 | Écrire les tests unitaires de chaque service | 5 | avec Mohamed, Ibrahim, Yessine | feature/asset-service |
| US-026 | Écrire au moins un test d'intégration par style de service | 5 | avec Mohamed, Ibrahim, Yessine | feature/resilience4j |
| US-027 | Fournir une collection Postman et des scripts curl / grpcurl | 2 | avec Ibrahim | feature/warranty-soap |
| US-028 | Créer un Dockerfile multi-stage par service | 3 | avec Mohamed, Ibrahim, Yessine | feature/services-integration |
| US-029 | Orchestrer les services avec Docker Compose | 3 | avec Mohamed, Ibrahim, Yessine | feature/database-postgresql |
| US-030 | Configuration externalisée, services sans état et Actuator | 3 | avec Mohamed, Ibrahim, Yessine | feature/database-postgresql |
| US-033 | Compléter le README | 3 | avec Mohamed, Ibrahim, Yessine | — |
| US-034 | Rédiger le rapport final (8 à 12 pages) | 8 | avec Mohamed, Ibrahim, Yessine | — |
| US-035 | Préparer la démonstration et la soutenance | 3 | avec Mohamed, Ibrahim, Yessine | — |
| US-038 | Tester les routes de la Gateway | 3 | avec Mohamed | feature/api-gateway |
| US-044 | Alléger les images Docker des services | 3 | seul | feature/US-044-049-docker-hardening |
| US-046 | Résilience au niveau de la Gateway (timeouts et circuit breaker avec repli) | 5 | seul | feature/api-gateway |
| US-047 | Réponses d'erreur homogènes de la Gateway | 3 | seul | feature/api-gateway |
| US-048 | Journaliser les requêtes traversant la Gateway | 2 | seul | feature/api-gateway |
| US-049 | Durcir le docker-compose.yml | 3 | seul | feature/US-044-049-docker-hardening |
| US-051 | Tester le lancement sur une machine neuve et écrire le guide de dépannage | 2 | seul | docs/US-051-depannage |
| BUG-002 | La Gateway coupe à 1 s et masque les SOAP Faults (panne en cascade) | 3 | avec Mohamed | — |

### Reste à faire

| ID | Tâche | Priorité | Statut | Avec |
|---|---|---|---|---|
| US-081 | Déploiement Kubernetes : plusieurs instances et sondes de santé | Could have | 🔵 À faire | Mohamed |
| US-082 | Alertes Prometheus : prévenir l'équipe avant les utilisateurs | Should have | 🔵 À faire | — |

<a id="ibrahim"></a>

## Ibrahim Ben Abdallah

**Rôle :** Warranty Service (SOAP) · GitHub @Ibrahim5501  
**En bref :** Warranty SOAP : XSD, WSDL, SOAP Fault · RegisterWarranty, ListExpiringWarranties · intercepteurs SOAP · garantie à la création · contrats regroupés (docs/contracts) · Newman · Testcontainers PostgreSQL · démo de panne  
**Travail minimum :** 28 / 29 tâches terminées · 52,3 / 57,3 points (part réelle, tâches partagées divisées)  
**Innovation :** 2 tâche(s) terminée(s) · 7,5 points, en plus du travail minimum

### Terminé — son service et le travail obligatoire

| ID | Tâche | Pts | Réalisée | Branche |
|---|---|---:|---|---|
| US-001 | Initialiser le dépôt GitHub | 2 | avec Mohamed, Omar, Yessine | main |
| US-002 | Définir la stratégie de branches et les règles de Pull Request | 2 | avec Mohamed, Omar, Yessine | docs/scrum-ceremonies |
| US-004 | Définir l'architecture et les flux interservices | 3 | avec Mohamed, Omar, Yessine | feature/services-integration |
| US-006 | Définir le contrat XSD contract-first du Warranty Service | 3 | seul | feature/warranty-soap |
| US-017 | Vérifier la couverture d'une garantie (CheckWarranty) | 3 | seul | feature/warranty-soap |
| US-018 | Consulter les détails d'une garantie (GetWarrantyDetails) | 3 | seul | feature/warranty-soap |
| US-019 | Renvoyer des SOAP Faults métier | 3 | seul | feature/warranty-soap |
| US-020 | Appeler le Warranty Service depuis le Asset Service (SOAP) | 5 | avec Yessine, Mohamed | feature/services-integration |
| US-022 | Déclarer une panne de bout en bout | 5 | avec Yessine, Mohamed | feature/services-integration |
| US-025 | Écrire les tests unitaires de chaque service | 5 | avec Mohamed, Omar, Yessine | feature/asset-service |
| US-026 | Écrire au moins un test d'intégration par style de service | 5 | avec Omar, Mohamed, Yessine | feature/resilience4j |
| US-027 | Fournir une collection Postman et des scripts curl / grpcurl | 2 | avec Omar | feature/warranty-soap |
| US-028 | Créer un Dockerfile multi-stage par service | 3 | avec Mohamed, Omar, Yessine | feature/services-integration |
| US-029 | Orchestrer les services avec Docker Compose | 3 | avec Mohamed, Omar, Yessine | feature/database-postgresql |
| US-030 | Configuration externalisée, services sans état et Actuator | 3 | avec Mohamed, Omar, Yessine | feature/database-postgresql |
| US-033 | Compléter le README | 3 | avec Mohamed, Omar, Yessine | — |
| US-034 | Rédiger le rapport final (8 à 12 pages) | 8 | avec Mohamed, Omar, Yessine | — |
| US-035 | Préparer la démonstration et la soutenance | 3 | avec Mohamed, Omar, Yessine | — |
| BUG-001 | Les garanties du Warranty Service sont perdues à chaque redémarrage Docker | 1 | avec Mohamed | feature/database-postgresql |
| US-037 | Regrouper les contrats dans docs/contracts (OpenAPI, .proto, XSD, WSDL) | 2 | seul | docs/us-037-contracts |
| US-045 | Script de démonstration de la panne du Warranty Service | 1 | seul | feature/demo-resilience |
| US-050 | Exécuter automatiquement la collection Postman (Newman) | 3 | seul | feature/newman |
| US-052 | Enregistrer une garantie (opération SOAP RegisterWarranty) | 5 | seul | feature/warranty-soap |
| US-053 | Lister les garanties qui expirent bientôt (opération SOAP ListExpiringWarranties) | 3 | seul | feature/warranty-soap |
| US-054 | Valider et journaliser les messages SOAP (intercepteurs) | 3 | seul | feature/warranty-soap |
| US-055 | Enregistrer la garantie à la création d'un équipement (Asset → Warranty RegisterWarranty) | 5 | seul | feature/asset-register-warranty |
| US-056 | Schéma d'architecture final | 2 | seul | — |
| US-060 | Exposer en REST les garanties qui expirent bientôt | 3 | avec Yessine | feature/warranty-expiring-list |

### Terminé — innovation (en plus du travail minimum)

| ID | Tâche | Pts | Réalisée | Branche |
|---|---|---:|---|---|
| US-041 | Tests d'intégration avec Testcontainers (PostgreSQL) | 5 | seul | feature/us-041-postgresql-testcontainers |
| US-068 | Notifications en temps réel dans le frontend | 5 | avec Mohamed | feature/notifications-frontend |

### Reste à faire

| ID | Tâche | Priorité | Statut | Avec |
|---|---|---|---|---|
| US-083 | Tests de contrat entre services (REST, SOAP, gRPC) | Should have | 🔵 À faire | — |

<a id="yessine"></a>

## Yessine Koubaa

**Rôle :** Asset Service (REST) · GitHub @yesinekoubaa  
**En bref :** Asset REST : équipements, employés, affectations · OpenAPI · verrouillage optimiste et ETag · historique des affectations · tests WebMvc · guide API front-end · recommandations  
**Travail minimum :** 25 / 25 tâches terminées · 50,3 / 50,3 points (part réelle, tâches partagées divisées)  
**Innovation :** 1 tâche(s) terminée(s) · 3 points, en plus du travail minimum

### Terminé — son service et le travail obligatoire

| ID | Tâche | Pts | Réalisée | Branche |
|---|---|---:|---|---|
| US-001 | Initialiser le dépôt GitHub | 2 | avec Mohamed, Omar, Ibrahim | main |
| US-002 | Définir la stratégie de branches et les règles de Pull Request | 2 | avec Mohamed, Omar, Ibrahim | docs/scrum-ceremonies |
| US-004 | Définir l'architecture et les flux interservices | 3 | avec Mohamed, Omar, Ibrahim | feature/services-integration |
| US-007 | Exporter et versionner la spécification OpenAPI | 2 | avec Mohamed | feature/services-integration |
| US-008 | Gérer les équipements (CRUD Equipment) | 5 | seul | feature/asset-service |
| US-009 | Gérer les employés (CRUD Employee) | 3 | seul | feature/asset-service |
| US-010 | Affecter et restituer un équipement (Assignment) | 5 | seul | feature/asset-service |
| US-011 | Valider les entrées et centraliser la gestion des erreurs | 3 | seul | feature/asset-service |
| US-020 | Appeler le Warranty Service depuis le Asset Service (SOAP) | 5 | avec Ibrahim, Mohamed | feature/services-integration |
| US-021 | Appeler le Maintenance Service depuis le Asset Service (gRPC) | 5 | avec Mohamed | feature/services-integration |
| US-022 | Déclarer une panne de bout en bout | 5 | avec Mohamed, Ibrahim | feature/services-integration |
| US-025 | Écrire les tests unitaires de chaque service | 5 | avec Mohamed, Omar, Ibrahim | feature/asset-service |
| US-026 | Écrire au moins un test d'intégration par style de service | 5 | avec Omar, Mohamed, Ibrahim | feature/resilience4j |
| US-028 | Créer un Dockerfile multi-stage par service | 3 | avec Mohamed, Omar, Ibrahim | feature/services-integration |
| US-029 | Orchestrer les services avec Docker Compose | 3 | avec Mohamed, Omar, Ibrahim | feature/database-postgresql |
| US-030 | Configuration externalisée, services sans état et Actuator | 3 | avec Mohamed, Omar, Ibrahim | feature/database-postgresql |
| US-033 | Compléter le README | 3 | avec Mohamed, Omar, Ibrahim | — |
| US-034 | Rédiger le rapport final (8 à 12 pages) | 8 | avec Mohamed, Omar, Ibrahim | — |
| US-035 | Préparer la démonstration et la soutenance | 3 | avec Mohamed, Omar, Ibrahim | — |
| US-057 | Gérer les modifications concurrentes (verrouillage optimiste et ETag) | 5 | seul | feature/asset-service |
| US-058 | Compléter la documentation OpenAPI | 3 | seul | feature/asset-service |
| US-059 | Consulter l'historique des affectations | 3 | seul | feature/asset-service |
| US-060 | Exposer en REST les garanties qui expirent bientôt | 3 | avec Ibrahim | feature/warranty-expiring-list |
| US-061 | Tester la couche web de l'Asset Service (@WebMvcTest) | 3 | seul | feature/asset-service |
| US-063 | Guide d'utilisation de l'API REST pour le front-end | 2 | seul | feature/asset-service |

### Terminé — innovation (en plus du travail minimum)

| ID | Tâche | Pts | Réalisée | Branche |
|---|---|---:|---|---|
| US-074 | Recommander des équipements disponibles lors d'une affectation | 3 | seul | feature/asset-service |

### Reste à faire

| ID | Tâche | Priorité | Statut | Avec |
|---|---|---|---|---|
| US-079 | Étiquette QR code pour chaque équipement | Should have | 🔵 À faire | — |
| US-080 | Application mobile : scanner un équipement pour ouvrir sa fiche ou déclarer une panne | Could have | 🔵 À faire | Mohamed |
