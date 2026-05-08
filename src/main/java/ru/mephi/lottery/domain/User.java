package ru.mephi.lottery.domain;

import java.time.Instant;

public record User(
        long id,
        String username,
        String passwordHash,
        Role role,
        Instant createdAt
) {}
