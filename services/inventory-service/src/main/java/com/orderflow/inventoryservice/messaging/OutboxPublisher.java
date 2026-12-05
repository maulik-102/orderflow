package com.orderflow.inventoryservice.messaging;

import com.orderflow.inventoryservice.entity.OutboxEvent;
import com.orderflow.inventoryservice.repository.OutboxEventRepository;
import com.orderflow.inventoryservice.service.OutboxClaimService;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class OutboxPublisher {
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxClaimService outboxClaimService;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository,
                           OutboxClaimService outboxClaimService,
                           KafkaTemplate<String, String> kafkaTemplate) {
        this.outboxEventRepository = outboxEventRepository;
        this.outboxClaimService = outboxClaimService;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelayString = "${app.outbox.publish-delay-ms:500}")
    public void publishPendingEvents() {
        OutboxClaimService.Claim claim = outboxClaimService.claimBatch();
        for (OutboxEvent event : outboxEventRepository.findAllById(claim.eventIds())) {
            try {
                kafkaTemplate.send(event.getTopic(), event.getMessageKey(), event.getPayload())
                        .get(10, TimeUnit.SECONDS);
                outboxEventRepository.markPublished(event.getId(), claim.token(), Instant.now());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while publishing outbox event " + event.getId(), exception);
            } catch (ExecutionException | TimeoutException exception) {
                throw new IllegalStateException("Could not publish outbox event " + event.getId(), exception);
            }
        }
    }
}
