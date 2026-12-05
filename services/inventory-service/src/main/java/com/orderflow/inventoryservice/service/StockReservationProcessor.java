package com.orderflow.inventoryservice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.inventoryservice.entity.InventoryStock;
import com.orderflow.inventoryservice.entity.OutboxEvent;
import com.orderflow.inventoryservice.entity.ProcessedMessage;
import com.orderflow.inventoryservice.entity.ReservationStatus;
import com.orderflow.inventoryservice.entity.StockReservation;
import com.orderflow.inventoryservice.entity.StockReservationLine;
import com.orderflow.inventoryservice.messaging.ReserveStockEvent;
import com.orderflow.inventoryservice.messaging.StockReservationResultEvent;
import com.orderflow.inventoryservice.repository.InventoryStockRepository;
import com.orderflow.inventoryservice.repository.OutboxEventRepository;
import com.orderflow.inventoryservice.repository.ProcessedMessageRepository;
import com.orderflow.inventoryservice.repository.StockReservationRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class StockReservationProcessor {
    private static final String CONSUMER_NAME = "inventory-service";

    private final ObjectMapper objectMapper;
    private final InventoryStockRepository stockRepository;
    private final StockReservationRepository reservationRepository;
    private final ProcessedMessageRepository processedMessageRepository;
    private final OutboxEventRepository outboxEventRepository;

    public StockReservationProcessor(ObjectMapper objectMapper,
                                     InventoryStockRepository stockRepository,
                                     StockReservationRepository reservationRepository,
                                     ProcessedMessageRepository processedMessageRepository,
                                     OutboxEventRepository outboxEventRepository) {
        this.objectMapper = objectMapper;
        this.stockRepository = stockRepository;
        this.reservationRepository = reservationRepository;
        this.processedMessageRepository = processedMessageRepository;
        this.outboxEventRepository = outboxEventRepository;
    }

    @KafkaListener(topics = "${app.kafka.inventory-commands-topic:inventory.commands}")
    @Transactional
    public void reserveStock(String payload) {
        ReserveStockEvent event;
        try {
            event = objectMapper.readValue(payload, ReserveStockEvent.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid stock reservation command", exception);
        }

        if (processedMessageRepository.recordIfNew(event.eventId(), CONSUMER_NAME) == 0) {
            return;
        }

        var existing = reservationRepository.lockByOrderId(event.orderId());
        if (existing.isPresent()) {
            writeResult(event, existing.get().getStatus(), existing.get().getRejectionReason());
            return;
        }

        Instant now = Instant.now();
        Instant expiresAt = event.expiresAt() == null ? now.plus(15, ChronoUnit.MINUTES) : event.expiresAt();
        Map<String, Integer> requested;
        try {
            requested = aggregateItems(event);
        } catch (ArithmeticException exception) {
            reject(event, Map.of(), expiresAt, "Requested quantity exceeds the supported range");
            return;
        }
        if (requested.isEmpty() || requested.values().stream().anyMatch(quantity -> quantity <= 0)) {
            reject(event, requested, expiresAt, "Reservation must contain valid product IDs and positive quantities");
            return;
        }
        if (!expiresAt.isAfter(now)) {
            reject(event, requested, now, "Reservation request has expired");
            return;
        }

        var stocks = stockRepository.lockAllBySku(requested.keySet());
        Map<String, InventoryStock> stockBySku = stocks.stream()
                .collect(Collectors.toMap(InventoryStock::getSku, Function.identity()));
        for (var requestedItem : requested.entrySet()) {
            InventoryStock stock = stockBySku.get(requestedItem.getKey());
            if (stock == null) {
                reject(event, requested, expiresAt, "Product is not available: " + requestedItem.getKey());
                return;
            }
            if (stock.getAvailable() < requestedItem.getValue()) {
                reject(event, requested, expiresAt, "Insufficient stock for product: " + requestedItem.getKey());
                return;
            }
        }

        StockReservation reservation = new StockReservation(event.orderId(), ReservationStatus.RESERVED, null,
                expiresAt, now);
        for (var requestedItem : requested.entrySet()) {
            stockBySku.get(requestedItem.getKey()).reserve(requestedItem.getValue());
            reservation.addLine(new StockReservationLine(requestedItem.getKey(), requestedItem.getValue()));
        }
        reservationRepository.save(reservation);
        writeResult(event, ReservationStatus.RESERVED, null);
    }

    private Map<String, Integer> aggregateItems(ReserveStockEvent event) {
        Map<String, Integer> requested = new TreeMap<>();
        if (event.items() == null) {
            return requested;
        }
        for (ReserveStockEvent.Item item : event.items()) {
            if (item == null || item.productId() == null || item.productId().isBlank() || item.quantity() <= 0) {
                return Map.of();
            }
            requested.merge(item.productId().trim(), item.quantity(), Math::addExact);
        }
        return requested;
    }

    private void reject(ReserveStockEvent event, Map<String, Integer> requested, Instant expiresAt, String reason) {
        StockReservation reservation = new StockReservation(event.orderId(), ReservationStatus.REJECTED, reason,
                expiresAt, Instant.now());
        requested.forEach((sku, quantity) -> {
            if (quantity > 0) {
                reservation.addLine(new StockReservationLine(sku, quantity));
            }
        });
        reservationRepository.save(reservation);
        writeResult(event, ReservationStatus.REJECTED, reason);
    }

    private void writeResult(ReserveStockEvent source, ReservationStatus status, String reason) {
        StockReservationResultEvent.Result result = switch (status) {
            case RESERVED -> StockReservationResultEvent.Result.RESERVED;
            case REJECTED -> StockReservationResultEvent.Result.REJECTED;
            case EXPIRED -> StockReservationResultEvent.Result.EXPIRED;
        };
        StockReservationResultEvent event = new StockReservationResultEvent(
                UUID.randomUUID(), source.orderId(), result, reason);
        try {
            UUID eventId = event.eventId();
            outboxEventRepository.save(new OutboxEvent(eventId, "inventory.events",
                    source.orderId().toString(), objectMapper.writeValueAsString(event), Instant.now()));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize stock reservation result", exception);
        }
    }
}
