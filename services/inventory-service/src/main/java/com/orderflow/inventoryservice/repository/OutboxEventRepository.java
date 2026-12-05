package com.orderflow.inventoryservice.repository;

import com.orderflow.inventoryservice.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    List<OutboxEvent> findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();

    @Modifying
    @Transactional
    @Query("update OutboxEvent event set event.publishedAt = :publishedAt, event.claimToken = null, event.claimedUntil = null where event.id = :id and event.claimToken = :claimToken and event.publishedAt is null")
    int markPublished(UUID id, UUID claimToken, Instant publishedAt);
}
