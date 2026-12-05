package com.orderflow.orderservice.DTO;

import com.orderflow.orderservice.constants.OrderStatus;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrdersResponseDTO {
    private UUID orderId;
    private String customerId;
    private String productId;
    private Integer quantity;
    private OrderStatus orderStatus;
    private List<OrderItemResponseDTO> items;
    private String rejectionReason;
    private String createdAt;
    private String updatedAt;
    private Double total;
    private String productName;
    private Double unitPrice;
    private String paymentId;

}
