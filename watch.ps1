# Copyright 2026 Tech Details. All rights reserved.
# Use of this file is governed by the LICENSE file at the root of this repository.

# Starts what watches a run live on this computer, each only when it does not answer yet, and leaves it running (redix-api #232 R21, R22,
# R36): Pyroscope, which has no Windows build, in WSL's default distribution, whose port 4040 Windows reaches on localhost; VictoriaMetrics
# reading the run's metrics page; and Grafana on http://127.0.0.1:5034 showing both, opening on the dashboard REDIX of redix-api beside this
# repository. WSL's own Grafana and VictoriaMetrics, set up as the server's, cannot read a server on Windows' loopback, hence these.
# run.ps1 calls it first. The programs are unpacked under -Tools as the README lists.
#   .\watch.ps1
param([string]$Tools = "$env:USERPROFILE\tools\monitoring")
$ErrorActionPreference = 'Stop'
$logs = (New-Item -ItemType Directory -Force "$Tools\logs").FullName
$grafana = (Get-ChildItem "$Tools\grafana" -Directory | Select-Object -First 1).FullName
$dashboards = "$PSScriptRoot\..\redix-api\go-backend\deploy\monitoring"
$pyroscope = 'cd ~/pyroscope && setsid nohup ./pyroscope -pyroscopedb.data-path=data -ingester.min-ready-duration=0s ' +
    '-metastore.min-ready-duration=0s -segment-writer.min-ready-duration=0s > pyroscope.log 2>&1 < /dev/null &'
$watchers = @(
    @{ Name = 'Pyroscope'; Ready = 'http://localhost:4040/ready'; Program = 'wsl.exe'; Arguments = @('--', 'bash', '-c', "`"$pyroscope`""); Settings = @{} }
    @{ Name = 'VictoriaMetrics'; Ready = 'http://127.0.0.1:5035/health'; Program = "$Tools\victoria\victoria-metrics-windows-amd64-prod.exe"
        Arguments = @('-httpListenAddr=127.0.0.1:5035', "-promscrape.config=$PSScriptRoot\watching\victoria-metrics.yml", "-storageDataPath=$Tools\victoria-data")
        Settings = @{} }
    @{ Name = 'Grafana'; Ready = 'http://127.0.0.1:5034/api/health'; Program = "$grafana\bin\grafana.exe"; Arguments = @('server', "--homepath=$grafana")
        Settings = @{ GF_SERVER_HTTP_ADDR = '127.0.0.1'; GF_SERVER_HTTP_PORT = '5034'; GF_PATHS_PROVISIONING = "$PSScriptRoot\watching\grafana"
            GF_AUTH_ANONYMOUS_ENABLED = 'true'; GF_AUTH_ANONYMOUS_ORG_ROLE = 'Editor'; GF_ANALYTICS_REPORTING_ENABLED = 'false'
            GF_ANALYTICS_CHECK_FOR_UPDATES = 'false'; GF_ANALYTICS_CHECK_FOR_PLUGIN_UPDATES = 'false'; GF_NEWS_NEWS_FEED_ENABLED = 'false'
            GF_PLUGINS_PREINSTALL_DISABLED = 'true'; GF_DASHBOARDS_DEFAULT_HOME_DASHBOARD_PATH = "$dashboards\redix.json"; REDIX_DASHBOARDS = $dashboards } }
)
function Test-Ready([string]$address) { try { Invoke-WebRequest -UseBasicParsing $address -TimeoutSec 2 | Out-Null; $true } catch { $false } }
foreach ($watcher in $watchers | Where-Object { -not (Test-Ready $_.Ready) }) {
    Start-Process $watcher.Program -ArgumentList $watcher.Arguments -Environment $watcher.Settings -WindowStyle Hidden `
        -RedirectStandardOutput "$logs\$($watcher.Name).log" -RedirectStandardError "$logs\$($watcher.Name).err" | Out-Null
}
foreach ($watcher in $watchers) {
    $up = $false
    foreach ($second in 1..120) {
        if (Test-Ready $watcher.Ready) { $up = $true; break }
        Start-Sleep 1
    }
    if (-not $up) { throw "$($watcher.Name) did not start; its lines are in $logs" }
}
'Watching on http://127.0.0.1:5034: the dashboard REDIX, environment dev, and the profiles in Explore, Pyroscope, service redix'
