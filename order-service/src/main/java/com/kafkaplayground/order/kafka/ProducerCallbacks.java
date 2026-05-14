package com.kafkaplayground.order.kafka;

import java.util.function.BiConsumer;
import org.slf4j.Logger;
import org.springframework.kafka.support.SendResult;

public final class ProducerCallbacks {

  private ProducerCallbacks() {}

  public static <K, V> BiConsumer<SendResult<K, V>, Throwable> logger(
      Logger log, String topic, K key) {
    return (result, throwable) -> {
      if (throwable != null) {
        log.error("Producer send failed topic={} key={}", topic, key, throwable);
        return;
      }
      var meta = result.getRecordMetadata();
      log.debug(
          "Producer send ok topic={} partition={} offset={} key={}",
          meta.topic(),
          meta.partition(),
          meta.offset(),
          key);
    };
  }
}
