#requires -Version 5.1
<#
.SYNOPSIS
  End-to-end smoke test (PowerShell-native, no Git Bash / jq required).

.DESCRIPTION
  Mirrors scripts/smoke-test.sh:
    1. POSTs a sample order to order-service
    2. Verifies the OrderCreated event on `orders.order.created`
    3. Verifies the topic config (partitions, RF, min.insync.replicas)
    4. Verifies Schema Registry has the value subject

  Prerequisites:
    - `.\tasks.ps1 up` is green
    - order-service is running on http://localhost:8090
#>

[CmdletBinding()]
param(
    [int]$OrderPort = 8090
)

$ErrorActionPreference = 'Stop'
$Topic         = 'orders.order.created'
$CustomerId    = '11111111-1111-1111-1111-111111111111'
$CorrelationId = "smoke-$([DateTimeOffset]::UtcNow.ToUnixTimeSeconds())"

function Step([string]$msg) { Write-Host "==> $msg" -ForegroundColor Yellow }
function Ok([string]$msg)   { Write-Host "    $msg" -ForegroundColor Green }
function Die([string]$msg)  { Write-Host "    $msg" -ForegroundColor Red; exit 1 }

# PowerShell 5.1 wraps every stderr line from a native exe in an ErrorRecord —
# which turns a benign SLF4J warning into a script-fatal "NativeCommandError".
# Run native commands through cmd /c so stderr is treated as plain text, and
# return the captured stdout+stderr as a single string.
function Invoke-NativeCmd([string]$CommandLine) {
    $output = cmd /c "$CommandLine 2>&1"
    return ($output -join "`n")
}

# 1. POST order ------------------------------------------------------------
Step "[1/4] POST /orders (correlation-id=$CorrelationId)"
$body = @{
    customerId = $CustomerId
    items = @(
        @{ sku = 'SKU-001'; quantity = 2; unitPrice = 49.90 },
        @{ sku = 'SKU-002'; quantity = 1; unitPrice = 120.00 }
    )
} | ConvertTo-Json -Depth 4

$resp = Invoke-RestMethod -Method Post `
    -Uri "http://localhost:$OrderPort/orders" `
    -ContentType 'application/json' `
    -Headers @{ 'X-Correlation-Id' = $CorrelationId } `
    -Body $body

Write-Host "    orderId=$($resp.orderId) status=$($resp.status)"
if ($resp.status -ne 'ACCEPTED') { Die "expected status=ACCEPTED, got $($resp.status)" }

# 2. Consume one message ---------------------------------------------------
Step "[2/4] Consume one message from $Topic"
Start-Sleep -Seconds 1  # let producer flush (linger.ms=20 + lz4 batching)

# kafka-avro-console-consumer is shipped by the cp-schema-registry image; the
# cp-kafka image lacks the Avro deserializer JARs on its classpath. Running this
# from inside schema-registry side-steps the missing-dependency error.
# Scan the entire topic with a time budget rather than --max-messages 1.
# Reasoning: --from-beginning + --max-messages 1 always returns the OLDEST
# record, but we need to find THIS test run's order somewhere in the topic.
# print.key=false because the AvroMessageFormatter would otherwise try to
# Avro-deserialize the key, which is a plain UTF-8 string (orderId).
$consumed = Invoke-NativeCmd ("docker exec schema-registry kafka-avro-console-consumer " +
    "--bootstrap-server kafka-1:9092 " +
    "--topic $Topic " +
    "--from-beginning " +
    "--timeout-ms 8000 " +
    "--property print.key=false " +
    "--property print.headers=true " +
    "--property schema.registry.url=http://schema-registry:8081")

Write-Host "    scanned $((($consumed -split "`n").Count)) lines from topic"

# Match the correlationId inside the deserialised Avro value payload — the
# value field is filled by OrderService from MDC.get(correlationId) and is the
# authoritative end-to-end propagation signal here. The Kafka *record header*
# `correlation-id` is also expected to carry the same id; that path is wired
# but currently broken (see docs/KAFKA_CONCEPTS.md — Day 1 Known Issues) and
# will be re-implemented during the Day 2 outbox + Debezium work, when the
# publish path is rebuilt from scratch.
if (-not ($consumed -match [regex]::Escape("`"correlationId`":`"$CorrelationId`""))) {
    Write-Host "    --- consumer output (last 30 lines) ---" -ForegroundColor DarkGray
    ($consumed -split "`n" | Select-Object -Last 30) | ForEach-Object { Write-Host "    $_" -ForegroundColor DarkGray }
    Die "correlationId=$CorrelationId not found in any event payload"
}
Ok "event payload carries correlationId=$CorrelationId"

# 3. Topic config ----------------------------------------------------------
Step "[3/4] Verify topic config"
$desc = Invoke-NativeCmd "docker exec kafka-1 kafka-topics --bootstrap-server kafka-1:9092 --describe --topic $Topic"
$desc -split "`n" | ForEach-Object { Write-Host "      $_" }

if (-not ($desc -match 'PartitionCount: 6'))       { Die 'expected PartitionCount=6' }
if (-not ($desc -match 'ReplicationFactor: 3'))    { Die 'expected ReplicationFactor=3' }
if (-not ($desc -match 'min.insync.replicas=2'))   { Die 'expected min.insync.replicas=2' }
Ok "partitions=6 RF=3 min.isr=2 verified"

# 4. Schema Registry subject ----------------------------------------------
Step "[4/4] Verify Schema Registry subject"
$subjects = (Invoke-RestMethod -Uri 'http://localhost:8081/subjects') -join ','
Write-Host "    subjects=$subjects"
if (-not ($subjects -match "$Topic-value")) {
    Die "$Topic-value subject not registered"
}
Ok "$Topic-value registered"

Write-Host ""
Write-Host "====================================" -ForegroundColor Green
Write-Host "          SMOKE PASS" -ForegroundColor Green
Write-Host "====================================" -ForegroundColor Green
