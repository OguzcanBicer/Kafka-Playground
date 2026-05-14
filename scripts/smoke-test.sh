#!/usr/bin/env bash
# End-to-end smoke test:
#   1. POST a sample order to order-service
#   2. Verify the OrderCreated event landed on `orders.order.created`
#   3. Verify the topic config (partitions, RF, min.insync.replicas)
#   4. Verify Schema Registry has the value subject registered
#
# Prerequisites:
#   - `make up` is green (Kafka + Schema Registry + Postgres + Kafka UI healthy)
#   - order-service is running on http://localhost:8090 (./gradlew :order-service:bootRun)
#   - `curl` and `jq` are on PATH

set -euo pipefail

ORDER_PORT="${ORDER_PORT:-8090}"
TOPIC="orders.order.created"
CUSTOMER_ID="11111111-1111-1111-1111-111111111111"
CORRELATION_ID="smoke-$(date +%s)"

red()    { printf '\033[31m%s\033[0m\n' "$*"; }
green()  { printf '\033[32m%s\033[0m\n' "$*"; }
yellow() { printf '\033[33m%s\033[0m\n' "$*"; }

# 1. POST order ------------------------------------------------------------
yellow "[1/4] POST /orders (correlation-id=${CORRELATION_ID})"

RESPONSE=$(curl -fsS -X POST "http://localhost:${ORDER_PORT}/orders" \
    -H 'Content-Type: application/json' \
    -H "X-Correlation-Id: ${CORRELATION_ID}" \
    -d '{
        "customerId": "'"${CUSTOMER_ID}"'",
        "items": [
            { "sku": "SKU-001", "quantity": 2, "unitPrice": 49.90 },
            { "sku": "SKU-002", "quantity": 1, "unitPrice": 120.00 }
        ]
    }')

ORDER_ID=$(echo "$RESPONSE" | jq -r '.orderId')
STATUS=$(echo "$RESPONSE" | jq -r '.status')
echo "    orderId=${ORDER_ID} status=${STATUS}"
[ "$STATUS" = "ACCEPTED" ] || { red "expected status=ACCEPTED, got ${STATUS}"; exit 1; }

# 2. Consume event ---------------------------------------------------------
yellow "[2/4] Consume one message from ${TOPIC}"

# Give the producer a moment to flush (lz4 batching + linger.ms=20).
sleep 1

# kafka-avro-console-consumer ships in the cp-schema-registry image — its
# classpath already has the Avro deserializer + Schema Registry client. The
# cp-kafka image does not.
# Scan the entire topic with a time budget — we need to find THIS run's order,
# which may not be the oldest record in the topic (previous test runs land
# earlier records). print.key=false to skip Avro-deserialization of the
# String-encoded key.
CONSUMED=$(docker exec schema-registry kafka-avro-console-consumer \
    --bootstrap-server kafka-1:9092 \
    --topic "${TOPIC}" \
    --from-beginning \
    --timeout-ms 8000 \
    --property print.key=false \
    --property print.headers=true \
    --property schema.registry.url=http://schema-registry:8081 \
    2>/dev/null || true)

LINES=$(echo "${CONSUMED}" | wc -l)
echo "    scanned ${LINES} lines from topic"

# Match correlationId inside the Avro value payload (filled by OrderService
# from MDC). The record header `correlation-id` is expected to carry the same
# value too, but that path is currently broken — see docs/KAFKA_CONCEPTS.md
# "Day 1 — Known Issues" — and will be redone during Day 2 outbox + Debezium.
if ! echo "${CONSUMED}" | grep -q "\"correlationId\":\"${CORRELATION_ID}\""; then
    yellow "    --- consumer output (last 30 lines) ---"
    echo "${CONSUMED}" | tail -n 30 | sed 's/^/    /'
    red "correlationId=${CORRELATION_ID} not found in any event payload"
    exit 1
fi
green "    event payload carries correlationId=${CORRELATION_ID}"

# 3. Topic config ----------------------------------------------------------
yellow "[3/4] Verify topic config"

DESC=$(docker exec kafka-1 kafka-topics --bootstrap-server kafka-1:9092 \
    --describe --topic "${TOPIC}")
echo "${DESC}" | sed 's/^/      /'

echo "${DESC}" | grep -q "PartitionCount: 6"    || { red "expected PartitionCount=6";    exit 1; }
echo "${DESC}" | grep -q "ReplicationFactor: 3" || { red "expected ReplicationFactor=3"; exit 1; }
echo "${DESC}" | grep -q "min.insync.replicas=2" || { red "expected min.insync.replicas=2"; exit 1; }
green "    partitions=6 RF=3 min.isr=2 verified"

# 4. Schema Registry -------------------------------------------------------
yellow "[4/4] Verify Schema Registry subject"

SUBJECTS=$(curl -fsS http://localhost:8081/subjects)
echo "    subjects=${SUBJECTS}"
echo "${SUBJECTS}" | grep -q "${TOPIC}-value" \
    || { red "${TOPIC}-value subject not registered"; exit 1; }
green "    ${TOPIC}-value registered"

green ""
green "===================================="
green "          SMOKE PASS"
green "===================================="
