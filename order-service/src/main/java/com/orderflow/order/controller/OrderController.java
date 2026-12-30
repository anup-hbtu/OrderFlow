
package com.orderflow.order.controller;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.orderflow.order.dto.request.CreateOrderRequest;
import com.orderflow.order.dto.response.OrderResponse;
import com.orderflow.order.entity.Order;
import com.orderflow.order.mapper.OrderMapper;
import com.orderflow.order.service.OrderService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final OrderMapper orderMapper;

    public OrderController(
            OrderService orderService,
            OrderMapper orderMapper) {

        this.orderService = orderService;
        this.orderMapper = orderMapper;
    }

    // 1. Create a new order
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request) {

        Order order = orderService.createOrder(request);

        OrderResponse response =
                orderMapper.toOrderResponse(order);

        URI location = URI.create("/api/orders/" + response.id());

        return ResponseEntity
                .created(location)
                .body(response);
    }

    // 2. Get order by ID
    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable UUID id) {

        Order order = orderService.getOrderById(id);

        return ResponseEntity.ok(
                orderMapper.toOrderResponse(order)
        );
    }

    // 3. Get all orders
    @GetMapping
    public ResponseEntity<List<OrderResponse>> getAllOrders() {

        List<OrderResponse> responses =
                orderService.getAllOrders()
                        .stream()
                        .map(orderMapper::toOrderResponse)
                        .toList();

        return ResponseEntity.ok(responses);
    }

    // 4. Get orders by customer ID
    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<OrderResponse>> getOrdersByCustomerId(
            @PathVariable UUID customerId) {

        List<OrderResponse> responses =
                orderService.getOrdersByCustomerId(customerId)
                        .stream()
                        .map(orderMapper::toOrderResponse)
                        .toList();

        return ResponseEntity.ok(responses);
    }

    // 5. Cancel an order
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @PathVariable UUID id) {

        Order order = orderService.cancelOrder(id);

        return ResponseEntity.ok(
                orderMapper.toOrderResponse(order)
        );
    }
}
