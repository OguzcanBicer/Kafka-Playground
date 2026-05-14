package com.kafkaplayground.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed binding for {@code app.kafka.*} application properties.
 *
 * <p>Profile-driven values come from {@code application-{local,docker}.yml} and are injected here
 * rather than at multiple {@code @Value} sites — single source of truth.
 */
@ConfigurationProperties(prefix = "app.kafka")
public record KafkaProperties(String bootstrapServers, String schemaRegistryUrl, Topics topics) {

  public record Topics(String orderCreated) {}
}
