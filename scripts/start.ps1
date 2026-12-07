# =====================================================================
# AssetPilot - lancement des services (Windows PowerShell 5.1+)
#
# Usage:
#   .\scripts\start.ps1
#   .\scripts\start.ps1 -Mode docker
#   .\scripts\start.ps1 -Mode local
#   .\scripts\start.ps1 -Mode local -NoBrowser
#
# Docker mode:
#   - Starts the complete Compose stack.
#   - Asset Service is exposed on host port 8081 -> container port 8081.
#   - Waits for the HTTP health endpoints.
#
# Local mode:
#   - Starts the Spring Boot services with Maven in separate windows.
#   - Starts the Vite frontend.
#   - Does not start or stop Docker.
# =====================================================================

[CmdletBinding()]
param(
    [ValidateSet('docker', 'local', '')]
    [string]$Mode = '',
    [switch]$NoBrowser
)

$ErrorActionPreference = 'Continue'
$Root = Split-Path -Parent $PSScriptRoot
$FrontendDir = Join-Path $Root 'frontend'

function Write-Step([string]$Message) {
    Write-Host "`n==> $Message" -ForegroundColor Cyan
}
function Write-Ok([string]$Message) {
    Write-Host "    [OK] $Message" -ForegroundColor Green
}
function Write-Warn2([string]$Message) {
    Write-Host "    [!] $Message" -ForegroundColor Yellow
}
function Write-Err([string]$Message) {
    Write-Host "    [X] $Message" -ForegroundColor Red
}
function Test-Command([string]$Name) {
    return $null -ne (Get-Command $Name -ErrorAction SilentlyContinue)
}
function Get-ListeningConnections([int]$Port) {
    try {
        return @(Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction Stop)
    }
    catch {
        return @()
    }
}
function Show-PortOwner([int]$Port) {
    $connections = Get-ListeningConnections $Port
    foreach ($connection in $connections) {
        $processId = $connection.OwningProcess
        $process = Get-CimInstance Win32_Process -Filter "ProcessId=$processId" -ErrorAction SilentlyContinue
        if ($process) {
            Write-Host ("    Port {0}: PID {1} - {2} - {3}" -f $Port, $processId, $process.Name, $process.CommandLine) -ForegroundColor Yellow
        }
        else {
            Write-Host ("    Port {0}: PID {1}" -f $Port, $processId) -ForegroundColor Yellow
        }
    }
}
function Test-Healthy([string]$Url) {
    try {
        $response = Invoke-RestMethod -Uri $Url -TimeoutSec 4 -ErrorAction Stop
        return ($response.status -eq 'UP')
    }
    catch {
        return $false
    }
}
function Wait-Healthy($Service, [int]$TimeoutSec) {
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    Write-Host ("    Waiting for {0} at {1}" -f $Service.Name, $Service.Health) -NoNewline

    while ((Get-Date) -lt $deadline) {
        if (Test-Healthy $Service.Health) {
            Write-Host ''
            Write-Ok "$($Service.Name) is UP"
            return $true
        }

        Write-Host '.' -NoNewline
        Start-Sleep -Seconds 3
    }

    Write-Host ''
    Write-Err "$($Service.Name) did not become healthy within $TimeoutSec seconds."
    return $false
}
function Test-FrontendHealthy {
    try {
        $response = Invoke-WebRequest -Uri 'http://localhost:5173' -TimeoutSec 3 -UseBasicParsing -ErrorAction Stop
        return ($response.StatusCode -ge 200 -and $response.StatusCode -lt 400)
    }
    catch {
        return $false
    }
}
function Wait-Frontend([int]$TimeoutSec) {
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    Write-Host '    Waiting for Vite at http://localhost:5173' -NoNewline

    while ((Get-Date) -lt $deadline) {
        if (Test-FrontendHealthy) {
            Write-Host ''
            Write-Ok 'Frontend is UP'
            return $true
        }

        Write-Host '.' -NoNewline
        Start-Sleep -Seconds 2
    }

    Write-Host ''
    Write-Err "Frontend did not become available within $TimeoutSec seconds."
    return $false
}
function Start-FrontendWindow {
    if (Test-FrontendHealthy) {
        Write-Ok 'Frontend is already running'
        return
    }

    $escapedDir = $FrontendDir.Replace("'", "''")
    $command = "`$Host.UI.RawUI.WindowTitle = 'AssetPilot - frontend'; Set-Location '$escapedDir'; npm.cmd run dev"
    Start-Process -FilePath 'powershell.exe' -ArgumentList @('-NoExit', '-Command', $command) | Out-Null
    Write-Ok 'Frontend launched in a new PowerShell window'
}
function Start-ServiceWindow($Service) {
    $serviceDir = Join-Path $Root $Service.Name

    if (-not (Test-Path $serviceDir)) {
        throw "Service directory not found: $serviceDir"
    }

    if (Test-Healthy $Service.Health) {
        Write-Ok "$($Service.Name) is already running"
        return
    }

    $escapedDir = $serviceDir.Replace("'", "''")
    $title = "AssetPilot - $($Service.Name)"
    $command = @"
`$Host.UI.RawUI.WindowTitle = '$title'
Set-Location '$escapedDir'
for (`$attempt = 1; `$attempt -le 3; `$attempt++) {
    mvn -B spring-boot:run
    if (`$LASTEXITCODE -eq 0) { break }
    Write-Host "Startup failed (attempt `$attempt/3). Retrying in 5 seconds..." -ForegroundColor Yellow
    Start-Sleep -Seconds 5
}
"@

    Start-Process -FilePath 'powershell.exe' -ArgumentList @('-NoExit', '-Command', $command) | Out-Null
    Write-Ok "$($Service.Name) launched in a new PowerShell window"
}
function Show-FailureDiagnostics {
    if (Test-Command 'docker') {
        Write-Host "`n--- Docker Compose status ---" -ForegroundColor Cyan
        Push-Location $Root
        try {
            docker compose ps -a
            Write-Host "`n--- Recent Compose logs ---" -ForegroundColor Cyan
            docker compose logs --tail=80
        }
        finally {
            Pop-Location
        }
    }
}
function Show-Summary {
    Write-Host ''
    Write-Host '=====================================================================' -ForegroundColor Green
    Write-Host ' AssetPilot startup completed' -ForegroundColor Green
    Write-Host '=====================================================================' -ForegroundColor Green
    Write-Host ' Frontend                 http://localhost:5173'
    Write-Host ' API Gateway              http://localhost:8083'
    Write-Host ' Swagger UI               http://localhost:8083/swagger-ui.html'
    Write-Host ' OpenAPI JSON             http://localhost:8083/v3/api-docs'
    Write-Host ' WSDL                     http://localhost:8083/ws/warranties.wsdl'

    if ($Mode -eq 'docker') {
        Write-Host ' Asset Service (direct)   http://localhost:8081'
        Write-Host ' Asset container port     8081'
        Write-Host ' Warranty Service         http://localhost:8082/ws'
        Write-Host ' Maintenance HTTP         http://localhost:8084'
        Write-Host ' Maintenance gRPC         localhost:9090'
        Write-Host ' Notification HTTP        http://localhost:8085'
        Write-Host ' Notification gRPC        localhost:9092'
        Write-Host ' RabbitMQ management      http://localhost:15672'
        Write-Host ' PostgreSQL host ports    5433-5438 (docker-compose.dev.yml only)'
    }
    else {
        Write-Host ' Asset Service (direct)   http://localhost:8081'
        Write-Host ' Warranty Service         http://localhost:8082/ws'
        Write-Host ' Maintenance HTTP         http://localhost:8084'
        Write-Host ' Maintenance gRPC         localhost:9090'
        Write-Host ' Notification HTTP        http://localhost:8085'
        Write-Host ' Notification gRPC        localhost:9092'
    }

    Write-Host ''
    Write-Host ' Stop: .\scripts\stop.ps1'
    Write-Host '=====================================================================' -ForegroundColor Green

    if (-not $NoBrowser) {
        Start-Process 'http://localhost:5173'
    }
}

