# =============================================================================
# demo-notifications.ps1 — US-073
# Démonstration de la résilience des notifications : le Notification Service
# est arrêté, les événements s'accumulent dans RabbitMQ sans être perdus, puis
# ils sont tous livrés dès son redémarrage.
#
# Prérequis :
#   docker compose up --build -d
#
# Usage :
#   .\scripts\demo-notifications.ps1
#   .\scripts\demo-notifications.ps1 -Count 5
#
# À suivre en direct dans Grafana (http://localhost:3001, tableau « AssetPilot ») :
# panneau « RabbitMQ — messages en attente par file ».
# =============================================================================

param(
    [string]$AssetUrl  = "http://localhost:8081",
    [string]$RabbitApi = "http://localhost:15672/api",
    [string]$RabbitUser = $(if ($env:RABBITMQ_USERNAME) { $env:RABBITMQ_USERNAME } else { "guest" }),
    [string]$RabbitPass = $(if ($env:RABBITMQ_PASSWORD) { $env:RABBITMQ_PASSWORD } else { "guest" }),
    [string]$Queue   = "notification-service.events",
    [string]$Dlq     = "notification-service.events.dlq",
    [string]$Service = "notification-service",
    [int]$Count = 3
)

$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

function Write-Step { param($num, $msg) Write-Host "`n━━━ Étape ${num} : $msg ━━━" -ForegroundColor Cyan }
function Write-Ok   { param($msg) Write-Host "✔ $msg" -ForegroundColor Green }
function Write-Warn { param($msg) Write-Host "⚠ $msg" -ForegroundColor Yellow }
function Stop-Demo  { param($msg) Write-Host "✘ $msg" -ForegroundColor Red; exit 1 }

$auth = @{ Authorization = "Basic " + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("${RabbitUser}:${RabbitPass}")) }

# Nombre de messages d'une file (API de gestion RabbitMQ), $null si injoignable
function Get-QueueDepth { param($name)
    try { [int](Invoke-RestMethod -Uri "$RabbitApi/queues/%2F/$name" -Headers $auth -TimeoutSec 5).messages } catch { $null }
}

# Notifications non lues du service IT (relayées par l'Asset Service), $null si injoignable
function Get-UnreadIt {
    try { [int](Invoke-RestMethod -Uri "$AssetUrl/api/v1/notifications/unread-count?recipient=it-service" -TimeoutSec 5).unreadCount } catch { $null }
}

# Attend qu'une condition soit vraie (max $timeout secondes)
function Wait-Until { param([int]$timeout, [scriptblock]$condition)
    for ($i = 0; $i -lt $timeout; $i++) {
        if (& $condition) { return $true }
        Start-Sleep -Seconds 1
    }
    return $false
}

# -----------------------------------------------------------------------------
Write-Step 1 "État initial"
# -----------------------------------------------------------------------------
$before = Get-UnreadIt
if ($null -eq $before) { Stop-Demo "Asset Service ou Notification Service injoignable ($AssetUrl). Lancez docker compose up -d." }
$depth = Get-QueueDepth $Queue
if ($null -eq $depth) { Stop-Demo "API RabbitMQ injoignable ($RabbitApi) ou file $Queue absente." }
Write-Ok "Service IT : $before notification(s) non lue(s) · file $Queue : $depth message(s)"

# -----------------------------------------------------------------------------
Write-Step 2 "Panne : arrêt du Notification Service"
# -----------------------------------------------------------------------------
docker compose stop $Service | Out-Null
Write-Ok "Conteneur $Service arrêté (plus aucun consommateur sur $Queue)."

# -----------------------------------------------------------------------------
Write-Step 3 "Déclaration de $Count panne(s) pendant la panne"
# -----------------------------------------------------------------------------
for ($i = 1; $i -le $Count; $i++) {
    $body = @{ description = "Démo US-073 : panne $i pendant l'arrêt des notifications" } | ConvertTo-Json
    try {
        Invoke-RestMethod -Method Post -Uri "$AssetUrl/api/v1/equipments/1/maintenance-requests" `
            -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($body)) | Out-Null
        Write-Ok "Panne $i déclarée (HTTP 201)"
    } catch {
        Write-Warn "Panne $i : $($_.Exception.Message)"
    }
}
Write-Ok "Les déclarations ne dépendent pas du Notification Service : elles réussissent."

# -----------------------------------------------------------------------------
Write-Step 4 "Les événements s'accumulent dans RabbitMQ"
# -----------------------------------------------------------------------------
$target = $depth + $Count
if (Wait-Until 30 { (Get-QueueDepth $Queue) -ge $target }) {
    Write-Ok "File $Queue : $(Get-QueueDepth $Queue) message(s) en attente, aucun n'est perdu."
} else {
    Write-Warn "File $Queue : $(Get-QueueDepth $Queue) message(s) (attendu : $target)."
}

# -----------------------------------------------------------------------------
Write-Step 5 "Reprise : redémarrage du Notification Service"
# -----------------------------------------------------------------------------
docker compose start $Service | Out-Null
if (Wait-Until 120 { (Get-QueueDepth $Queue) -eq 0 }) {
    Write-Ok "File $Queue vidée : les messages accumulés ont été consommés."
} else {
    Stop-Demo "La file $Queue contient encore $(Get-QueueDepth $Queue) message(s) après 120 s."
}

# -----------------------------------------------------------------------------
Write-Step 6 "Vérification : notifications livrées"
# -----------------------------------------------------------------------------
if (-not (Wait-Until 60 { $null -ne (Get-UnreadIt) })) { Stop-Demo "Notification Service pas encore joignable via l'Asset Service." }
$after = Get-UnreadIt
$delivered = $after - $before
if ($delivered -ge $Count) {
    Write-Ok "Service IT : $after non lue(s) (+$delivered) — les $Count notifications ont été livrées après la reprise."
} else {
    Write-Warn "Service IT : $after non lue(s) (+$delivered, attendu +$Count)."
}
Write-Host "DLQ ${Dlq} : $(Get-QueueDepth $Dlq) message(s)"
Write-Host "`nGrafana : http://localhost:3001 — panneaux « RabbitMQ — messages en attente par file » et « débit et consommateurs »."
