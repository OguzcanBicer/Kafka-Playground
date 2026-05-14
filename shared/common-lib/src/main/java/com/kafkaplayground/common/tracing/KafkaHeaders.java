package com.kafkaplayground.common.tracing;

/**
 * Canonical Kafka header names used across services.
 *
 * <p>Centralised here to prevent header-name drift between producers and consumers.
 * The W3C trace context headers ({@link #TRACEPARENT}, {@link #TRACESTATE}) are populated
 * automatically by Spring Kafka's Micrometer Observation integration when
 * {@code spring.kafka.template.observation-enabled=true}.
 */
public final class KafkaHeaders {

    /** Application-level correlation id propagated from upstream HTTP request through every event. */
    public static final String CORRELATION_ID = "correlation-id";

    /** Multi-tenant routing key. Reserved for future use. */
    public static final String TENANT_ID = "tenant-id";

    /** Numeric Avro schema version. Useful when one topic carries events from multiple schema lineages. */
    public static final String SCHEMA_VERSION = "schema-version";

    /** W3C trace context — distributed tracing parent span identifier. */
    public static final String TRACEPARENT = "traceparent";

    /** W3C trace context — vendor-specific trace state. */
    public static final String TRACESTATE = "tracestate";

    private KafkaHeaders() {}
}
