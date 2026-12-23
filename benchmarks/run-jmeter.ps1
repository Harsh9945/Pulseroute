param(
    [ValidateSet('S1','S2','S3','S4')][string]$Scenario = 'S1',
    [string[]]$Algorithms = @('ROUND_ROBIN','LEAST_CONNECTIONS','LEAST_RESPONSE_TIME'),
    [string]$BaseUrl = 'http://localhost:8080',
    [string]$AdminKey = 'local-pulseroute-admin-key-change-before-use-2026',
    [string]$ChaosUrl = 'http://localhost:18081',
    [int]$LatencyMs = 500,
    [int]$Runs = 3,
    [int]$StartRun = 1,
    [int]$Vus = 20,
    [int]$WarmupSeconds = 60,
    [int]$DurationSeconds = 120,
    [int]$ThinkTimeMs = 50,
    [string]$JMeterPath = 'C:\Users\DELL\Downloads\apache-jmeter-5.6.3\apache-jmeter-5.6.3\bin\jmeter.bat'
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $JMeterPath -PathType Leaf)) { throw "JMeter batch file not found: $JMeterPath" }
$javaHome = 'C:\Program Files\Java\jdk-21'
if (Test-Path -LiteralPath (Join-Path $javaHome 'bin\java.exe')) {
    $env:JAVA_HOME = $javaHome
    $env:Path = (Join-Path $javaHome 'bin') + ';' + $env:Path
}
if ($Runs -lt 1 -or $StartRun -lt 1 -or $Vus -lt 1 -or $DurationSeconds -lt 1 -or $WarmupSeconds -lt 0) { throw 'Runs, StartRun, and Vus must be positive; DurationSeconds must be positive; WarmupSeconds can be zero.' }
$plan = Join-Path $PSScriptRoot 'jmeter\products.jmx'
$logConfig = Join-Path $PSScriptRoot 'jmeter\log4j2-headless.xml'
$outputDir = Join-Path $PSScriptRoot 'results\jmeter'
New-Item -ItemType Directory -Force -Path $outputDir | Out-Null
$env:JAVA_TOOL_OPTIONS = (($env:JAVA_TOOL_OPTIONS + ' -Djava.util.prefs.userRoot=' + (Join-Path $outputDir 'java-prefs') + ' -Dlog4j2.configurationFile=' + $logConfig).Trim())
$uri = [Uri]$BaseUrl
$headers = @{ 'X-Admin-Key' = $AdminKey; 'Content-Type' = 'application/json' }

function Invoke-PulseRouteAdmin {
    param([string]$Uri, [string]$Method, [hashtable]$RequestHeaders, [string]$Body)
    for ($attempt = 1; $attempt -le 5; $attempt++) {
        try {
            $request = @{ Uri = $Uri; Method = $Method; Headers = $RequestHeaders; TimeoutSec = 60; UseBasicParsing = $true }
            if ($Body) { $request.Body = $Body; $request.ContentType = 'application/json' }
            return Invoke-WebRequest @request
        }
        catch {
            if ($attempt -eq 5) { throw }
            Start-Sleep -Seconds ([Math]::Min($attempt, 3))
        }
    }
}

function Wait-ForPulseRoute {
    $deadline = (Get-Date).AddMinutes(8)
    Invoke-PulseRouteAdmin -Uri "$BaseUrl/admin/lb/PRODUCT-SERVICE/reset" -Method Post -RequestHeaders $headers | Out-Null
    Invoke-PulseRouteAdmin -Uri "$BaseUrl/admin/lb/PRODUCT-SERVICE/algorithm" -Method Put -RequestHeaders $headers -Body '{"algorithm":"ROUND_ROBIN"}' | Out-Null
    Write-Host 'Load-balancer counters reset; warming one request per Product replica.'
    do {
        try {
            $product = Invoke-WebRequest -UseBasicParsing -Uri "$BaseUrl/api/products?page=0&size=1" -TimeoutSec 60
            if ($product.StatusCode -eq 200) {
                $stats = Invoke-RestMethod -Uri "$BaseUrl/admin/lb/PRODUCT-SERVICE/stats" -Method Get -Headers $headers -TimeoutSec 60
                if (@($stats.instances).Count -ge 3 -and @($stats.instances | Where-Object totalRequests -lt 1).Count -eq 0) {
                    Write-Host 'Gateway and all three Product replicas are ready.'
                    return
                }
            }
        }
        catch { }
        Start-Sleep -Seconds 5
    } while ((Get-Date) -lt $deadline)
    throw 'PulseRoute did not become ready with three registered Product instances within eight minutes.'
}

