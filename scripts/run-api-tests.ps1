# =============================================================================
# run-api-tests.ps1 — US-050
# Exécute la collection Postman AssetPilot via Newman.
#
# Prérequis :
#   - Node.js et npm installés
#   - Tous les services démarrés (docker compose up -d)
#
# Usage :
#   .\scripts\run-api-tests.ps1
#   .\scripts\run-api-tests.ps1 -BaseUrl http://localhost:8083 -Export
# =============================================================================

param(
    [string]$BaseUrl            = "http://localhost:8083",
    [string]$WarrantyUrl        = "http://localhost:8082",
    [string]$Collection         = "postman\AssetPilot.postman_collection.json",
    [string]$WarrantyCollection = "warranty-service\postman\AssetPilot_Warranty_Service.postman_collection.json",
    [string]$Reporter           = "cli",
    [switch]$Export
)

$ErrorActionPreference = "Continue"

function Write-Step { param($msg) Write-Host "`n━━━ $msg ━━━" -ForegroundColor Cyan   }
function Write-Ok   { param($msg) Write-Host "✔ $msg"        -ForegroundColor Green  }
function Write-Fail { param($msg) Write-Host "✘ $msg"        -ForegroundColor Red    }

# Determine newman command
$NewmanCmd = if (Get-Command newman -ErrorAction SilentlyContinue) { "newman" } else { "npx newman" }

$ExtraArgs = @()
if ($Export) {
    $ResultsDir = "target\newman"
    New-Item -ItemType Directory -Path $ResultsDir -Force | Out-Null
    $ExtraArgs = @("--reporters", "$Reporter,junit", "--reporter-junit-export", "$ResultsDir\results.xml")
}

$ExitCode = 0

# =============================================================================
Write-Step "1 — Tests Asset Service (REST / OpenAPI)"
# =============================================================================
if (Test-Path $Collection) {
    & $NewmanCmd run $Collection `
        --env-var "baseUrl=$BaseUrl" `
        --env-var "warrantyUrl=$WarrantyUrl" `
        @ExtraArgs
    if ($LASTEXITCODE -eq 0) { Write-Ok "Asset Service collection : PASS" }
    else { Write-Fail "Asset Service collection : FAIL"; $ExitCode = $LASTEXITCODE }
} else {
    Write-Host "Collection introuvable : $Collection (ignorée)"
}

# =============================================================================
Write-Step "2 — Tests Warranty Service (SOAP)"
# =============================================================================
if (Test-Path $WarrantyCollection) {
    & $NewmanCmd run $WarrantyCollection `
        --env-var "warrantyBaseUrl=$WarrantyUrl" `
        @ExtraArgs
    if ($LASTEXITCODE -eq 0) { Write-Ok "Warranty Service collection : PASS" }
    else { Write-Fail "Warranty Service collection : FAIL"; $ExitCode = $LASTEXITCODE }
} else {
    Write-Host "Collection introuvable : $WarrantyCollection (ignorée)"
}

Write-Host ""
if ($ExitCode -eq 0) { Write-Ok "=== Tous les tests Newman ont réussi ===" }
else                 { Write-Fail "=== Des tests Newman ont échoué ===" }

exit $ExitCode
