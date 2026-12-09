<style>img{max-height:120mm;max-width:100%;border:1px solid #ddd} p:has(> img){page-break-inside:avoid;break-after:avoid;margin-bottom:2pt} h2{break-after:avoid;page-break-after:avoid}</style>

# AssetPilot — Démonstration en captures

Support visuel de la soutenance : chaque service, chaque protocole et chaque outil, avec les opérations réellement effectuées sur la stack Docker (9 décembre 2026). Les captures suivent l'ordre du [guide de soutenance](SOUTENANCE.md) ; elles servent aussi de **plan B** si la démonstration en direct échoue.

| Partie | Service / technologie | Captures |
|---|---|---|
| 1 | Connexion : Keycloak (OAuth2 / OIDC, JWT) | 1 à 2 |
| 2 | Asset Service — REST + OpenAPI | 3 à 6, 15 à 16, 21, 31 |
| 3 | Warranty Service — SOAP (XSD / WSDL) | 7 à 8, 23 à 25 |
| 4 | Maintenance Service — gRPC (unaire + streaming) | 9 à 13, 26 à 27 |
| 5 | Notification Service — gRPC + RabbitMQ, emails | 14, 17, 28, 41 |
| 6 | Audit (Event Sourcing, SOAP signé) et Reporting (CQRS, GraphQL) | 29, 30, 32 |
| 7 | Messagerie asynchrone — RabbitMQ | 33 à 34 |
| 8 | Sécurité — Gateway + Keycloak | 18 à 19, 22, 35 à 36 |
| 9 | Supervision — Grafana, Prometheus, Jaeger | 37 à 40 |

---

## 1. Connexion — Keycloak (OAuth2 / OpenID Connect)

![Écran de connexion du front-end](captures/01-front-connexion.png)
*Capture 1 — Le front-end React affiche l'écran de connexion et les comptes de démonstration (un employé, quatre administrateurs).*

![Formulaire Keycloak](captures/02-keycloak-login.png)
*Capture 2 — « Se connecter » redirige vers Keycloak (realm `assetpilot`). Le front-end reçoit un jeton JWT et l'envoie à la Gateway dans chaque appel (`Authorization: Bearer`).*

## 2. Asset Service — REST + OpenAPI

![Tableau de bord](captures/03-front-tableau-de-bord.png)
*Capture 3 — Tableau de bord de l'administrateur : compteurs par statut, affectations en cours et interventions suivies.*

![Inventaire](captures/04-front-equipements.png)
*Capture 4 — Inventaire (`GET /api/v1/equipments`) : recherche, filtres par statut et par type, tri, pagination.*

![Création d'un équipement](captures/05-front-creation-equipement.png)
*Capture 5 — Opération : création d'un équipement (`POST /api/v1/equipments`). Le formulaire est validé côté client puis par le service (`@Valid`).*

![Équipement créé](captures/06-front-equipement-cree.png)
*Capture 6 — Résultat : 201 Created, l'équipement `AST-DEMO-8179` est « Disponible ». Sa version (ETag) protège contre les modifications concurrentes.*

![Affectations](captures/15-front-affectations.png)
*Capture 15 — Affectations : historique des équipements confiés aux employés, restitution en un clic.*

![Nouvelle affectation](captures/16-front-nouvelle-affectation.png)
*Capture 16 — Opération : affecter un équipement disponible à un employé.*

![Appels REST en ligne de commande](captures/21-terminal-rest.png)
*Capture 21 — Le même service en ligne de commande, via la Gateway : 200 avec le JSON de l'équipement ; 404 au format **Problem Details** (RFC 7807) pour un identifiant inconnu.*

![Swagger UI](captures/31-swagger-openapi.png)
*Capture 31 — Documentation **OpenAPI** générée (springdoc), servie par la Gateway : chaque route est testable depuis le navigateur.*

## 3. Warranty Service — SOAP contract-first

![Garantie lue en SOAP](captures/07-front-garantie-soap.png)
*Capture 7 — Onglet Garantie d'un équipement : l'Asset Service interroge le Warranty Service en SOAP (`CheckWarranty`) ; garantie `Active` jusqu'au 7 août 2029.*

![Garanties qui expirent](captures/08-front-garanties-expirantes.png)
*Capture 8 — Garanties expirées et bientôt expirées (`ListExpiringWarranties`), avec renouvellement (`RenewWarranty`).*

![Contrat WSDL](captures/23-terminal-soap-wsdl.png)
*Capture 23 — Le contrat **WSDL** publié via la Gateway : les opérations du `WarrantyPort`. Il est généré à partir du XSD écrit avant le code.*

![CheckWarranty](captures/24-terminal-soap-checkwarranty.png)
*Capture 24 — Une requête SOAP `CheckWarranty` et sa réponse : enveloppe XML validée par le schéma.*

![SOAP Fault](captures/25-terminal-soap-fault.png)
*Capture 25 — Erreur métier normalisée : **SOAP Fault** `WARRANTY_NOT_FOUND` avec un `ServiceFault` défini dans le XSD.*

## 4. Maintenance Service — gRPC

![Déclarer une panne](captures/09-front-declarer-panne.png)
*Capture 9 — Opération : déclarer une panne sur `AST-009` et planifier l'intervention pour le 10/12 à 09:00.*

![Panne déclarée](captures/10-front-panne-declaree.png)
*Capture 10 — Résultat d'un seul clic : garantie vérifiée en **SOAP**, demande et intervention créées en **gRPC**, équipement passé « En maintenance ».*

![Intervention planifiée](captures/11-front-intervention-planifiee.png)
*Capture 11 — L'intervention « Planifiée ». Le « Suivi en temps réel » est alimenté par le **streaming gRPC** `TrackInterventionStatus`, relayé au navigateur en SSE.*

![Intervention en cours](captures/12-front-intervention-en-cours.png)
*Capture 12 — Opération « Démarrer » : la transition `SCHEDULED → IN_PROGRESS` apparaît aussitôt dans le suivi, sans recharger la page.*

![Intervention terminée](captures/13-front-intervention-terminee.png)
*Capture 13 — Opération « Terminer » : intervention clôturée, plus aucune transition possible (règle métier du service).*

![Réflexion gRPC](captures/26-terminal-grpc-reflexion.png)
*Capture 26 — `grpcurl` découvre le service par réflexion : six méthodes, dont `TrackInterventionStatus` en flux serveur (`stream`).*

![Appels gRPC](captures/27-terminal-grpc-intervention.png)
*Capture 27 — Appel unaire `GetIntervention` et flux `TrackInterventionStatus` sur l'intervention de la capture 13.*

## 5. Notification Service — gRPC + RabbitMQ

![Messagerie](captures/14-front-messagerie.png)
*Capture 14 — Discussion entre l'employé et le service IT sur l'intervention : messages enregistrés par le Notification Service (gRPC) et poussés en temps réel.*

![Notifications](captures/17-front-notifications.png)
*Capture 17 — La cloche : notifications créées à partir des événements RabbitMQ (`maintenance.request.created`, escalade d'une demande non prise en charge…).*

![Notifications en gRPC](captures/28-terminal-grpc-notification.png)
*Capture 28 — Les mêmes notifications en gRPC (`ListNotifications`) : nouvelle demande, intervention planifiée, intervention terminée.*

![Email](captures/41-mailhog-email.png)
*Capture 41 — L'email « Intervention terminée » envoyé au service IT, reçu dans MailHog (SMTP de démonstration).*

## 6. Audit (Event Sourcing) et Reporting (CQRS, GraphQL)

![Journal d'audit](captures/29-terminal-grpc-audit.png)
*Capture 29 — Journal d'audit de `AST-009` (gRPC `QueryAuditTrail`) : chaque événement porte le hash du précédent (`previous_hash` → `hash`, SHA-256). `VerifyChain` recalcule la chaîne : `valid: true`.*

![SOAP signé](captures/30-terminal-soap-signe.png)
*Capture 30 — Export du journal pour un auditeur externe en SOAP **signé WS-Security** (certificat X.509, signature RSA-SHA256).*

![GraphiQL](captures/32-graphiql-dashboard.png)
*Capture 32 — Reporting Service : une seule requête **GraphQL** renvoie exactement les chiffres du tableau de bord. Ces read models sont reconstruits à partir des événements (CQRS).*

## 7. Messagerie asynchrone — RabbitMQ

![Exchange et bindings](captures/33-rabbitmq-exchange-bindings.png)
*Capture 33 — L'exchange topic `assetpilot.events` et ses liaisons : chaque service abonne sa file aux clés qui l'intéressent (`asset.#`, `maintenance.#`, `#` pour l'audit).*

![Files](captures/34-rabbitmq-files.png)
*Capture 34 — Les files : une par consommateur, une DLQ par file, et la file à TTL qui déclenche l'escalade des demandes non traitées.*

## 8. Sécurité — Gateway + Keycloak

![Portail employé](captures/18-portail-mes-equipements.png)
*Capture 18 — Compte `demo` (rôle EMPLOYEE) : le menu se réduit au portail, l'employée voit seulement ses équipements et peut déclarer une panne.*

![Mes tickets](captures/19-portail-mes-tickets.png)
*Capture 19 — « Mes tickets » : les demandes de l'employée et leur avancement.*

![401 et 403](captures/22-terminal-securite-jwt.png)
*Capture 22 — La Gateway refuse : **401** sans jeton ou avec un jeton invalide, **403** quand le rôle ne suffit pas (un employé ne peut pas lire le tableau de bord GraphQL).*

![Utilisateurs Keycloak](captures/35-keycloak-utilisateurs.png)
*Capture 35 — Console Keycloak : les comptes du realm `assetpilot`.*

![Rôles Keycloak](captures/36-keycloak-roles.png)
*Capture 36 — Les trois rôles métier : `EMPLOYEE`, `IT_AGENT`, `ADMIN`.*

## 9. Supervision — Grafana, Prometheus, Jaeger

![Grafana](captures/37-grafana-tableau.png)
*Capture 37 — Grafana : état des services, circuit breakers, requêtes, erreurs et latence p95 de chaque service.*

![Prometheus](captures/38-prometheus-cibles.png)
*Capture 38 — Prometheus collecte les métriques des 7 services et de RabbitMQ : toutes les cibles sont « UP ».*

![Trace Jaeger](captures/39-jaeger-trace.png)
*Capture 39 — Jaeger : la panne de la capture 10 en une seule trace : **7 services, 29 spans**. On y lit Gateway → Asset → Warranty (SOAP) → Maintenance (gRPC) → RabbitMQ → Notification, Audit et Reporting.*

![Dépendances](captures/40-jaeger-dependances.png)
*Capture 40 — Carte des dépendances déduite des traces réelles : elle redonne le schéma d'architecture.*
