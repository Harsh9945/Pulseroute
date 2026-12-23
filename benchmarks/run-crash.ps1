param(
    [string]$AdminKey = 'local-pulseroute-admin-key-change-before-use-2026',
    [int]$Vus = 30,
    [int]$CrashAfterSeconds = 30,
    [int]$DownSeconds = 10
)

$ErrorActionPreference = 'Stop'
$summaryFile = Join-Path $PSScriptRoot 'results\S4-crash.json'
New-Item -ItemType Directory -Force -Path (Split-Path $summaryFile) | Out-Null
$env:BASE_URL = 'http://localhost:8080'
$env:PULSEROUTE_ADMIN_KEY = $AdminKey
$env:ALGORITHM = 'ROUND_ROBIN'
$env:SCENARIO = 'S4'
$env:VUS = "$Vus"
$env:DURATION = '90s'
$env:SUMMARY_FILE = $summaryFile

$arguments = @('run', (Join-Path $PSScriptRoot 'k6\products.js'))
$load = Start-Process -FilePath 'k6' -ArgumentList $arguments -PassThru -NoNewWindow
Start-Sleep -Seconds $CrashAfterSeconds
docker compose -f (Join-Path $PSScriptRoot '..\docker-compose.yml') -f (Join-Path $PSScriptRoot '..\docker-compose.chaos.yml') stop product-chaos-2
if ($LASTEXITCODE -ne 0) { Stop-Process -Id $load.Id -Force; throw 'Could not stop product-chaos-2' }
Start-Sleep -Seconds $DownSeconds
docker compose -f (Join-Path $PSScriptRoot '..\docker-compose.yml') -f (Join-Path $PSScriptRoot '..\docker-compose.chaos.yml') start product-chaos-2
if ($LASTEXITCODE -ne 0) { Stop-Process -Id $load.Id -Force; throw 'Could not restart product-chaos-2' }
$load.WaitForExit()
if ($load.ExitCode -ne 0) { throw "Crash benchmark failed with exit code $($load.ExitCode)" }
