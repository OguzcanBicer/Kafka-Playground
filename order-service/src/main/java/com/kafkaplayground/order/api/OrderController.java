package com.kafkaplayground.order.api;

import com.kafkaplayground.order.api.dto.CreateOrderRequest;
import com.kafkaplayground.order.api.dto.CreateOrderResponse;
import com.kafkaplayground.order.domain.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders")
public class OrderController {

  private final OrderService orderService;

  public OrderController(OrderService orderService) {
    this.orderService = orderService;
  }

  @PostMapping
  public ResponseEntity<CreateOrderResponse> create(
      @Valid @RequestBody CreateOrderRequest request) {
    CreateOrderResponse response = orderService.create(request);
    return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
  }
}
