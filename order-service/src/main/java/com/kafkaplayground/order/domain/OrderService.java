package com.kafkaplayground.order.domain;

import com.kafkaplayground.common.logging.MdcConstants;
import com.kafkaplayground.events.order.OrderCreated;
import com.kafkaplayground.events.order.OrderItem;
import com.kafkaplayground.order.api.dto.CreateOrderRequest;
import com.kafkaplayground.order.api.dto.CreateOrderResponse;
import com.kafkaplayground.order.api.dto.OrderItemDto;
import com.kafkaplayground.order.kafka.OrderEventPublisher;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

  private static final Logger log = LoggerFactory.getLogger(OrderService.class);

  private final OrderRepository repository;
  private final OrderEventPublisher publisher;

  public OrderService(OrderRepository repository, OrderEventPublisher publisher) {
    this.repository = repository;
    this.publisher = publisher;
  }

  /**
   * Persists the order and publishes {@code OrderCreated}.
   *
   * <p>Day 1: direct produce immediately after persist — not yet atomic. Day 2 introduces the
   * Outbox pattern with Debezium CDC, which makes the persist + publish transactional.
   */
  @Transactional
  public CreateOrderResponse create(CreateOrderRequest request) {
    UUID orderId = UUID.randomUUID();
    Instant now = Instant.now();
    BigDecimal total = computeTotal(request.items());

    MDC.put(MdcConstants.ORDER_ID, orderId.toString());
    MDC.put(MdcConstants.CUSTOMER_ID, request.customerId().toString());
    try {
      Order order = new Order(orderId, request.customerId(), Order.Status.ACCEPTED, total, now);
      repository.save(order);

      // Avro 'string + logicalType: uuid' fields are generated as java.util.UUID,
      // so we pass the UUID instance directly — no .toString() conversion.
      OrderCreated event =
          OrderCreated.newBuilder()
              .setOrderId(orderId)
              .setCustomerId(request.customerId())
              .setItems(toAvroItems(request.items()))
              .setTotalAmount(total)
              .setCreatedAt(now)
              .setCorrelationId(currentCorrelationId())
              .build();
      publisher.publish(order.getId().toString(), event);

      log.info("Order accepted total={} items={}", total, request.items().size());
      return new CreateOrderResponse(orderId, order.getStatus().name());
    } finally {
      MDC.remove(MdcConstants.ORDER_ID);
      MDC.remove(MdcConstants.CUSTOMER_ID);
    }
  }

  private static BigDecimal computeTotal(List<OrderItemDto> items) {
    return items.stream()
        .map(i -> i.unitPrice().multiply(BigDecimal.valueOf(i.quantity())))
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  private static List<OrderItem> toAvroItems(List<OrderItemDto> items) {
    return items.stream()
        .map(
            i ->
                OrderItem.newBuilder()
                    .setSku(i.sku())
                    .setQuantity(i.quantity())
                    .setUnitPrice(i.unitPrice())
                    .build())
        .toList();
  }

  private static String currentCorrelationId() {
    String corr = MDC.get(MdcConstants.CORRELATION_ID);
    // Background tasks (no inbound request) get a fresh id rather than null —
    // OrderCreated.correlationId is non-nullable in the schema.
    return corr != null ? corr : UUID.randomUUID().toString();
  }
}
