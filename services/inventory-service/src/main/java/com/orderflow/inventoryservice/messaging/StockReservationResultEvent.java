package com.orderflow.inventoryservice.messaging;

import java.util.UUID;

public record StockReservationResultEvent(
        UUID eventId,
        UUID orderId,
        Result result,
        String rejectionReason
) {
    public enum Result {
        RESERVED,
        REJECTED,
        EXPIRED
    }
}
