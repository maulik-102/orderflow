package com.orderflow.orderservice.DTO;

import java.util.List;

public class OrdersRequestDTO {

    private String customerId;
    private List<OrderItemRequestDTO> items;

    public String getCustomerId() {
        return customerId;
    }

    public List<OrderItemRequestDTO> getItems() {
        return items;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public void setItems(List<OrderItemRequestDTO> items) {
        this.items = items;
    }

    public OrdersRequestDTO() {
    }

    public OrdersRequestDTO(String customerId, List<OrderItemRequestDTO> items) {
        this.customerId = customerId;
        this.items = items;
    }
}
