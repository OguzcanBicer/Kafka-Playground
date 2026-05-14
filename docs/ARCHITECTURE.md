# Architecture

Detailed architecture lives here as the project grows. As of Day 1 only the
order-service is wired end-to-end; Days 2-7 will fill in inventory, payment,
shipping, notification, analytics, and the saga orchestration that ties them
together.

## Day 1 snapshot

```
┌────────────────────────────────────────────────────────────────┐
│                      HTTP client (curl/k6)                     │
└───────────────────────────┬────────────────────────────────────┘
                            │ POST /orders
                            ▼
┌────────────────────────────────────────────────────────────────┐
│                      order-service (8090)                      │
│   REST → JPA save → KafkaTemplate.send(OrderCreated)           │
│   - Flyway migrations: orders, outbox (empty on day 1)         │
│   - Producer: idempotent, acks=all, lz4, OTel-traced           │
└───┬────────────────────────────────────────────────────────┬───┘
    │                                                        │
    │ JDBC                                                   │ Avro
    ▼                                                        ▼
┌──────────────┐                              ┌────────────────────────┐
│  postgres    │                              │  kafka-1/2/3 (KRaft)   │
│  order_db    │                              │  RF=3 min.isr=2        │
└──────────────┘                              └──────────┬─────────────┘
                                                         │
                                                         ▼
                                              ┌────────────────────────┐
                                              │  schema-registry       │
                                              │  FULL_TRANSITIVE       │
                                              └────────────────────────┘
```

## Target architecture (Day 7)

By the end of Day 7 the system will run a six-service saga around the order
lifecycle, all coordinated through Kafka:

```
                    ┌──────────────────────────────────────┐
                    │           order-service              │
                    │  (REST + Outbox + Saga Orchestrator) │
                    └─────────────────┬────────────────────┘
                                      │ (Debezium CDC)
        ┌─────────────────────────────▼─────────────────────────────┐
        │                     KAFKA CLUSTER                          │
        │  3 brokers (KRaft) + Schema Registry + Kafka Connect      │
        │  + Kafka UI                                               │
        └─┬──────────┬──────────┬──────────┬──────────┬────────────┘
          │          │          │          │          │
    ┌─────▼────┐ ┌──▼─────┐ ┌──▼────┐ ┌──▼──────┐ ┌─▼──────────────┐
    │inventory │ │payment │ │shipping│ │notif.   │ │analytics       │
    │service   │ │service │ │service │ │service  │ │(Kafka Streams) │
    └──────────┘ └────────┘ └────────┘ └─────────┘ └────────────────┘
```

**Saga flow (orchestration):**

```
OrderCreated → InventoryReserved → PaymentProcessed → ShippingScheduled → OrderCompleted
                     │                    │                  │
                     │ fail               │ fail             │ fail
                     ▼                    ▼                  ▼
              OrderCancelled        InventoryReleased   PaymentRefunded
                                    OrderCancelled      InventoryReleased
                                                        OrderCancelled
```

Sequence diagrams for each saga step land in this document as the
corresponding service ships.
