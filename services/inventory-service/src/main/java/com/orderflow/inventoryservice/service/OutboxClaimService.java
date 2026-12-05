package com.orderflow.inventoryservice.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class OutboxClaimService {
    private final JdbcTemplate jdbcTemplate;

    public OutboxClaimService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Claim claimBatch() {
        UUID claimToken = UUID.randomUUID();
        Instant now = Instant.now();
        Instant claimedUntil = now.plus(5, ChronoUnit.MINUTES);
        List<UUID> eventIds = jdbcTemplate.query(
                """
                update outbox_events
                set claim_token = ?, claimed_until = ?
                where id in (
                    select id
                    from outbox_events
                    where published_at is null and (claimed_until is null or claimed_until < ?)
                    order by created_at
                    for update skip locked
                    limit 100
                )
                returning id
                """,
                (resultSet, rowNumber) -> resultSet.getObject(1, UUID.class),
                claimToken, claimedUntil, now);
        return new Claim(claimToken, eventIds);
    }

    public record Claim(UUID token, List<UUID> eventIds) {
    }
}
