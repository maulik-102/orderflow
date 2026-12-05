package com.orderflow.orderservice.DTO;

import lombok.Data;

@Data
public class OrderItemResponseDTO {
    private String productId;
    private Integer quantity;
    private Double totalPrice;
    private String productName;
    private Double unitPrice;

}
