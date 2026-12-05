package com.orderflow.orderservice.service.impl;

import com.orderflow.orderservice.DTO.OrderItemRequestDTO;
import com.orderflow.orderservice.DTO.OrdersRequestDTO;
import com.orderflow.orderservice.constants.OrderStatus;
import com.orderflow.orderservice.entity.Orders;
import com.orderflow.orderservice.entity.OutboxEvent;
import com.orderflow.orderservice.mapper.OrdersResponseMapper;
import com.orderflow.orderservice.repository.OrdersRepository;
import com.orderflow.orderservice.repository.OutboxEventRepository;
import com.orderflow.orderservice.service.OrderSubmissionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderServiceImplTest {

    private OrdersRepository ordersRepository;
    private OutboxEventRepository outboxEventRepository;
    private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        ordersRepository = mock(OrdersRepository.class);
        outboxEventRepository = mock(OutboxEventRepository.class);
        OrdersResponseMapper mapper = new OrdersResponseMapper();
        OrderSubmissionService submissionService = new OrderSubmissionService(
                ordersRepository, outboxEventRepository, mapper, new ObjectMapper().findAndRegisterModules());
        orderService = new OrderServiceImpl(ordersRepository, mapper, submissionService);
    }

    @Test
    void createOrderPersistsItemsAndReturnsCalculatedTotal() {
        when(ordersRepository.findByIdempotencyKey("request-1")).thenReturn(Optional.empty());
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = orderService.createOrder(new OrdersRequestDTO("customer-1", List.of(
                new OrderItemRequestDTO("product-1", "Product 1", 2, 12.50),
                new OrderItemRequestDTO("product-2", "Product 2", 1, 5.25)
        )), "request-1");

        assertEquals(OrderStatus.PENDING, response.getOrderStatus());
        assertEquals(30.25, response.getTotal());
        assertEquals(2, response.getItems().size());
        assertEquals(25.0, response.getItems().get(0).getTotalPrice());
        assertEquals("customer-1", response.getCustomerId());
        org.mockito.Mockito.verify(outboxEventRepository).save(any(OutboxEvent.class));
    }

    @Test
    void retrieveOrderByIdReturnsOrder() {
        UUID orderId = UUID.randomUUID();
        Orders order = new Orders();
        order.setId(orderId);
        order.setCustomerId("customer-1");
        order.setIdempotencyKey("existing");
        order.setRequestHash("hash");
        order.setStatus(OrderStatus.PENDING);
        order.setTotal(new BigDecimal("14.00"));
        when(ordersRepository.findById(orderId)).thenReturn(Optional.of(order));

        var response = orderService.retrieveOrderById(orderId.toString());

        assertEquals(orderId, response.getOrderId());
        assertEquals("customer-1", response.getCustomerId());
        assertEquals(OrderStatus.PENDING, response.getOrderStatus());
        assertEquals(14.0, response.getTotal());
    }

    @Test
    void retrieveOrderByIdRejectsInvalidUuid() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.retrieveOrderById("not-a-uuid")
        );

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void retrieveOrderByIdReturnsNotFoundWhenOrderDoesNotExist() {
        UUID orderId = UUID.randomUUID();
        when(ordersRepository.findById(orderId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.retrieveOrderById(orderId.toString())
        );

        assertEquals(404, exception.getStatusCode().value());
    }
}
