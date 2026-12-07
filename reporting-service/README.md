# Reporting Service (CQRS, GraphQL)

Tableau de bord du parc d'AssetPilot (US-077) : combien d'équipements sont affectés, lesquels tombent le plus souvent en panne, combien de temps le service IT met à intervenir, quelles garanties expirent bientôt. C'est le **côté lecture** du système (CQRS) : il ne modifie rien chez les autres services.

Responsable : Mohamed Triki

- **Entrée asynchrone** : consomme les événements `asset.#`, `maintenance.#` et `license.#` de l'exchange RabbitMQ `assetpilot.events` (file `reporting-service.events`, avec DLQ). Contrat des événements : [docs/events/README.md](../docs/events/README.md).
- **Read models** : tables PostgreSQL dénormalisées (`reportingdb`), conçues pour la lecture. Elles ne sont **jamais la source de vérité**.
- **Reconstruction** : la mutation `rebuildProjections` vide les read models et rejoue tout le journal d'audit via le RPC **gRPC en streaming** `Audit.ReplayEvents` ([audit-service](../audit-service/README.md)). Sur une base neuve, c'est fait automatiquement au démarrage (`REBUILD_ON_STARTUP=true` en Docker).
- **Idempotence** : un événement reçu deux fois (RabbitMQ, puis replay) n'est compté qu'une fois (table `processed_events`, clé `eventId`).
- **Sortie GraphQL** : le client demande exactement les champs qu'il affiche, en une seule requête ([`reporting.graphqls`](src/main/resources/graphql/reporting.graphqls)). Les champs calculés par équipement (`openRequests`, `warranty`) sont chargés par lot (DataLoader), sans requête N+1.

| Port | Rôle |
|---|---|
| 8087 | GraphQL (`/graphql`), éditeur GraphiQL (`/graphiql`), Actuator (`/actuator/health`, `/actuator/prometheus`) |

Via la Gateway : `POST http://localhost:8083/graphql` (rôle `IT_AGENT` ou `ADMIN` quand la sécurité est activée).

## Pourquoi GraphQL ici

Un tableau de bord (web ou mobile) affiche des agrégats venant de plusieurs domaines. En REST, il faudrait plusieurs appels, ou un endpoint taillé pour chaque écran. En GraphQL, chaque écran décrit ses besoins dans une seule requête, ce qui est utile sur un réseau mobile. Les écritures restent en REST, SOAP et gRPC dans les services qui possèdent les données.

## Exemple

```graphql
{
  dashboard {
    equipmentCount
    assignedEquipmentCount
    totalFailures
    interventionKpi { openRequests completed escalated averageMinutesToSchedule averageMinutesToResolve }
    topFailingEquipments(limit: 3) { assetId name failureCount openRequests holderName }
    expiringWarranties(withinDays: 30) { assetId equipmentName provider endDate daysLeft }
  }
  projectionStatus { eventsApplied lastEventAt lastRebuildAt }
}
```

```bash
curl -s http://localhost:8083/graphql -H 'Content-Type: application/json' \
  -d '{"query":"{ dashboard { equipmentCount totalFailures interventionKpi { openRequests completed } } }"}'

# Reconstruire les projections depuis le journal d'audit
curl -s http://localhost:8083/graphql -H 'Content-Type: application/json' \
  -d '{"query":"mutation { rebuildProjections { replayedEvents projectedEvents durationMs } }"}'
```

## Tests

```bash
mvn verify
```

- `ProjectorTest` : chaque type d'événement, idempotence, événements inconnus ignorés, ordre des états de licence.
- `ReportingGraphQlTest` : tableau de bord en une requête, chargement par lot (pas de N+1), seuls les champs demandés sont calculés, tri et recherche.
- `RebuildIntegrationTest` : PostgreSQL réel (Testcontainers) ; read models vidés puis reconstruits par replay gRPC (faux journal d'audit in-process), résultat identique au flux en continu.
