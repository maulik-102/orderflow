package com.orderflow.orderservice.repository;

import com.orderflow.orderservice.entity.Orders;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrdersRepository extends JpaRepository<Orders, UUID> {
    @EntityGraph(attributePaths = "items")
    Optional<Orders> findByIdempotencyKey(String idempotencyKey);
}