package com.kafkaplayground.common.logging;

/**
 * SLF4J MDC keys used for structured JSON logging.
 *
 * <p>These keys appear as top-level fields in every JSON log line emitted by services
 * using the shared logback configuration. Names are short (the logback encoder writes
 * them verbatim) and stable (downstream log queries depend on them).
 */
public final class MdcConstants {

    public static final String CORRELATION_ID = "correlationId";
    public static final String ORDER_ID = "orderId";
    public static final String CUSTOMER_ID = "customerId";
    public static final String TRACE_ID = "traceId";
    public static final String SPAN_ID = "spanId";

    private MdcConstants() {}
}