# Select mode before applying mode-specific checks.
if ([string]::IsNullOrWhiteSpace($Mode)) {
    Write-Host ''
    Write-Host ' AssetPilot - startup mode' -ForegroundColor Cyan
    Write-Host ' [1] Docker Compose (recommended)'
    Write-Host ' [2] Local Maven services'
    $choice = Read-Host ' Select mode (1/2)'
    if ($choice -eq '2') {
        $Mode = 'local'
    }
    else {
        $Mode = 'docker'
    }
}

# Common frontend checks.
Write-Step 'Checking frontend prerequisites'
if (-not (Test-Command 'node') -or -not (Test-Command 'npm')) {
    Write-Err 'Node.js and npm are required.'
    exit 1
}
if (-not (Test-Path (Join-Path $FrontendDir 'node_modules\vite\bin\vite.js'))) {
    Write-Err 'Frontend dependencies are missing. Run npm ci inside the frontend directory.'
    exit 1
}
Write-Ok 'Node.js, npm and frontend dependencies are available'

if ($Mode -eq 'docker') {
    Write-Step 'Checking Docker'
    if (-not (Test-Command 'docker')) {
        Write-Err 'Docker CLI not found. Install Docker Desktop or use -Mode local.'
        exit 1
    }

    docker info *> $null
    if ($LASTEXITCODE -ne 0) {
        Write-Err 'Docker engine is not responding. Start Docker Desktop and retry.'
        exit 1
    }
    Write-Ok 'Docker engine is available'

    # Docker Compose itself reports precise host-port conflicts. Do not reject
    # ports merely because an existing AssetPilot container already owns them.
    Write-Step 'Building and starting Docker Compose services'
    Push-Location $Root
    try {
        docker compose up --build -d
        if ($LASTEXITCODE -ne 0) {
            Write-Err 'docker compose up failed. Check the port mappings and Compose logs.'
            Show-FailureDiagnostics
            exit 1
        }
    }
    finally {
        Pop-Location
    }

    $dockerServices = @(
        @{ Name = 'warranty-service';    Health = 'http://localhost:8082/actuator/health' },
        @{ Name = 'maintenance-service'; Health = 'http://localhost:8084/actuator/health' },
        @{ Name = 'notification-service';Health = 'http://localhost:8085/actuator/health' },
        @{ Name = 'asset-service';       Health = 'http://localhost:8081/actuator/health' },
        @{ Name = 'gateway';             Health = 'http://localhost:8083/actuator/health' }
    )

    Write-Step 'Waiting for application health endpoints'
    foreach ($service in $dockerServices) {
        if (-not (Wait-Healthy $service 300)) {
            Show-FailureDiagnostics
            exit 1
        }
    }

    Write-Step 'Starting frontend'
    Start-FrontendWindow
    if (-not (Wait-Frontend 90)) {
        Write-Err 'Check the frontend PowerShell window for npm/Vite errors.'
        exit 1
    }

    Show-Summary
    exit 0
}

