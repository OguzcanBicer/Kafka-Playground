# Kafka Concepts — Where & Why

Maps the Kafka concepts used in this repo to the file that implements them
and the rationale behind the design choice. Updated as each day's work lands.

---

## Day 1 — Infrastructure & Skeleton

### Cluster & Infra

| Concept | File(s) | Why this choice |
|---|---|---|
| 3-broker KRaft cluster (combined controller + broker) | `docker-compose.yml` | KRaft is GA on CP 7.6+ and eliminates the ZooKeeper coordination burden. Combined mode is correct for a laptop-scale learning cluster; dedicated controllers add complexity without proportional value here. |
| Replication factor 3, `min.insync.replicas=2` | `docker-compose.yml` (`KAFKA_DEFAULT_REPLICATION_FACTOR`, `KAFKA_MIN_INSYNC_REPLICAS`) + `KafkaTopicsConfig.java` | RF=3 survives one broker loss; min.isr=2 means producers with `acks=all` fail fast if quorum can't be maintained — no silent data loss. |
| Fixed `CLUSTER_ID` | `docker-compose.yml` (`x-kafka-common-env`) | KRaft brokers must agree on a cluster id; auto-generation per broker → quorum never forms. Hardcoding makes the stack reproducible. |
| Dual listeners (internal vs external) | `docker-compose.yml` | `PLAINTEXT://kafka-N:9092` for container-to-container, `EXTERNAL://localhost:1909N` for host apps (bootRun). Profile-based app config (`local` vs `docker`) selects the right one. |
| Schema Registry with `FULL_TRANSITIVE` | `docker-compose.yml` (`SCHEMA_REGISTRY_SCHEMA_COMPATIBILITY_LEVEL`) | Strictest sane default — reads + writes stay compatible across every historical version. Per-subject overrides remain possible when relaxing a specific lineage. |
| Kafka Connect with Debezium PG pre-installed | `infrastructure/connect/Dockerfile` | Pulls `debezium-connector-postgres-3.5.0.Final-plugin.tar.gz` from Maven Central. Image is reproducible and version-pinned; no host-side prerequisites. |
| Postgres with `wal_level=logical` from day 1 | `docker-compose.yml` (`command:`) | Debezium logical decoding needs `wal_level=logical`. Setting it Day 1 means Day 2 CDC work doesn't need a volume wipe. |
| Per-service database + role | `infrastructure/postgres/init/01-init-databases.sh` | `order_db`, `inventory_db`, etc. — each service has its own DB and login role. `debezium` role created upfront with `REPLICATION` privilege. |
| Topic-as-code | `order-service/.../config/KafkaTopicsConfig.java` | `NewTopic` beans declare topics in source. Spring Boot's `KafkaAdmin` reconciles them at startup (idempotent). |

### Producer (Day 1 baseline; refined further on Days 2-6)

| Concept | Where | Why |
|---|---|---|
| `enable.idempotence=true` | `KafkaProducerConfig.java` | Broker deduplicates retries via `(producerId, sequenceNumber)` — no duplicate writes on producer crash + retry. |
| `acks=all` | `KafkaProducerConfig.java` | Combined with `min.insync.replicas=2`: every successful ack means at least two replicas have the record. |
| `retries=MAX_VALUE`, `delivery.timeout.ms=120s` | `KafkaProducerConfig.java` | Bounded by total delivery timeout instead of retry count — clearer semantics than `retries=N`. |
| `max.in.flight.requests.per.connection=5` | `KafkaProducerConfig.java` | Idempotent producers safely preserve ordering up to 5 in-flight requests since Kafka 1.1. |
| `compression.type=lz4` | `KafkaProducerConfig.java` + topic-level `compression.type=producer` | Roughly 75 % of zstd's compression ratio at ~3× the speed. Topic uses `producer` to preserve whatever the client sent. |
| `linger.ms=20`, `batch.size=32KB` | `KafkaProducerConfig.java` | Trades a bounded 20 ms latency for batching that materially raises throughput. |
| Custom producer interceptor | `shared/common-lib/.../correlation/CorrelationIdProducerInterceptor.java` | Reads SLF4J MDC `correlationId` and writes it onto every outbound record as the `correlation-id` header. |
| Micrometer Observation enabled on `KafkaTemplate` | `KafkaProducerConfig.java` (`setObservationEnabled(true)`) | Auto-injects W3C `traceparent` so consumer spans stitch under producer spans in Tempo. |
| Async send + callback | `OrderEventPublisher.java`, `ProducerCallbacks.java` | `CompletableFuture<SendResult>` with success/failure callback; no thread blocks on send. |

### Schema management

| Concept | Where | Why |
|---|---|---|
| Avro specific records (generated POJOs) | `shared/schemas/src/main/avro/...` + `build-logic/.../avro-conventions.gradle.kts` | davidmc24 Avro plugin generates type-safe POJOs at build time. `stringType=String`, `fieldVisibility=PRIVATE`, no setters. |
| Decimal logical type for money | `shared/schemas/.../OrderCreated.avsc` (`unitPrice`, `totalAmount`) | `bytes + logicalType: decimal(18, 4)` → `java.math.BigDecimal`. Never use `double`/`float` for currency. |
| UUID logical type for ids | same file (`orderId`, `customerId`) | Generated as `java.util.UUID` — caller passes the UUID instance, no `toString()` boilerplate. |
| Timestamp-millis logical type | same file (`createdAt`) | Generated as `java.time.Instant`. |

### Reliability & correlation

