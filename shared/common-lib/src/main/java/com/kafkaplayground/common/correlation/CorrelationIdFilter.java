package com.kafkaplayground.common.correlation;

import com.kafkaplayground.common.logging.MdcConstants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Establishes a per-request correlation id and propagates it via three channels:
 *
 * <ul>
 *   <li>SLF4J MDC (key {@code correlationId}) — flows into every log line via the JSON encoder.
 *   <li>{@code X-Correlation-Id} response header — clients can echo it back to support.
 *   <li>{@link CorrelationIdProducerInterceptor} which copies the MDC value onto outbound
 *       Kafka record headers.
 * </ul>
 *
 * <p>If the inbound request carries {@code X-Correlation-Id} it is reused (request chaining
 * across services); otherwise a fresh UUID is generated. The MDC entry is cleared in a
 * {@code finally} block so that thread-pool reuse cannot leak the id into unrelated requests.
 */
public class CorrelationIdFilter extends OncePerRequestFilter implements Ordered {

    public static final String HEADER_NAME = "X-Correlation-Id";

    /** Run before any other application filter so all downstream logs carry the correlation id. */
    private static final int ORDER = Ordered.HIGHEST_PRECEDENCE + 10;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String correlationId = resolveCorrelationId(request);
        MDC.put(MdcConstants.CORRELATION_ID, correlationId);
        response.setHeader(HEADER_NAME, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MdcConstants.CORRELATION_ID);
        }
    }

    private static String resolveCorrelationId(HttpServletRequest request) {
        String inbound = request.getHeader(HEADER_NAME);
        if (inbound != null && !inbound.isBlank()) {
            return inbound;
        }
        return UUID.randomUUID().toString();
    }

    @Override
    public int getOrder() {
        return ORDER;
    }
}
