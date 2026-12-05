package com.orderflow.orderservice.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.orderservice.constants.OrderStatus;
import com.orderflow.orderservice.entity.Orders;
import com.orderflow.orderservice.repository.OrdersRepository;
import com.orderflow.orderservice.repository.ProcessedMessageRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
public class StockReservationResultListener {
    private static final String CONSUMER_NAME = "order-service";

    private final ObjectMapper objectMapper;
    private final OrdersRepository ordersRepository;
    private final ProcessedMessageRepository processedMessageRepository;

    public StockReservationResultListener(ObjectMapper objectMapper,
                                          OrdersRepository ordersRepository,
                                          ProcessedMessageRepository processedMessageRepository) {
        this.objectMapper = objectMapper;
        this.ordersRepository = ordersRepository;
        this.processedMessageRepository = processedMessageRepository;
    }

    @KafkaListener(topics = "${app.kafka.inventory-events-topic:inventory.events}")
    @Transactional
    public void handle(String payload) {
        StockReservationResultEvent event;
        try {
            event = objectMapper.readValue(payload, StockReservationResultEvent.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid stock reservation result event", exception);
        }
        if (processedMessageRepository.recordIfNew(event.eventId(), CONSUMER_NAME) == 0) {
            return;
        }

        Orders order = ordersRepository.findById(event.orderId())
                .orElseThrow(() -> new IllegalStateException("Stock result references unknown order " + event.orderId()));
        if (order.getStatus() == OrderStatus.PENDING) {
            switch (event.result()) {
                case RESERVED -> order.setStatus(OrderStatus.STOCK_RESERVED);
                case REJECTED -> order.setStatus(OrderStatus.REJECTED);
                case EXPIRED -> order.setStatus(OrderStatus.TIMED_OUT);
            }
        } else if (order.getStatus() == OrderStatus.STOCK_RESERVED
                && event.result() == StockReservationResultEvent.Result.EXPIRED) {
            order.setStatus(OrderStatus.TIMED_OUT);
        } else {
            return;
        }
        order.setRejectionReason(event.rejectionReason());
        order.setUpdatedAt(Instant.now());
        ordersRepository.save(order);
    }
}