| Concept | Where | Why |
|---|---|---|
| Correlation id propagation (HTTP → MDC → Kafka headers) | `CorrelationIdFilter.java` (servlet) + `CorrelationIdProducerInterceptor.java` (Kafka) | Single id flows from inbound request → every log line → every produced record. Filter uses `OncePerRequestFilter` (no duplicate trigger on forward/include) and clears MDC in `finally` (no thread-pool leak). |

### Observability

| Concept | Where | Why |
|---|---|---|
| Metrics: Micrometer → Prometheus | `build-logic/.../spring-boot-conventions.gradle.kts` (auto-added) + Spring Boot Actuator | Pull-model scraping (Prometheus → app `/actuator/prometheus`). Survives Prometheus restarts. |
| Tracing: OpenTelemetry → Tempo via Collector | `application.yml` (`management.otlp.tracing.endpoint`) + `infrastructure/otel/otel-collector.yml` | OTel Collector is a single ingest endpoint for all apps; swapping the trace backend (Tempo → Jaeger) becomes a collector-config change, not an app change. |
| Logs: structured JSON via Logstash encoder | `logback-spring.xml` + `logstash-logback-encoder` | Default console output for IDE runs (human-readable); the `docker`/`prod` profile flips root to a JSON appender that Loki ingests. |
| Cross-signal navigation (metric ↔ trace ↔ log) | `infrastructure/grafana/provisioning/datasources/datasources.yml` | Prometheus exemplars → Tempo, Tempo spans → Loki (`tracesToLogsV2`), Loki regex → Tempo (`derivedFields`). |

### Operational

| Concept | Where | Why |
|---|---|---|
| Graceful shutdown | `application.yml` (`server.shutdown: graceful`) | In-flight HTTP requests + Kafka sends drain before JVM exits. |
| Liveness & readiness probes | `application.yml` (`management.endpoint.health.probes.enabled`) | Spring Boot exposes `/actuator/health/liveness` + `/health/readiness` once `probes.enabled=true`. |
| Optimistic locking on aggregates | `Order.java` (`@Version`) | Saga compensations (Day 4) will write concurrently — version check avoids long-held pessimistic locks. |
| `open-in-view: false` | `application.yml` | Default `true` keeps a JPA session open across the response render — hides N+1s and ties up the connection pool. Production-grade default is `false`. |
| Flyway-managed schema | `order-service/.../db/migration/V1__create_orders_table.sql`, `V2__create_outbox_table.sql` | V2 lands on Day 1 even though it stays empty — Day 2 outbox work doesn't need a baseline reset. |
| `spring.kafka.admin.fail-fast: true` | `application.yml` | Boot crashes immediately when Kafka is unreachable; no 30-second AdminClient timeout dance with confusing warnings. |

### Smoke test

`scripts/smoke-test.sh` + `.ps1` POST an order, consume the resulting event,
assert topic config (partitions=6, RF=3, min.isr=2), and verify the
`orders.order.created-value` subject exists in Schema Registry.

### Day 1 — Known Issues (deferred to Day 2)

**Kafka record header `correlation-id` is not populated on outbound records.**

What works today: the correlation id flows from the inbound HTTP header
(`X-Correlation-Id`) → `CorrelationIdFilter` → SLF4J MDC → log lines →
`OrderService` reads MDC → `OrderCreated.correlationId` Avro field. Consumers
can recover the id from the **event payload** (`event.getCorrelationId()`).

What doesn't work yet: the same id should also appear on the Kafka record as
the `correlation-id` header. Both `correlation-id` and W3C `traceparent`
headers come back null at the consumer, which strongly suggests the
`KafkaTemplate<String, OrderCreated>` bean we register in `KafkaProducerConfig`
(with `setObservationEnabled(true)` and `INTERCEPTOR_CLASSES_CONFIG`) is not
the bean autowired into `OrderEventPublisher`. The most likely culprit is
Spring Boot Kafka autoconfig's default raw-generic `KafkaTemplate<?, ?>`
winning bean resolution.

Why we defer: Day 2 replaces the direct `KafkaTemplate.send()` path with the
Outbox pattern (transactional persist into the `outbox` table) plus Debezium
CDC. The publish path is rebuilt from scratch — including how trace/correlation
headers are derived (Debezium SMTs vs. application code) — so any fix landed
on Day 1's direct-send code is throwaway.

Triage planned for the first 15 minutes of Day 2:
1. Add `log.debug("Outbound headers={}", record.headers());` to
   `OrderEventPublisher.publish()` to confirm what the publisher sees.
2. Boot order-service with `--debug` and inspect the auto-configuration report
   for `KafkaTemplate` — ours or Spring Boot's?
3. Either rename our bean to `kafkaTemplate` + `@Primary`, **or** delete the
   custom factory/template entirely and drive everything from `spring.kafka.*`
   properties (idempotence, acks, lz4, observation-enabled, interceptor.classes).
   The second path is the cleaner long-term answer.

---

## Day 2 — Avro, Outbox, Transactional Producer (planned)

_(empty until implemented)_

## Day 3 — Inventory + Payment + Saga (planned)

_(empty until implemented)_

## Day 4 — DLQ, Retry, Resilience (planned)

_(empty until implemented)_

## Day 5 — Kafka Streams (Analytics) (planned)

_(empty until implemented)_

## Day 6 — Security, Observability, Load Test (planned)

_(empty until implemented)_

## Day 7 — Chaos, Testing, Documentation (planned)

_(empty until implemented)_
