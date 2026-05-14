package com.kafkaplayground.order.api.dto;

import java.util.UUID;

public record CreateOrderResponse(UUID orderId, String status) {}
