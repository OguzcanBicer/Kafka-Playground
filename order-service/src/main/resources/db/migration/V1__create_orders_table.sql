-- Day 1: minimal orders schema.
-- Flyway runs under the order_svc role (declared owner of order_db).

CREATE TABLE orders (
    id              UUID            PRIMARY KEY,
    customer_id     UUID            NOT NULL,
    status          VARCHAR(32)     NOT NULL,
    total_amount    NUMERIC(18, 4)  NOT NULL CHECK (total_amount >= 0),
    created_at      TIMESTAMPTZ     NOT NULL,
    version         BIGINT          NOT NULL DEFAULT 0
);

CREATE INDEX idx_orders_customer_id ON orders (customer_id);
CREATE INDEX idx_orders_created_at  ON orders (created_at DESC);
