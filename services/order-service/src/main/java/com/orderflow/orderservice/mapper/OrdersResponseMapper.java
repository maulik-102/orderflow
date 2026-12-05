package com.orderflow.orderservice.mapper;

import com.orderflow.orderservice.DTO.OrderItemResponseDTO;
import com.orderflow.orderservice.DTO.OrdersResponseDTO;
import com.orderflow.orderservice.entity.Orders;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.stream.Collectors;

@Component
public class OrdersResponseMapper {

    public OrdersResponseDTO toDTO(Orders orders) {
        OrdersResponseDTO ordersResponseDTO = new OrdersResponseDTO();
        ordersResponseDTO.setOrderId(orders.getId());
        ordersResponseDTO.setCustomerId(orders.getCustomerId());
        ordersResponseDTO.setOrderStatus(orders.getStatus());
        ordersResponseDTO.setRejectionReason(orders.getRejectionReason());
        ordersResponseDTO.setTotal(orders.getTotal().doubleValue());
        ordersResponseDTO.setCreatedAt(orders.getCreatedAt() == null ? null : orders.getCreatedAt().toString());
        ordersResponseDTO.setUpdatedAt(orders.getUpdatedAt() == null ? null : orders.getUpdatedAt().toString());
        ordersResponseDTO.setItems(orders.getItems().stream().map(item -> {
            OrderItemResponseDTO itemResponseDTO = new OrderItemResponseDTO();
            itemResponseDTO.setProductId(item.getItemId());
            itemResponseDTO.setQuantity(item.getQuantity());
            itemResponseDTO.setProductName(item.getItemName());
            itemResponseDTO.setUnitPrice(item.getUnitPrice().doubleValue());
            itemResponseDTO.setTotalPrice(item.getUnitPrice()
                    .multiply(BigDecimal.valueOf(item.getQuantity()))
                    .doubleValue());
            return itemResponseDTO;
        }).collect(Collectors.toList()));
        return ordersResponseDTO;
    }
}
