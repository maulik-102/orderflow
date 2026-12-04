package com.orderflow.orderservice.service.impl;

import com.orderflow.orderservice.DTO.OrdersResponseDTO;
import com.orderflow.orderservice.service.OrderService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class OrderServiceImpl implements OrderService {

    @Override
    public OrdersResponseDTO createOrder(com.orderflow.orderservice.DTO.OrdersRequestDTO orderRequest) {
        return new OrdersResponseDTO();
    }

    @Override
    public List<OrdersResponseDTO> retrieveAllOrders() {
        return null;
    }

    @Override
    public OrdersResponseDTO retrieveOrderById(String orderId) {
        return null;
    }
}
