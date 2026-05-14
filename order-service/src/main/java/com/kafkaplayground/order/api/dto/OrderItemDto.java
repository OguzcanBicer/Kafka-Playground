package com.kafkaplayground.order.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record OrderItemDto(
    @NotBlank(message = "sku is required") String sku,
    @Positive(message = "quantity must be positive") int quantity,
    @Positive(message = "unitPrice must be positive") BigDecimal unitPrice) {}
