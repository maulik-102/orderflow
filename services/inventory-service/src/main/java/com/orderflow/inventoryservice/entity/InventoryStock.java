package com.orderflow.inventoryservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "inventory_stock")
public class InventoryStock {
    @Id
    @Column(length = 128)
    private String sku;

    @Column(nullable = false)
    private int available;

    @Column(nullable = false)
    private int reserved;

    @Version
    private long version;

    protected InventoryStock() {
    }

    public InventoryStock(String sku, int available) {
        this.sku = sku;
        this.available = available;
    }

    public String getSku() { return sku; }
    public int getAvailable() { return available; }
    public int getReserved() { return reserved; }

    public void reserve(int quantity) {
        if (quantity <= 0 || available < quantity) {
            throw new IllegalArgumentException("Insufficient available stock for " + sku);
        }
        available -= quantity;
        reserved += quantity;
    }

    public void release(int quantity) {
        if (quantity <= 0 || reserved < quantity) {
            throw new IllegalStateException("Reservation quantity exceeds reserved stock for " + sku);
        }
        reserved -= quantity;
        available += quantity;
    }
}
