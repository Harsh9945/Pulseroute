param(
    [string]$BaseUrl = 'http://localhost:8080',
    [string]$ChaosUrl = 'http://localhost:18081',
    [string]$AdminKey = 'local-pulseroute-admin-key-change-before-use-2026',
    [int]$LatencyMs = 500,
    [int]$Runs = 3,
    [int]$Vus = 20,
    [string]$Duration = '120s'
)

$ErrorActionPreference = 'Stop'
if (-not (Get-Command k6 -ErrorAction SilentlyContinue)) { throw 'k6 is required. Install k6 and reopen PowerShell before running benchmarks.' }
$outputDir = Join-Path $PSScriptRoot 'results'
New-Item -ItemType Directory -Force -Path $outputDir | Out-Null
$algorithms = @('ROUND_ROBIN', 'LEAST_CONNECTIONS', 'LEAST_RESPONSE_TIME')

foreach ($algorithm in $algorithms) {
    for ($run = 1; $run -le $Runs; $run++) {
        Write-Host "S3 warmup: $algorithm run $run (60 seconds)"
        $env:BASE_URL = $BaseUrl
        $env:PULSEROUTE_ADMIN_KEY = $AdminKey
        $env:ALGORITHM = $algorithm
        $env:SCENARIO = 'S3'
        $env:CHAOS_URL = $ChaosUrl
        $env:CHAOS_LATENCY_MS = "$LatencyMs"
        $env:CHAOS_ERROR_PCT = '0'
        $env:VUS = "$Vus"
        $env:DURATION = '60s'
        $env:SUMMARY_FILE = Join-Path $outputDir 'warmup-discard.json'
        & k6 run (Join-Path $PSScriptRoot 'k6\products.js')
        if ($LASTEXITCODE -ne 0) { throw "S3 warmup failed for $algorithm run $run" }

        Write-Host "S3 measure: $algorithm run $run ($Duration)"
        $env:DURATION = $Duration
        $env:SUMMARY_FILE = Join-Path $outputDir "S3-$algorithm-run-$run.json"
        & k6 run (Join-Path $PSScriptRoot 'k6\products.js')
        if ($LASTEXITCODE -ne 0) { throw "S3 benchmark failed for $algorithm run $run" }
    }
}

Remove-Item Env:BASE_URL, Env:PULSEROUTE_ADMIN_KEY, Env:ALGORITHM, Env:SCENARIO, Env:CHAOS_URL, Env:CHAOS_LATENCY_MS, Env:CHAOS_ERROR_PCT, Env:VUS, Env:DURATION, Env:SUMMARY_FILE -ErrorAction SilentlyContinue
