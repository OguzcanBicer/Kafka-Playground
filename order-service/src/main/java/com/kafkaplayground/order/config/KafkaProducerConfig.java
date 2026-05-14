package com.kafkaplayground.order.config;

import com.kafkaplayground.common.correlation.CorrelationIdProducerInterceptor;
import com.kafkaplayground.events.order.OrderCreated;
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import io.confluent.kafka.serializers.KafkaAvroSerializer;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

@Configuration
public class KafkaProducerConfig {

  @Bean
  public ProducerFactory<String, OrderCreated> orderCreatedProducerFactory(KafkaProperties props) {
    Map<String, Object> cfg = new HashMap<>();
    // Connectivity
    cfg.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, props.bootstrapServers());
    cfg.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
    cfg.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class);
    cfg.put(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, props.schemaRegistryUrl());

    // Durability: acks=all + idempotence=true gives effectively-once at the producer.
    // Retries are deduplicated by the broker via (producerId, sequenceNumber).
    cfg.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
    cfg.put(ProducerConfig.ACKS_CONFIG, "all");
    cfg.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
    cfg.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 120_000);
    cfg.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 30_000);
    // With idempotence enabled the broker still bounds this at 5; explicit for clarity.
    cfg.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);

    // Throughput tuning — linger ms + batch size trade latency for batching.
    // lz4 is the sweet spot: ~75% of zstd compression at ~3x the speed.
    cfg.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "lz4");
    cfg.put(ProducerConfig.LINGER_MS_CONFIG, 20);
    cfg.put(ProducerConfig.BATCH_SIZE_CONFIG, 32_768);

    // Propagate MDC correlation-id onto every outbound record as a header.
    cfg.put(
        ProducerConfig.INTERCEPTOR_CLASSES_CONFIG,
        CorrelationIdProducerInterceptor.class.getName());

    return new DefaultKafkaProducerFactory<>(cfg);
  }

  @Bean
  public KafkaTemplate<String, OrderCreated> orderCreatedKafkaTemplate(
      ProducerFactory<String, OrderCreated> factory) {
    KafkaTemplate<String, OrderCreated> template = new KafkaTemplate<>(factory);
    // Enables Micrometer Observation around send(); the W3C 'traceparent' header
    // is injected automatically so consumer-side traces stitch onto producer spans.
    template.setObservationEnabled(true);
    return template;
  }
}
