package com.orderflow.inventoryservice.repository;

import com.orderflow.inventoryservice.entity.ProcessedMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

public interface ProcessedMessageRepository extends JpaRepository<ProcessedMessage, UUID> {
    @Modifying
    @Transactional
    @Query(value = "insert into processed_messages (id, event_id, consumer_name) values (gen_random_uuid(), :messageId, :consumerName) on conflict (event_id, consumer_name) do nothing", nativeQuery = true)
    int recordIfNew(@Param("messageId") UUID messageId, @Param("consumerName") String consumerName);
}
