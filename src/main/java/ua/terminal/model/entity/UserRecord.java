package ua.terminal.model.entity;

import ua.terminal.model.enums.Role;

import java.time.Instant;

public record UserRecord (
        Long id,
        Long telegramId,
        String username,
        Role role,
        Instant createdAt
) {}
