package ua.terminal.model.entity;

import ua.terminal.model.enums.Role;

import java.time.Instant;

/**
 * Immutable database entity representation of a platform user.
 *
 * @param id                unique database primary key
 * @param telegramId        unique Telegram user identifier
 * @param username    Telegram handle/username (nullable)
 * @param displayName custom author display name shown on publications (nullable)
 * @param role        access control role (USER or ADMIN)
 * @param bannedUntil timestamp until which the user is banned from submitting posts (nullable)
 * @param banReason   optional explanation for an active or past ban (nullable)
 * @param createdAt   timestamp when the user first interacted with the bot
 */
public record UserRecord (
        Long id,
        Long telegramId,
        String username,
        String displayName,
        Role role,
        Instant bannedUntil,
        String banReason,
        Instant createdAt
) {
    /**
     * Checks whether the user is actively banned at the given instant.
     *
     * @param now current reference timestamp
     * @return {@code true} if {@code bannedUntil} is set and strictly after {@code now}, {@code false} otherwise
     */
    public boolean isBanned(Instant now) {
        return bannedUntil != null && bannedUntil.isAfter(now);
    }

    /**
     * Resolves the display label for the author using priority: custom {@code displayName},
     * Telegram {@code @username}, or {@code "Anonymous"}.
     *
     * @return the effective non-blank author display name
     */
    public String effectiveAuthorName() {
        if (displayName != null && !displayName.isBlank()) {
            return displayName;
        }
        if (username != null && !username.isBlank()) {
            return "@" + username;
        }
        return "Anonymous";
    }
}
