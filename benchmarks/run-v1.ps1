param(
    [string]$BaseUrl = 'http://localhost:8080',
    [string]$AdminKey = 'local-pulseroute-admin-key-change-before-use-2026',
    [int]$Runs = 3,
    [int]$Vus = 20,
    [string]$Duration = '120s'
)

$ErrorActionPreference = 'Stop'
if (-not (Get-Command k6 -ErrorAction SilentlyContinue)) { throw 'k6 is required. Install k6 and reopen PowerShell before running benchmarks.' }
$algorithms = @('ROUND_ROBIN', 'LEAST_CONNECTIONS', 'LEAST_RESPONSE_TIME')
$outputDir = Join-Path $PSScriptRoot 'results'
New-Item -ItemType Directory -Force -Path $outputDir | Out-Null

foreach ($algorithm in $algorithms) {
    for ($run = 1; $run -le $Runs; $run++) {
        $summaryFile = Join-Path $outputDir "$algorithm-run-$run.json"
        Write-Host "Warmup: $algorithm run $run (60 seconds)"
        $env:BASE_URL = $BaseUrl
        $env:PULSEROUTE_ADMIN_KEY = $AdminKey
        $env:ALGORITHM = $algorithm
        $env:SCENARIO = if ($env:SCENARIO) { $env:SCENARIO } else { 'S1' }
        Remove-Item Env:CHAOS_URL -ErrorAction SilentlyContinue
        Remove-Item Env:CHAOS_LATENCY_MS -ErrorAction SilentlyContinue
        Remove-Item Env:CHAOS_ERROR_PCT -ErrorAction SilentlyContinue
        $env:VUS = "$Vus"
        $env:DURATION = '60s'
        $env:SUMMARY_FILE = (Join-Path $outputDir 'warmup-discard.json')
        & k6 run (Join-Path $PSScriptRoot 'k6\products.js')
        if ($LASTEXITCODE -ne 0) { throw "Warmup failed for $algorithm" }

        Write-Host "Measure: $algorithm run $run ($Duration)"
        $env:DURATION = $Duration
        $env:SUMMARY_FILE = $summaryFile
        & k6 run (Join-Path $PSScriptRoot 'k6\products.js')
        if ($LASTEXITCODE -ne 0) { throw "Benchmark failed for $algorithm" }
    }
}
Remove-Item Env:BASE_URL, Env:PULSEROUTE_ADMIN_KEY, Env:ALGORITHM, Env:VUS, Env:DURATION, Env:SUMMARY_FILE -ErrorAction SilentlyContinue
