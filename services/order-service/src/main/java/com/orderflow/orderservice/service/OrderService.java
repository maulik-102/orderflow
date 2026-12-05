package com.orderflow.orderservice.service;

import com.orderflow.orderservice.DTO.OrderItemRequestDTO;
import com.orderflow.orderservice.DTO.OrdersRequestDTO;
import com.orderflow.orderservice.DTO.OrdersResponseDTO;

import java.util.List;

public interface OrderService {

    public OrdersResponseDTO createOrder(OrdersRequestDTO orderRequest, String idempotencyKey);

    public List<OrdersResponseDTO> retrieveAllOrders();

    public OrdersResponseDTO retrieveOrderById(String orderId);

}
