# =============================================================================
# demo-resilience.ps1 — US-045
# Démonstration automatisée de la panne du Warranty Service et de la résilience
# mise en œuvre via Resilience4j (Circuit Breaker, Retry, Fallback).
#
# Prérequis :
#   - Conteneurs démarrés via Docker Compose :
#       docker compose up --build -d
#
# Usage :
#   .\scripts\demo-resilience.ps1
#   .\scripts\demo-resilience.ps1 -AssetUrl http://localhost:8083 -WarrantyUrl http://localhost:8082
# =============================================================================

param(
    [string]$AssetUrl          = "http://localhost:8083",
    [string]$WarrantyUrl       = "http://localhost:8082",
    [string]$WarrantyContainer = "warranty-service",
    # Compte Keycloak utilisé si la Gateway exige une connexion (SECURITY_ENABLED=true)
    [string]$User              = "mohamed.triki",
    [string]$Password          = "mohamed"
)

$ErrorActionPreference = "Continue"

# Jeton Keycloak si la sécurité est activée sur la Gateway ; sinon aucun en-tête
$AuthHeaders = @{}
try {
    $cfg = Invoke-RestMethod -Uri "$AssetUrl/auth/config" -TimeoutSec 5
    if ($cfg.enabled) {
        $tok = Invoke-RestMethod -Method Post -Uri "$($cfg.issuer)/protocol/openid-connect/token" -TimeoutSec 10 `
            -Body @{ grant_type = "password"; client_id = $cfg.clientId; username = $User; password = $Password }
        $AuthHeaders = @{ Authorization = "Bearer $($tok.access_token)" }
    }
} catch {
    Write-Host "Configuration d'authentification illisible : appels sans jeton" -ForegroundColor Yellow
}

function Write-Step { param($num, $msg) Write-Host "`n━━━ Step ${num}: $msg ━━━" -ForegroundColor Cyan }
function Write-Ok   { param($msg) Write-Host "✔ $msg" -ForegroundColor Green }
function Write-Warn { param($msg) Write-Host "⚠ $msg" -ForegroundColor Yellow }
function Write-Fail { param($msg) Write-Host "✘ $msg" -ForegroundColor Red }

# -----------------------------------------------------------------------------
Write-Step 1 "Vérification de l'état initial des services"
# -----------------------------------------------------------------------------
foreach ($url in @("$AssetUrl/actuator/health", "$WarrantyUrl/actuator/health")) {
    try {
        $resp = Invoke-WebRequest -Uri $url -TimeoutSec 5 -UseBasicParsing
        if ($resp.StatusCode -eq 200) { Write-Ok "$url répond (HTTP 200)" }
        else { Write-Warn "$url a répondu HTTP $($resp.StatusCode)" }
    } catch {
        Write-Warn "$url injoignable : $_"
    }
}

# -----------------------------------------------------------------------------
Write-Step 2 "Chemin nominal : Déclaration de panne avec Warranty Service actif (Circuit CLOSED)"
# -----------------------------------------------------------------------------
Write-Host "Envoi d'une demande de maintenance pour l'équipement 1..."
try {
    $body = @{ description = "Clavier défaillant (test nominal)" } | ConvertTo-Json
    $response = Invoke-RestMethod -Uri "$AssetUrl/api/v1/equipments/1/maintenance-requests" `
        -Method Post -Body $body -ContentType "application/json" -TimeoutSec 10 -Headers $AuthHeaders
    Write-Ok "Demande nominale créée avec succès (id=$($response.id))."
} catch {
    Write-Warn "Erreur lors de la requête nominale : $_"
}

# -----------------------------------------------------------------------------
Write-Step 3 "Simulation de panne : Arrêt du Warranty Service"
# -----------------------------------------------------------------------------
Write-Warn "Arrêt du conteneur $WarrantyContainer via Docker Compose..."
docker compose stop $WarrantyContainer
Write-Ok "Conteneur $WarrantyContainer arrêté."

# -----------------------------------------------------------------------------
Write-Step 4 "Chemin dégradé : Déclaration de panne avec Warranty Service indisponible (Fallback)"
# -----------------------------------------------------------------------------
Write-Host "Envoi de requêtes pour déclencher le fallback..."
foreach ($eqId in @(2, 3)) {
    try {
        $body = @{ description = "Panne équipement $eqId pendant panne garantie" } | ConvertTo-Json
        $resp = Invoke-RestMethod -Uri "$AssetUrl/api/v1/equipments/$eqId/maintenance-requests" `
            -Method Post -Body $body -ContentType "application/json" -TimeoutSec 10 -Headers $AuthHeaders
        Write-Ok "Demande créée en mode dégradé pour équipement $eqId (statut garantie repli)."
    } catch {
        Write-Warn "Requête équipement $eqId : $_"
    }
}

# -----------------------------------------------------------------------------
Write-Step 5 "Inspection du Circuit Breaker dans Actuator"
# -----------------------------------------------------------------------------
try {
    $cb = Invoke-RestMethod -Uri "$AssetUrl/actuator/circuitbreakers" -TimeoutSec 5 -Headers $AuthHeaders
    Write-Host ($cb | ConvertTo-Json -Depth 5)
} catch {
    Write-Warn "Actuator circuitbreakers non disponible : $_"
}

# -----------------------------------------------------------------------------
Write-Step 6 "Rétablissement du Warranty Service"
# -----------------------------------------------------------------------------
Write-Warn "Redémarrage du conteneur $WarrantyContainer..."
docker compose start $WarrantyContainer
Write-Host "Attente de 10 secondes pour l'initialisation du service..."
Start-Sleep -Seconds 10
Write-Ok "Conteneur redémarré."

# -----------------------------------------------------------------------------
Write-Step 7 "Vérification après rétablissement"
# -----------------------------------------------------------------------------
try {
    $resp = Invoke-WebRequest -Uri "$WarrantyUrl/actuator/health" -TimeoutSec 5 -UseBasicParsing
    if ($resp.StatusCode -eq 200) { Write-Ok "Warranty Service de retour en ligne (HTTP 200)." }
} catch {
    Write-Warn "Warranty Service en cours de redémarrage : $_"
}

Write-Host ""
Write-Ok "Démonstration de résilience terminée avec succès !"
