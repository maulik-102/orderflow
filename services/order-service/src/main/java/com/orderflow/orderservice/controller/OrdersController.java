package com.orderflow.orderservice.controller;

import com.orderflow.orderservice.DTO.OrdersRequestDTO;
import com.orderflow.orderservice.DTO.OrdersResponseDTO;
import com.orderflow.orderservice.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

@RestController("/orders")
public class OrdersController {

    private final OrderService orderService;

    public OrdersController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ResponseEntity<List<OrdersResponseDTO>> getAllOrders() {
        List<OrdersResponseDTO> orders = orderService.retrieveAllOrders();
        return ResponseEntity.ok().body(orders);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrdersResponseDTO> getOrderById(@PathVariable String orderId) {
        OrdersResponseDTO orderResponse = orderService.retrieveOrderById(orderId);
        return ResponseEntity.ok().body(orderResponse);
    }

    @PostMapping
    public ResponseEntity<OrdersResponseDTO> createOrder(@RequestBody OrdersRequestDTO orderRequest) {
        {
            OrdersResponseDTO response = orderService.createOrder(orderRequest);
            return ResponseEntity.ok().body(response);
        }
        
    }

}