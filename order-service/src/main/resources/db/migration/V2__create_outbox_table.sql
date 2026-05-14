-- Day 2 preparation: outbox table for transactional Kafka publishing via Debezium CDC.
-- Schema lands on Day 1 so the migration baseline is stable; rows arrive Day 2 when
-- OrderService starts writing here instead of producing directly to Kafka.

CREATE TABLE outbox (
    id              UUID            PRIMARY KEY,
    aggregate_type  VARCHAR(64)     NOT NULL,
    aggregate_id    UUID            NOT NULL,
    event_type      VARCHAR(128)    NOT NULL,
    payload         BYTEA           NOT NULL,   -- Avro-serialised event body
    schema_id       INTEGER         NOT NULL,   -- Schema Registry id for the payload
    correlation_id  VARCHAR(128),
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_aggregate  ON outbox (aggregate_type, aggregate_id);
CREATE INDEX idx_outbox_created_at ON outbox (created_at);
