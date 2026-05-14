package com.kafkaplayground.common.correlation;

import com.kafkaplayground.common.logging.MdcConstants;
import com.kafkaplayground.common.tracing.KafkaHeaders;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerInterceptor;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.slf4j.MDC;

/**
 * Kafka producer interceptor that copies the current MDC correlation id onto the outgoing
 * record as a {@code correlation-id} header.
 *
 * <p>If the record already carries a {@code correlation-id} header it is left untouched —
 * callers may set explicit values for retries, replays, or outbox-driven publishing.
 * Otherwise the value comes from SLF4J MDC keyed by {@code correlationId}; when MDC is
 * empty (e.g., background scheduled tasks) the header is omitted.
 *
 * <p>Wire via the producer property
 * {@code interceptor.classes=com.kafkaplayground.common.correlation.CorrelationIdProducerInterceptor}.
 */
public class CorrelationIdProducerInterceptor<K, V> implements ProducerInterceptor<K, V> {

    @Override
    public ProducerRecord<K, V> onSend(ProducerRecord<K, V> record) {
        if (record.headers().lastHeader(KafkaHeaders.CORRELATION_ID) != null) {
            return record;
        }
        String correlationId = MDC.get(MdcConstants.CORRELATION_ID);
        if (correlationId != null && !correlationId.isBlank()) {
            record.headers()
                    .add(KafkaHeaders.CORRELATION_ID, correlationId.getBytes(StandardCharsets.UTF_8));
        }
        return record;
    }

    @Override
    public void onAcknowledgement(RecordMetadata metadata, Exception exception) {
        // No-op — delivery confirmation/failure is observed via ProducerListener at the template level.
    }

    @Override
    public void close() {
        // No resources to release.
    }

    @Override
    public void configure(Map<String, ?> configs) {
        // No external configuration required.
    }
}
