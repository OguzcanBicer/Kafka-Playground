# Runbook

Operational shortcuts. Targets exist for both `make` (Linux/macOS) and
`.\tasks.ps1` (Windows). The Linux examples are shown; substitute
`.\tasks.ps1 <target>` on Windows.

## Stack lifecycle

```bash
make up           # build images + start all containers, wait for healthy
make ps           # show container status
make logs         # tail logs from every container
make logs-kafka-1 # tail one container's logs
make down         # stop everything; volumes preserved
make down-clean   # stop + remove volumes (full reset)
make ui           # print every useful URL
```

## Re-creating a broker

KRaft brokers refuse to join the quorum if the data dir was wiped while peers
weren't. Recover by either:

1. Wiping the named volume (`docker volume rm kafka-playground_kafka-1-data`)
   and letting the broker rejoin as a fresh node, **or**
2. `make down-clean` for a full cluster reset (development only).

## Talking to Kafka from the host

```bash
# List topics
docker exec -it kafka-1 kafka-topics --bootstrap-server kafka-1:9092 --list

# Describe a topic
docker exec -it kafka-1 kafka-topics --bootstrap-server kafka-1:9092 \
    --describe --topic orders.order.created

# Tail messages with Avro deserialiser
docker exec -it kafka-1 kafka-console-consumer \
    --bootstrap-server kafka-1:9092 \
    --topic orders.order.created \
    --from-beginning \
    --property print.headers=true \
    --property value.deserializer=io.confluent.kafka.serializers.KafkaAvroDeserializer \
    --property schema.registry.url=http://schema-registry:8081

# Consumer group lag
docker exec -it kafka-1 kafka-consumer-groups --bootstrap-server kafka-1:9092 \
    --describe --all-groups
```

## Schema Registry

```bash
# All subjects
curl -s http://localhost:8081/subjects

# Latest schema for a subject
curl -s http://localhost:8081/subjects/orders.order.created-value/versions/latest

# Compatibility setting for a subject
curl -s http://localhost:8081/config/orders.order.created-value
```

## Postgres

```bash
# psql into the order_db as the service role
docker exec -it postgres psql -U order_svc -d order_db

# List databases
docker exec -it postgres psql -U postgres -c "\l"

# Inspect Flyway history
docker exec -it postgres psql -U order_svc -d order_db -c \
    "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;"
```

## Smoke test

```bash
make smoke-test
# or:
.\tasks.ps1 smoke-test
```

Asserts: order POST → 202, event produced, topic config (p=6/RF=3/min.isr=2),
Schema Registry subject `orders.order.created-value` present.

## Trace / log debugging

- Grafana → Explore → Tempo: paste a trace id from app logs (`traceId=...`).
- Grafana → Explore → Loki: query `{service="order-service"}` and pivot to
  Tempo via the `TraceID` derived field when a `traceId=...` shows up in a
  log line.
