param(
    [string]$BaseUrl = 'http://localhost:8080',
    [string]$AdminKey = 'local-pulseroute-admin-key-change-before-use-2026',
    [int]$Vus = 30,
    [int]$DurationSeconds = 90,
    [int]$CrashAfterSeconds = 30,
    [int]$DownSeconds = 10,
    [string]$JMeterPath = 'C:\Users\DELL\Downloads\apache-jmeter-5.6.3\apache-jmeter-5.6.3\bin\jmeter.bat'
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $JMeterPath -PathType Leaf)) { throw "JMeter batch file not found: $JMeterPath" }
$javaHome = 'C:\Program Files\Java\jdk-21'
if (Test-Path -LiteralPath (Join-Path $javaHome 'bin\java.exe')) {
    $env:JAVA_HOME = $javaHome
    $env:Path = (Join-Path $javaHome 'bin') + ';' + $env:Path
}
if ($CrashAfterSeconds -lt 1 -or ($CrashAfterSeconds + $DownSeconds) -ge $DurationSeconds) { throw 'Crash and recovery must finish before the load duration ends.' }
$compose = @('-f',(Join-Path $PSScriptRoot '..\docker-compose.yml'),'-f',(Join-Path $PSScriptRoot '..\docker-compose.chaos.yml'))
$running = & docker compose @compose ps --status running -q product-chaos-2
if (-not $running) { throw 'Start the chaos overlay first: docker compose -f docker-compose.yml -f docker-compose.chaos.yml up -d' }
$uri = [Uri]$BaseUrl
$headers = @{ 'X-Admin-Key' = $AdminKey; 'Content-Type' = 'application/json' }

$outputDir = Join-Path $PSScriptRoot 'results\jmeter'
New-Item -ItemType Directory -Force -Path $outputDir | Out-Null
$logConfig = Join-Path $PSScriptRoot 'jmeter\log4j2-headless.xml'
$env:JAVA_TOOL_OPTIONS = (($env:JAVA_TOOL_OPTIONS + ' -Djava.util.prefs.userRoot=' + (Join-Path $outputDir 'java-prefs') + ' -Dlog4j2.configurationFile=' + $logConfig).Trim())

$deadline = (Get-Date).AddMinutes(8)
$ready = $false
while ((Get-Date) -lt $deadline) {
    try {
        Invoke-WebRequest -UseBasicParsing -Uri "$BaseUrl/api/products?page=0&size=1" -TimeoutSec 60 | Out-Null
        $stats = Invoke-RestMethod -Uri "$BaseUrl/admin/lb/PRODUCT-SERVICE/stats" -Headers $headers -TimeoutSec 60
        if (@($stats.instances).Count -ge 3) { $ready = $true; break }
    }
    catch { }
    Start-Sleep -Seconds 5
}
if (-not $ready) { throw 'PulseRoute did not become ready with three Product instances within eight minutes.' }
Invoke-RestMethod -Uri "$BaseUrl/admin/lb/PRODUCT-SERVICE/reset" -Method Post -Headers $headers | Out-Null
Invoke-RestMethod -Uri "$BaseUrl/admin/lb/PRODUCT-SERVICE/algorithm" -Method Put -Headers $headers -Body '{"algorithm":"ROUND_ROBIN"}' | Out-Null
$stem = 'S4-ROUND_ROBIN-crash'
$jtl = Join-Path $outputDir "$stem.jtl"
$html = Join-Path $outputDir "$stem-html"
$log = Join-Path $outputDir "$stem.log"
$properties = Join-Path $outputDir "$stem.properties"
foreach ($path in @($jtl,$log,$properties)) { if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path -Force } }
if (Test-Path -LiteralPath $html) { Remove-Item -LiteralPath $html -Recurse -Force }
@("host=$($uri.Host)","port=$(if ($uri.IsDefaultPort) { '80' } else { $uri.Port })",'scenario=S4',"vus=$Vus","durationSeconds=$DurationSeconds",'thinkTimeMs=50','algorithm=ROUND_ROBIN') | Set-Content -LiteralPath $properties -Encoding Ascii
$arguments = @(
    '-n','-t',(Join-Path $PSScriptRoot 'jmeter\products.jmx'),
    '-q',$properties,'-l',$jtl,'-j',$log,'-e','-o',$html
)
$load = Start-Process -FilePath $JMeterPath -ArgumentList $arguments -PassThru -NoNewWindow
try {
    Start-Sleep -Seconds $CrashAfterSeconds
    & docker compose @compose stop product-chaos-2
    if ($LASTEXITCODE -ne 0) { throw 'Could not stop product-chaos-2' }
    Start-Sleep -Seconds $DownSeconds
    & docker compose @compose start product-chaos-2
    if ($LASTEXITCODE -ne 0) { throw 'Could not restart product-chaos-2' }
    $load.WaitForExit()
    if ($load.ExitCode -ne 0 -or -not (Test-Path -LiteralPath $jtl) -or (Get-Item -LiteralPath $jtl -ErrorAction SilentlyContinue).Length -lt 100) { throw "JMeter crash run failed. Log: $log" }
}
finally {
    if ($load -and -not $load.HasExited) { Stop-Process -Id $load.Id -Force }
    & docker compose @compose start product-chaos-2 | Out-Null
}
Write-Host "S4 JMeter results written to $outputDir"