# Local Maven mode.
Write-Step 'Checking Java and Maven'
if (-not (Test-Command 'java')) {
    Write-Err 'Java was not found. JDK 17 or newer is required.'
    exit 1
}
if (-not (Test-Command 'mvn')) {
    Write-Err 'Maven was not found in PATH.'
    exit 1
}
Write-Ok 'Java and Maven are available'

$localServices = @(
    @{ Name = 'warranty-service';    Port = 8082; Health = 'http://localhost:8082/actuator/health' },
    @{ Name = 'maintenance-service'; Port = 8084; Health = 'http://localhost:8084/actuator/health' },
    @{ Name = 'notification-service';Port = 8085; Health = 'http://localhost:8085/actuator/health' },
    @{ Name = 'asset-service';       Port = 8081; Health = 'http://localhost:8081/actuator/health' },
    @{ Name = 'gateway';             Port = 8083; Health = 'http://localhost:8083/actuator/health' }
)

Write-Step 'Checking local-mode ports'
$requiredPorts = @(8081, 8082, 8083, 8084, 8085, 5173, 9090, 9092)
$conflicts = @()

foreach ($port in $requiredPorts) {
    $connections = Get-ListeningConnections $port
    if ($connections.Count -gt 0) {
        # An already healthy service on its expected HTTP port is acceptable.
        $alreadyHealthy = $false
        foreach ($service in $localServices) {
            if ($service.Port -eq $port -and (Test-Healthy $service.Health)) {
                $alreadyHealthy = $true
                break
            }
        }
        if (-not $alreadyHealthy) {
            $conflicts += $port
        }
    }
}

if ($conflicts.Count -gt 0) {
    Write-Err "These ports are occupied by processes that are not healthy AssetPilot services: $($conflicts -join ', ')"
    foreach ($port in $conflicts) {
        Show-PortOwner $port
    }
    Write-Warn2 'Stop the conflicting application yourself, or use Docker mode with the configured host port mappings.'
    exit 1
}
Write-Ok 'Required local ports are available'

Write-Step 'Starting Warranty, Maintenance and Notification'
foreach ($serviceName in @('warranty-service', 'maintenance-service', 'notification-service')) {
    $service = $localServices | Where-Object { $_.Name -eq $serviceName } | Select-Object -First 1
    Start-ServiceWindow $service
}

foreach ($serviceName in @('warranty-service', 'maintenance-service', 'notification-service')) {
    $service = $localServices | Where-Object { $_.Name -eq $serviceName } | Select-Object -First 1
    if (-not (Wait-Healthy $service 300)) {
        Write-Err "Check the PowerShell window for $serviceName."
        exit 1
    }
}

Write-Step 'Starting Asset Service'
$assetService = $localServices | Where-Object { $_.Name -eq 'asset-service' } | Select-Object -First 1
Start-ServiceWindow $assetService
if (-not (Wait-Healthy $assetService 300)) {
    Write-Err 'Check the Asset Service PowerShell window.'
    exit 1
}

Write-Step 'Starting Gateway'
$gatewayService = $localServices | Where-Object { $_.Name -eq 'gateway' } | Select-Object -First 1
Start-ServiceWindow $gatewayService
if (-not (Wait-Healthy $gatewayService 300)) {
    Write-Err 'Check the Gateway PowerShell window.'
    exit 1
}

Write-Step 'Starting frontend'
Start-FrontendWindow
if (-not (Wait-Frontend 90)) {
    Write-Err 'Check the frontend PowerShell window.'
    exit 1
}

Show-Summary
