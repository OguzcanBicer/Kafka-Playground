package com.kafkaplayground.order.config;

import java.util.Map;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Topic-as-code. {@code KafkaAdmin} (provided by Spring Boot's Kafka autoconfig) creates these
 * topics on startup if they don't exist — idempotent.
 *
 * <p>Day 1 publishes only {@code orders.order.created}; more topics arrive Day 2+ (saga steps,
 * retries, DLQs).
 */
@Configuration
public class KafkaTopicsConfig {

  private static final int PARTITIONS = 6;
  private static final short REPLICAS = 3;
  private static final long SEVEN_DAYS_MS = 7L * 24 * 60 * 60 * 1000;

  @Bean
  public NewTopic ordersOrderCreated() {
    return TopicBuilder.name("orders.order.created")
        .partitions(PARTITIONS)
        .replicas(REPLICAS)
        .configs(
            Map.of(
                TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, "2",
                TopicConfig.RETENTION_MS_CONFIG, String.valueOf(SEVEN_DAYS_MS),
                // "producer" preserves whatever compression the producer set.
                TopicConfig.COMPRESSION_TYPE_CONFIG, "producer"))
        .build();
  }
}
