package com.orderflow.inventoryservice.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReserveStockEvent(
        UUID eventId,
        UUID orderId,
        List<Item> items,
        Instant expiresAt
) {
    public record Item(String productId, int quantity) {
    }
}
