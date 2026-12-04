package com.orderflow.orderservice.entity;

import com.orderflow.orderservice.constants.OrderStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
public class Orders {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private UUID id;

    @Column(nullable = false)
    private String customerId;

    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    private Instant createdAt;

    private Instant updatedAt;

    @OneToMany(mappedBy = "orders", orphanRemoval = true)
    private List<OrderItems> items = new ArrayList<>();


}
