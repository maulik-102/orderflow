package com.orderflow.orderservice.constants;

public enum OrderStatus {
    PENDING,
    STOCK_RESERVED,
    CONFIRMED,
    REJECTED,
    CANCELLED,
    TIMED_OUT;

    public boolean isTerminal() {
        return this == CONFIRMED || this == REJECTED || this == CANCELLED || this == TIMED_OUT;
    }
}
