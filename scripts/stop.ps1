# =====================================================================
# AssetPilot - stop services (Windows PowerShell 5.1+)
#
# Usage:
#   .\scripts\stop.ps1
#       Stops this Compose project and local AssetPilot-launched processes.
#       Docker volumes and database data are preserved.
#
#   .\scripts\stop.ps1 -Reset
#       Also removes volumes belonging to this Compose project.
#       WARNING: this deletes AssetPilot database data.
#
# This script does NOT stop Apache, SmartCampus, Docker Desktop, WSL,
# or unrelated Java/Node applications.
# =====================================================================

[CmdletBinding()]
param(
    [switch]$Reset
)

$ErrorActionPreference = 'Continue'
$Root = Split-Path -Parent $PSScriptRoot
$RootNormalized = [System.IO.Path]::GetFullPath($Root).TrimEnd('\')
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

function Stop-ProcessTree([int]$ProcessId, [string]$Description) {
    if ($ProcessId -le 0 -or $ProcessId -eq $PID) {
        return
    }

    # taskkill /T terminates the launched PowerShell window and its child
    # Maven/Java or npm/Node processes. Only call it after matching our
    # AssetPilot-specific command line below.
    & taskkill.exe /PID $ProcessId /T /F *> $null
    if ($LASTEXITCODE -eq 0) {
        Write-Ok "$Description stopped (PID $ProcessId)"
    }
}

function Test-PathInCommandLine($Process, [string]$Path) {
    if (-not $Process -or -not $Process.CommandLine) {
        return $false
    }
    return $Process.CommandLine.IndexOf($Path, [System.StringComparison]::OrdinalIgnoreCase) -ge 0
}

Write-Step 'Stopping AssetPilot Docker Compose project'

if (Get-Command docker -ErrorAction SilentlyContinue) {
    if ($Reset) {
        Write-Warn2 'RESET requested: Docker Compose volumes for this project will be deleted.'
        $confirmation = Read-Host 'Type DELETE-ASSETPILOT-DATA to confirm'
        if ($confirmation -cne 'DELETE-ASSETPILOT-DATA') {
            Write-Warn2 'Reset cancelled. Running a normal docker compose down instead.'
            Push-Location $Root
            try {
                docker compose down
            }
            finally {
                Pop-Location
            }
        }
        else {
            Push-Location $Root
            try {
                docker compose down -v
            }
            finally {
                Pop-Location
            }
            Write-Ok 'AssetPilot containers and project volumes removed'
        }
    }
    else {
        Push-Location $Root
        try {
            docker compose down
            if ($LASTEXITCODE -eq 0) {
                Write-Ok 'AssetPilot Compose containers stopped; volumes preserved'
            }
            else {
                Write-Warn2 'docker compose down returned an error. Check Docker Compose output above.'
            }
        }
        finally {
            Pop-Location
        }
    }
}
else {
    Write-Warn2 'Docker CLI not found; skipping Docker Compose shutdown.'
}

Write-Step 'Stopping AssetPilot local launch windows'

# Identify only PowerShell launch windows created by start.ps1.
# Their command line includes the project root and the distinctive window title.
$launchWindows = @()
try {
    $launchWindows = Get-CimInstance Win32_Process -ErrorAction Stop |
        Where-Object {
            ($_.Name -eq 'powershell.exe' -or $_.Name -eq 'pwsh.exe') -and
            $_.ProcessId -ne $PID -and
            (Test-PathInCommandLine $_ $RootNormalized) -and
            $_.CommandLine -match 'AssetPilot - (frontend|warranty-service|maintenance-service|notification-service|asset-service|gateway)'
        }
}
catch {
    Write-Warn2 "Could not enumerate PowerShell processes: $($_.Exception.Message)"
}

$stoppedWindowIds = @()
foreach ($window in $launchWindows) {
    Stop-ProcessTree -ProcessId ([int]$window.ProcessId) -Description 'AssetPilot launch window'
    $stoppedWindowIds += [int]$window.ProcessId
}

# Catch orphaned project processes only when their command line explicitly
# contains the AssetPilot project path. Never kill a process based on port
# number alone.
Write-Step 'Checking for orphaned AssetPilot Java/Node processes'

try {
    $processes = Get-CimInstance Win32_Process -ErrorAction Stop
    foreach ($process in $processes) {
        if ($process.ProcessId -eq $PID) {
            continue
        }

        $isJava = $process.Name -eq 'java.exe'
        $isNode = $process.Name -eq 'node.exe'
        if (-not ($isJava -or $isNode)) {
            continue
        }

        if (Test-PathInCommandLine $process $RootNormalized) {
            Stop-ProcessTree -ProcessId ([int]$process.ProcessId) -Description "AssetPilot $($process.Name)"
        }
    }
}
catch {
    Write-Warn2 "Could not inspect process list: $($_.Exception.Message)"
}

Write-Host ''
Write-Host 'AssetPilot stop procedure completed.' -ForegroundColor Green
if ($Reset) {
    Write-Warn2 'If reset was confirmed, AssetPilot Docker volumes were deleted.'
}
else {
    Write-Ok 'Docker database volumes were preserved.'
}
