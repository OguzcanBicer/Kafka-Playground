# kafka-playground

A small e-commerce order processing system that exercises Kafka in depth:
KRaft clustering, Avro + Schema Registry, the Outbox pattern with Debezium
CDC, transactional producers, saga orchestration with compensating
transactions, DLQ + tiered retry topics, Kafka Streams (windowing, joins,
interactive queries), observability (metrics + tracing + logs), load testing,
and chaos testing.

Architecture, Kafka feature index, and operational details live in
[`docs/`](./docs).

## Stack

| Layer          | Choice |
|----------------|--------|
| Language       | Java 17 (Temurin) |
| Framework      | Spring Boot 3.5.x |
| Kafka          | Confluent Platform 7.8.3 (Kafka 3.8, KRaft) |
| Schema mgmt    | Confluent Schema Registry + Avro (`FULL_TRANSITIVE`) |
| CDC            | Debezium 3.5 Postgres connector |
| Persistence    | PostgreSQL 16, Flyway, Spring Data JPA |
| Build          | Gradle 8.10 (Kotlin DSL) + composite `build-logic` |
| Observability  | Micrometer → Prometheus, OpenTelemetry → Tempo, JSON logs → Loki |
| Test           | JUnit 5, Testcontainers, AssertJ, Awaitility |
| Container UI   | kafbat Kafka UI (Provectus fork) |

## Quick start

Prerequisites: Docker Desktop, Java 17 (Temurin recommended), IntelliJ IDEA
(or any IDE that supports Gradle composite builds).

```powershell
# 1. Bring the whole stack up: 3-broker Kafka, Schema Registry, Connect,
#    Kafka UI, Postgres + Prometheus, Grafana, Tempo, Loki, OTel Collector.
.\tasks.ps1 up

# 2. Run order-service on the host (port 8090).
.\gradlew :order-service:bootRun

# 3. Hit the smoke test in another shell.
.\tasks.ps1 smoke-test
```

Linux/macOS equivalent uses `make` — `make up`, `make smoke-test`, etc. Both
wrappers call the same `docker compose` files.

Useful URLs:

| URL | What |
|-----|------|
| http://localhost:8080 | Kafka UI |
| http://localhost:8081/subjects | Schema Registry |
| http://localhost:8083/connectors | Kafka Connect REST |
| http://localhost:8090/actuator/health | order-service liveness |
| http://localhost:8090/actuator/prometheus | order-service metrics |
| http://localhost:3000 | Grafana (admin/admin) |
| http://localhost:9090 | Prometheus |
| http://localhost:3200 | Tempo HTTP |
| http://localhost:3100 | Loki |

## Repository layout

```
kafka-playground/
├── build-logic/                # composite build — convention plugins
├── shared/
│   ├── schemas/                # Avro schemas (.avsc) per bounded context
│   └── common-lib/             # cross-cutting library (correlation, tracing, MDC)
├── order-service/              # REST + outbox + saga orchestrator
├── inventory-service/          # stock reservation/release
├── payment-service/            # payment + refund simulation
├── shipping-service/           # shipping scheduling
├── notification-service/       # email/SMS simulation
├── analytics-service/          # Kafka Streams aggregations + interactive queries
├── infrastructure/             # docker-compose-consumed configs
├── docker-compose.yml          # core infra
├── docker-compose.observability.yml
├── scripts/smoke-test.{sh,ps1}
└── docs/                       # ARCHITECTURE, KAFKA_CONCEPTS, RUNBOOK
```

## Documentation

- [`docs/KAFKA_CONCEPTS.md`](./docs/KAFKA_CONCEPTS.md) — the Kafka features
  used and where each lives in the codebase
- [`docs/ARCHITECTURE.md`](./docs/ARCHITECTURE.md) — system architecture +
  sequence diagrams (sagas)
- [`docs/RUNBOOK.md`](./docs/RUNBOOK.md) — common operational commands

## Notes

- The project originally targeted Spring Boot **3.2.x**; pinned to **3.5.14**
  instead since 3.2.x went EOL in December 2024.
- The Kafka UI image is the maintained kafbat fork (`ghcr.io/kafbat/kafka-ui`),
  not the archived Provectus image.
- All credentials in `docker-compose*.yml` and `infrastructure/postgres/init/`
  are placeholders for local development only — never reuse outside this repo.

## License

[MIT](./LICENSE)
