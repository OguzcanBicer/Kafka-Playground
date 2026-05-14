package com.kafkaplayground.order.kafka;

import com.kafkaplayground.common.tracing.KafkaHeaders;
import com.kafkaplayground.events.order.OrderCreated;
import com.kafkaplayground.order.config.KafkaProperties;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

@Component
public class OrderEventPublisher {

  private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

  private final KafkaTemplate<String, OrderCreated> template;
  private final String topic;

  public OrderEventPublisher(
      KafkaTemplate<String, OrderCreated> template, KafkaProperties properties) {
    this.template = template;
    this.topic = properties.topics().orderCreated();
  }

  /**
   * Publish an {@code OrderCreated} event.
   *
   * <p>The correlation id is read from the event itself (not from MDC) so that:
   *
   * <ul>
   *   <li>Outbox replay (Day 2+) keeps the original request's correlation id even though MDC is
   *       empty in the background flusher.
   *   <li>Header propagation is deterministic at the call site — no reliance on producer
   *       interceptor magic or thread-local state captured at an unspecified moment.
   * </ul>
   *
   * <p>The {@link com.kafkaplayground.common.correlation.CorrelationIdProducerInterceptor} remains
   * registered as a safety net for ad-hoc producers that don't go through this publisher, but the
   * primary path is this explicit header.
   */
  public CompletableFuture<SendResult<String, OrderCreated>> publish(
      String key, OrderCreated event) {
    ProducerRecord<String, OrderCreated> record = new ProducerRecord<>(topic, key, event);
    record
        .headers()
        .add(
            KafkaHeaders.CORRELATION_ID,
            event.getCorrelationId().getBytes(StandardCharsets.UTF_8));

    CompletableFuture<SendResult<String, OrderCreated>> future = template.send(record);
    future.whenComplete(ProducerCallbacks.logger(log, topic, key));
    return future;
  }
}
