package com.orderflow.inventoryservice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.inventoryservice.entity.InventoryStock;
import com.orderflow.inventoryservice.entity.OutboxEvent;
import com.orderflow.inventoryservice.entity.ReservationStatus;
import com.orderflow.inventoryservice.entity.StockReservation;
import com.orderflow.inventoryservice.messaging.StockReservationResultEvent;
import com.orderflow.inventoryservice.repository.InventoryStockRepository;
import com.orderflow.inventoryservice.repository.OutboxEventRepository;
import com.orderflow.inventoryservice.repository.StockReservationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ReservationExpiryService {
    private final StockReservationRepository reservationRepository;
    private final InventoryStockRepository stockRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public ReservationExpiryService(StockReservationRepository reservationRepository,
                                   InventoryStockRepository stockRepository,
                                   OutboxEventRepository outboxEventRepository,
                                   ObjectMapper objectMapper) {
        this.reservationRepository = reservationRepository;
        this.stockRepository = stockRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Scheduled(fixedDelayString = "${app.inventory.expiry-scan-delay-ms:30000}")
    @Transactional
    public void expireReservations() {
        var expiredReservations = reservationRepository.findTop100ByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(
                ReservationStatus.RESERVED, Instant.now());
        for (StockReservation reservation : expiredReservations) {
            Map<String, Integer> quantities = reservation.getLines().stream()
                    .collect(Collectors.toMap(line -> line.getSku(), line -> line.getQuantity()));
            var stocks = stockRepository.lockAllBySku(quantities.keySet());
            Map<String, InventoryStock> stockBySku = stocks.stream()
                    .collect(Collectors.toMap(InventoryStock::getSku, stock -> stock));
            quantities.forEach((sku, quantity) -> {
                InventoryStock stock = stockBySku.get(sku);
                if (stock == null) {
                    throw new IllegalStateException("Reserved SKU disappeared from inventory: " + sku);
                }
                stock.release(quantity);
            });
            reservation.expire();
            UUID eventId = UUID.randomUUID();
            StockReservationResultEvent event = new StockReservationResultEvent(eventId, reservation.getOrderId(),
                    StockReservationResultEvent.Result.EXPIRED, "Stock reservation expired");
            try {
                outboxEventRepository.save(new OutboxEvent(eventId, "inventory.events",
                        reservation.getOrderId().toString(), objectMapper.writeValueAsString(event), Instant.now()));
            } catch (JsonProcessingException exception) {
                throw new IllegalStateException("Could not serialize reservation expiry event", exception);
            }
        }
    }
}
