# Exports OpenAPI de l'Asset Service

Les exports JSON et YAML doivent provenir de l'Asset Service construit depuis
le code local. Ne les téléchargez pas depuis Docker : le conteneur peut exécuter
une autre version.

## Générer les exports

Dans un premier terminal PowerShell, depuis la racine du dépôt :

```powershell
$env:SERVER_PORT = "18081"
$env:ASSET_DB_URL = "jdbc:h2:mem:openapi;DB_CLOSE_DELAY=-1"
$env:SEED_DATA = "false"
$env:GATEWAY_PUBLIC_URL = "http://localhost:8083"
$env:ASSET_SERVICE_PUBLIC_URL = "http://localhost:8081"
Set-Location .\asset-service
.\mvnw.cmd -DskipTests package
java -jar .\target\asset-service-0.0.1-SNAPSHOT.jar
```

Le port 18081 permet de lancer le code local sans réutiliser le port 8081
éventuellement occupé par un autre service. L'application utilise une base H2
en mémoire; aucun conteneur ni volume n'est nécessaire.

Dans un second terminal PowerShell, toujours depuis la racine du dépôt :

```powershell
curl.exe --fail --silent --show-error http://localhost:18081/v3/api-docs `
  --output .\docs\openapi\openapi.json
curl.exe --fail --silent --show-error http://localhost:18081/v3/api-docs.yaml `
  --output .\docs\openapi\openapi.yaml
```

Le port d'écoute local (18081) est indépendant des serveurs documentés :
l'API directe reste sur 8081 et la Gateway sur 8083. Ces deux URL sont pilotées
par `ASSET_SERVICE_PUBLIC_URL` et `GATEWAY_PUBLIC_URL`, donc le port temporaire
ne se retrouve pas dans les exports. Arrêtez uniquement ce processus Java avec
Ctrl+C dans le premier terminal.

## Valider

Depuis la racine du dépôt :

```powershell
Set-Location .\asset-service
.\mvnw.cmd clean verify
```

Le test `openApiJsonAndYamlAreEquivalent` parse les deux formats servis par le
code et les exports versionnés, vérifie leur équivalence JSON/YAML et compare
les exports à la spécification produite par le code, serveurs inclus.
