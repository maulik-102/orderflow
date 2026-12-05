package com.orderflow.inventoryservice.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "stock_reservations")
public class StockReservation {
    @Id
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Column(length = 500)
    private String rejectionReason;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<StockReservationLine> lines = new ArrayList<>();

    @Version
    private long version;

    protected StockReservation() {
    }

    public StockReservation(UUID orderId, ReservationStatus status, String rejectionReason,
                            Instant expiresAt, Instant createdAt) {
        this.orderId = orderId;
        this.status = status;
        this.rejectionReason = rejectionReason;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public UUID getOrderId() { return orderId; }
    public ReservationStatus getStatus() { return status; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getExpiresAt() { return expiresAt; }
    public List<StockReservationLine> getLines() { return lines; }

    public void addLine(StockReservationLine line) {
        line.setReservation(this);
        lines.add(line);
    }

    public void expire() {
        status = ReservationStatus.EXPIRED;
    }
}
