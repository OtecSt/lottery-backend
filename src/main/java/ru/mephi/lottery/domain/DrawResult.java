package ru.mephi.lottery.domain;

import java.time.Instant;
import java.util.List;

public record DrawResult(
        long id,
        long drawId,
        List<Integer> winningNumbers,
        Instant generatedAt,
        int totalTickets,
        int totalWinners
) {}