function Set-PulseRouteAlgorithm {
    param([string]$Algorithm)
    Invoke-PulseRouteAdmin -Uri "$BaseUrl/admin/lb/PRODUCT-SERVICE/reset" -Method Post -RequestHeaders $headers | Out-Null
    Invoke-PulseRouteAdmin -Uri "$BaseUrl/admin/lb/PRODUCT-SERVICE/algorithm" -Method Put -RequestHeaders $headers -Body (@{ algorithm = $Algorithm } | ConvertTo-Json -Compress) | Out-Null
    Write-Host "Selected load-balancing algorithm: $Algorithm"
}

function Set-Chaos {
    if ($Scenario -ne 'S3') { return }
    $chaosHeaders = @{ 'X-Admin-Key' = $AdminKey }
    Invoke-PulseRouteAdmin -Uri "$ChaosUrl/chaos/latency?ms=$LatencyMs" -Method Post -RequestHeaders $chaosHeaders | Out-Null
    Invoke-PulseRouteAdmin -Uri "$ChaosUrl/chaos/error-rate?pct=0" -Method Post -RequestHeaders $chaosHeaders | Out-Null
}

function Invoke-JMeterRun {
    param([int]$Seconds, [string]$JtlPath, [string]$HtmlPath, [string]$LogPath, [string]$Algorithm)
    $propertiesPath = "$JtlPath.properties"
    @(
        "host=$($uri.Host)",
        "port=$(if ($uri.IsDefaultPort) { '80' } else { $uri.Port })",
        "scenario=$Scenario",
        "vus=$Vus",
        "durationSeconds=$Seconds",
        "thinkTimeMs=$ThinkTimeMs",
        "algorithm=$Algorithm"
    ) | Set-Content -LiteralPath $propertiesPath -Encoding Ascii
    $args = @(
        '-n', '-t', $plan,
        "-Dlog4j2.configurationFile=$logConfig",
        '-q', $propertiesPath,
        '-l', $JtlPath,
        '-j', $LogPath
    )
    if ($HtmlPath) { $args += @('-e','-o',$HtmlPath) }
    & $JMeterPath @args
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $JtlPath) -or (Get-Item -LiteralPath $JtlPath -ErrorAction SilentlyContinue).Length -lt 100) {
        throw "JMeter failed for $Scenario $Algorithm. Review log: $LogPath"
    }
}

function Clear-JMeterRunOutput {
    param([string]$JtlPath, [string]$HtmlPath, [string]$LogPath)
    foreach ($path in @($JtlPath, "$JtlPath.properties", $LogPath)) {
        if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path -Force }
    }
    if ($HtmlPath -and (Test-Path -LiteralPath $HtmlPath)) {
        Remove-Item -LiteralPath $HtmlPath -Recurse -Force
    }
}

foreach ($algorithm in $Algorithms) {
    foreach ($run in $StartRun..($StartRun + $Runs - 1)) {
        $stem = "$Scenario-$algorithm-run-$run"
        try {
            if ($algorithm -eq $Algorithms[0] -and $run -eq 1) {
                Write-Host 'Waiting for the gateway and three Product instances to become ready.'
                Wait-ForPulseRoute
            }
            Set-PulseRouteAlgorithm -Algorithm $algorithm
            Set-Chaos
            if ($WarmupSeconds -gt 0) {
                Write-Host "Warmup $Scenario / $algorithm / run $run for $WarmupSeconds seconds"
                $warmupJtl = Join-Path $outputDir "$stem-warmup-discard.jtl"
                $warmupLog = Join-Path $outputDir "$stem-warmup.log"
                Clear-JMeterRunOutput -JtlPath $warmupJtl -HtmlPath '' -LogPath $warmupLog
                Invoke-JMeterRun -Seconds $WarmupSeconds -JtlPath $warmupJtl -HtmlPath '' -LogPath $warmupLog -Algorithm $algorithm
            }
            Set-PulseRouteAlgorithm -Algorithm $algorithm
            Set-Chaos
            Write-Host "Measure $Scenario / $algorithm / run $run for $DurationSeconds seconds"
            $jtl = Join-Path $outputDir "$stem.jtl"
            $html = Join-Path $outputDir "$stem-html"
            $log = Join-Path $outputDir "$stem.log"
            Clear-JMeterRunOutput -JtlPath $jtl -HtmlPath $html -LogPath $log
            Invoke-JMeterRun -Seconds $DurationSeconds -JtlPath $jtl -HtmlPath $html -LogPath $log -Algorithm $algorithm
        }
        finally {
            if ($Scenario -eq 'S3') {
                Invoke-PulseRouteAdmin -Uri "$ChaosUrl/chaos/reset" -Method Post -RequestHeaders @{ 'X-Admin-Key' = $AdminKey } | Out-Null
            }
        }
    }
}

Write-Host "JMeter results written to $outputDir"
