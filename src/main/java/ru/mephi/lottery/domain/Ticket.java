package ru.mephi.lottery.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record Ticket(
        long id,
        long drawId,
        long userId,
        List<Integer> numbers,
        TicketStatus status,
        BigDecimal prize,
        Instant purchasedAt,
        Instant resolvedAt
) {}
