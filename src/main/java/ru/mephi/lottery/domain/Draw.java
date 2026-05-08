package ru.mephi.lottery.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record Draw(
        long id,
        String title,
        String description,
        BigDecimal ticketPrice,
        BigDecimal prizePerWinner,
        int combinationSize,
        int maxNumber,
        DrawStatus status,
        long createdBy,
        Instant createdAt,
        Instant activatedAt,
        Instant closedAt,
        Instant completedAt,
        Instant cancelledAt
) {}
