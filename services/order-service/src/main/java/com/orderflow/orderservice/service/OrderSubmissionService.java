package com.orderflow.orderservice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.orderservice.DTO.OrderItemRequestDTO;
import com.orderflow.orderservice.DTO.OrdersRequestDTO;
import com.orderflow.orderservice.DTO.OrdersResponseDTO;
import com.orderflow.orderservice.constants.OrderStatus;
import com.orderflow.orderservice.entity.OrderItems;
import com.orderflow.orderservice.entity.Orders;
import com.orderflow.orderservice.entity.OutboxEvent;
import com.orderflow.orderservice.mapper.OrdersResponseMapper;
import com.orderflow.orderservice.messaging.ReserveStockEvent;
import com.orderflow.orderservice.repository.OrdersRepository;
import com.orderflow.orderservice.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.UUID;

@Service
public class OrderSubmissionService {
    private final OrdersRepository ordersRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OrdersResponseMapper responseMapper;
    private final ObjectMapper objectMapper;

    public OrderSubmissionService(OrdersRepository ordersRepository,
                                  OutboxEventRepository outboxEventRepository,
                                  OrdersResponseMapper responseMapper,
                                  ObjectMapper objectMapper) {
        this.ordersRepository = ordersRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.responseMapper = responseMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public OrdersResponseDTO submit(OrdersRequestDTO request, String idempotencyKey, String requestHash) {
        UUID orderId = UUID.randomUUID();
        Instant now = Instant.now();
        Orders order = new Orders();
        order.setId(orderId);
        order.setCustomerId(request.getCustomerId().trim());
        order.setIdempotencyKey(idempotencyKey);
        order.setRequestHash(requestHash);
        order.setStatus(OrderStatus.PENDING);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);

        BigDecimal total = BigDecimal.ZERO;
        var reservationItems = new ArrayList<ReserveStockEvent.Item>();
        for (OrderItemRequestDTO itemRequest : request.getItems()) {
            BigDecimal unitPrice = BigDecimal.valueOf(itemRequest.getUnitPrice());
            OrderItems item = new OrderItems();
            item.setItemId(itemRequest.getProductId().trim());
            item.setItemName(itemRequest.getProductName().trim());
            item.setQuantity(itemRequest.getQuantity());
            item.setUnitPrice(unitPrice);
            item.setOrders(order);
            order.getItems().add(item);
            total = total.add(unitPrice.multiply(BigDecimal.valueOf(itemRequest.getQuantity())));
            reservationItems.add(new ReserveStockEvent.Item(itemRequest.getProductId().trim(), itemRequest.getQuantity()));
        }
        order.setTotal(total);

        ordersRepository.save(order);
        UUID eventId = UUID.randomUUID();
        ReserveStockEvent event = new ReserveStockEvent(
                eventId, orderId, reservationItems, now.plus(15, ChronoUnit.MINUTES));
        try {
            outboxEventRepository.save(new OutboxEvent(eventId, "inventory.commands", orderId.toString(),
                    objectMapper.writeValueAsString(event), now));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize stock reservation event", exception);
        }
        return responseMapper.toDTO(order);
    }
}
