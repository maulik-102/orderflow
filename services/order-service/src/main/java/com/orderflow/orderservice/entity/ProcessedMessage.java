package com.orderflow.orderservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.UUID;

@Entity
@Table(name = "processed_messages", uniqueConstraints = {
        @UniqueConstraint(name = "uk_processed_message_consumer", columnNames = {"event_id", "consumer_name"})
})
public class ProcessedMessage {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "consumer_name", nullable = false, length = 100)
    private String consumerName;

    protected ProcessedMessage() {
    }

    public ProcessedMessage(UUID eventId, String consumerName) {
        this.eventId = eventId;
        this.consumerName = consumerName;
    }
}
