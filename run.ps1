# Copyright 2026 Tech Details. All rights reserved.
# Use of this file is governed by the LICENSE file at the root of this repository.

# Runs one simulation against a server of its own on this computer, never prod, qa or dev, which share one small server (redix-api #189 R4):
# redix-api's go-backend beside this repository, built and started on 127.0.0.1:5030 with an empty database and its emails kept in a folder,
# all in one temporary folder deleted when the run ends, so the run leaves nothing behind (R6). Needs PowerShell 7.4 or later and Go on the
# path; the report is under target\gatling.
#   .\run.ps1 EntriesListSimulation -Users 5 -Seconds 60
param([Parameter(Mandatory)][string]$Simulation, [int]$Users = 5, [int]$Seconds = 60)
$ErrorActionPreference = 'Stop'
$run = (New-Item -ItemType Directory (Join-Path ([IO.Path]::GetTempPath()) "redix-performance-$(Get-Date -Format yyyyMMddHHmmss)")).FullName
$emails = (New-Item -ItemType Directory "$run\emails").FullName
$api = 'http://127.0.0.1:5030'
$admin = 'admin@redix.test'
$env:GOEXPERIMENT = 'jsonv2'
Push-Location "$PSScriptRoot\..\redix-api\go-backend"
try { go build -o "$run\redix-server.exe" ./cmd/server } finally { Pop-Location }
if ($LASTEXITCODE -ne 0) { Remove-Item $run -Recurse -Force; throw 'redix-api did not build' }
$settings = @{ REDIX_Environment = 'Dev'; REDIX_Admin__Email = $admin; REDIX_Email__Folder = $emails; REDIX_Attachments__Folder = "$run\attachments"
    REDIX_Database__Path = "$run\redix.db"; REDIX_Urls = $api; REDIX_Web__Urls = 'http://127.0.0.1:5031' }
$server = Start-Process "$run\redix-server.exe" -Environment $settings -WorkingDirectory $run -WindowStyle Hidden -RedirectStandardOutput "$run\api.log" `
    -RedirectStandardError "$run\api.err" -PassThru
try {
    $up = $false
    foreach ($second in 1..60) {
        try { Invoke-WebRequest -UseBasicParsing "$api/health" -TimeoutSec 2 | Out-Null; $up = $true; break } catch { Start-Sleep 1 }
    }
    if (-not $up) { Get-Content "$run\api.err" -Tail 20; throw 'the server did not start' }
    & "$PSScriptRoot\mvnw.cmd" -B gatling:test "-Dgatling.simulationClass=redix.performance.$Simulation" "-Dusers=$Users" "-Dseconds=$Seconds" `
        "-Dredix.api=$api" "-Dredix.admin=$admin" "-Dredix.emails=$emails"
    $passed = $LASTEXITCODE -eq 0
} finally {
    Stop-Process $server -Force
    $server.WaitForExit()
    Remove-Item $run -Recurse -Force
}
if (-not $passed) { exit 1 }
