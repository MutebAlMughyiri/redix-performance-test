# Copyright 2026 Tech Details. All rights reserved.
# Use of this file is governed by the LICENSE file at the root of this repository.

# Runs one simulation against a server of its own on this computer, never prod, qa or dev, which share one small server (redix-api #189 R4):
# redix-api's go-backend beside this repository, built and started on 127.0.0.1:5030 with an empty database and its emails kept in a folder,
# all in one temporary folder deleted when the run ends, so the run leaves nothing behind (R6). Needs PowerShell 7.4 or later and Go on the
# path; the report is under target\gatling. The server's profiler watches the whole run on 127.0.0.1:5032: the processor, ten seconds at a time,
# merged into one profile, then everything allocated, every wait, the database's pools' among them, and what the server holds at the end,
# each with its top 40 written beside it, under target\pprof (the owner, 27 Dec 2026).
#   .\run.ps1 EntriesListSimulation -Users 5 -Seconds 300 -Rate 5 -Entries 1000
param([Parameter(Mandatory)][string]$Simulation, [int]$Users = 5, [int]$Seconds = 300, [int]$Rate = 5, [int]$Entries = 1000)
$ErrorActionPreference = 'Stop'
$run = (New-Item -ItemType Directory (Join-Path ([IO.Path]::GetTempPath()) "redix-performance-$(Get-Date -Format yyyyMMddHHmmss)")).FullName
$emails = (New-Item -ItemType Directory "$run\emails").FullName
$api = 'http://127.0.0.1:5030'
$admin = 'admin@redix.test'
$profiler = 'http://127.0.0.1:5032/debug/pprof'
$profiles = (New-Item -ItemType Directory -Force "$PSScriptRoot\target\pprof\$Simulation-$(Get-Date -Format yyyyMMddHHmmss)").FullName
$env:GOEXPERIMENT = 'jsonv2'
Push-Location "$PSScriptRoot\..\redix-api\go-backend"
try { go build -o "$run\redix-server.exe" ./cmd/server } finally { Pop-Location }
if ($LASTEXITCODE -ne 0) { Remove-Item $run -Recurse -Force; throw 'redix-api did not build' }
$settings = @{ REDIX_Environment = 'Dev'; REDIX_Admin__Email = $admin; REDIX_Email__Folder = $emails; REDIX_Attachments__Folder = "$run\attachments"
    REDIX_Database__Path = "$run\redix.db"; REDIX_Urls = $api; REDIX_Web__Urls = 'http://127.0.0.1:5031'
    REDIX_Profiling__Address = '127.0.0.1:5032' }
$server = Start-Process "$run\redix-server.exe" -Environment $settings -WorkingDirectory $run -WindowStyle Hidden -RedirectStandardOutput "$run\api.log" `
    -RedirectStandardError "$run\api.err" -PassThru
try {
    $up = $false
    foreach ($second in 1..60) {
        try { Invoke-WebRequest -UseBasicParsing "$api/health" -TimeoutSec 2 | Out-Null; $up = $true; break } catch { Start-Sleep 1 }
    }
    if (-not $up) { Get-Content "$run\api.err" -Tail 20; throw 'the server did not start' }
    $watching = [hashtable]::Synchronized(@{ On = $true })
    $processor = Start-ThreadJob {
        $watching, $profiler, $profiles = $using:watching, $using:profiler, $using:profiles
        for ($part = 1; $watching.On; $part++) {
            Invoke-WebRequest -UseBasicParsing "$profiler/profile?seconds=10" -OutFile ('{0}\cpu-{1:d3}.pb.gz' -f $profiles, $part)
        }
    }
    & "$PSScriptRoot\mvnw.cmd" -B gatling:test "-Dgatling.simulationClass=redix.performance.$Simulation" "-Dusers=$Users" "-Dseconds=$Seconds" "-Drate=$Rate" "-Dentries=$Entries" `
        "-Dredix.api=$api" "-Dredix.admin=$admin" "-Dredix.emails=$emails"
    $passed = $LASTEXITCODE -eq 0
    $watching.On = $false
    Receive-Job $processor -Wait -AutoRemoveJob
    $parts = (Get-ChildItem "$profiles\cpu-*.pb.gz").FullName
    go tool pprof -proto -output "$profiles\cpu.pb.gz" @parts
    Remove-Item $parts
    Invoke-WebRequest -UseBasicParsing "$profiler/allocs" -OutFile "$profiles\allocs.pb.gz"
    Invoke-WebRequest -UseBasicParsing "$profiler/heap?gc=1" -OutFile "$profiles\heap.pb.gz"
    Invoke-WebRequest -UseBasicParsing "$profiler/block" -OutFile "$profiles\block.pb.gz"
    go tool pprof -top -nodecount=40 -output "$profiles\cpu.txt" "$profiles\cpu.pb.gz"
    go tool pprof -top -nodecount=40 -sample_index=alloc_space -output "$profiles\allocs.txt" "$profiles\allocs.pb.gz"
    go tool pprof -top -nodecount=40 -sample_index=inuse_space -output "$profiles\heap.txt" "$profiles\heap.pb.gz"
    go tool pprof -top -cum -nodecount=40 -sample_index=delay -output "$profiles\block.txt" "$profiles\block.pb.gz"
} finally {
    Stop-Process $server -Force
    $server.WaitForExit()
    Remove-Item $run -Recurse -Force
}
if (-not $passed) { exit 1 }
