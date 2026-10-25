package ua.terminal.model.entity;

import ua.terminal.model.enums.Role;

import java.time.Instant;

/**
 * Immutable database entity representation of a platform user.
 *
 * @param id                unique database primary key
 * @param telegramId        unique Telegram user identifier
 * @param username          Telegram handle/username (nullable)
 * @param role              access control role (USER or ADMIN)
 * @param createdAt         timestamp when the user first interacted with the bot
 */
public record UserRecord (
        Long id,
        Long telegramId,
        String username,
        Role role,
        Instant createdAt
) {}
