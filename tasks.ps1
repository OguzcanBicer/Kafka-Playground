#requires -Version 5.1
<#
.SYNOPSIS
  Windows-native PowerShell counterpart to the project Makefile.

.DESCRIPTION
  Wraps `docker compose` with the project's compose files. Same target names
  as the Makefile so docs only need one set of instructions.

.EXAMPLE
  .\tasks.ps1 up
  .\tasks.ps1 logs kafka-1
  .\tasks.ps1 down-clean
#>

[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [ValidateSet('help', 'up', 'down', 'down-clean', 'logs', 'ps', 'ui', 'smoke-test')]
    [string]$Command = 'help',

    [Parameter(Position = 1)]
    [string]$Service
)

$ErrorActionPreference = 'Stop'
$ComposeArgs = @('-f', 'docker-compose.yml', '-f', 'docker-compose.observability.yml')

function Invoke-Compose([string[]]$ExtraArgs) {
    & docker compose @ComposeArgs @ExtraArgs
    if ($LASTEXITCODE -ne 0) {
        throw "docker compose exited with code $LASTEXITCODE"
    }
}

switch ($Command) {
    'help' {
        Write-Host "kafka-playground - available targets:"
        Write-Host "  .\tasks.ps1 up                Build images and start the stack"
        Write-Host "  .\tasks.ps1 down              Stop and remove containers"
        Write-Host "  .\tasks.ps1 down-clean        Stop, remove containers AND volumes"
        Write-Host "  .\tasks.ps1 logs [service]    Tail logs (all, or filter by service)"
        Write-Host "  .\tasks.ps1 ps                Show container status"
        Write-Host "  .\tasks.ps1 ui                Print useful service URLs"
        Write-Host "  .\tasks.ps1 smoke-test        Run end-to-end smoke test"
    }
    'up'         { Invoke-Compose @('up', '-d', '--build', '--wait') }
    'down'       { Invoke-Compose @('down', '--remove-orphans') }
    'down-clean' { Invoke-Compose @('down', '-v', '--remove-orphans') }
    'logs' {
        if ($Service) { Invoke-Compose @('logs', '-f', '--tail=200', $Service) }
        else          { Invoke-Compose @('logs', '-f', '--tail=200') }
    }
    'ps' { Invoke-Compose @('ps') }
    'ui' {
        Write-Host "Kafka UI:        http://localhost:8080"
        Write-Host "Schema Registry: http://localhost:8081/subjects"
        Write-Host "Kafka Connect:   http://localhost:8083/connectors"
        Write-Host "Grafana:         http://localhost:3000   (admin/admin)"
        Write-Host "Prometheus:      http://localhost:9090"
        Write-Host "Tempo (HTTP):    http://localhost:3200"
        Write-Host "Loki:            http://localhost:3100"
    }
    'smoke-test' { & "$PSScriptRoot\scripts\smoke-test.ps1" }
}
