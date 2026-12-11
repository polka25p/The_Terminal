package ua.terminal.dao;

import ua.terminal.model.entity.UserRecord;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object contract for managing {@link UserRecord} persistence operations.
 */
public interface UserDao {

    /**
     * Persists a new user or updates an existing user's mutable attributes based on their Telegram ID.
     *
     * @param user the user entity to save
     * @return the persisted {@link UserRecord} populated with its database-generated ID and timestamp
     */
    UserRecord save(UserRecord user);

    /**
     * Retrieves a user by their unique Telegram identifier.
     *
     * @param telegramId the unique Telegram user ID
     * @return an {@link Optional} containing the matching {@link UserRecord}, or empty if no user exists
     */
    Optional<UserRecord> findByTelegramId(Long telegramId);

    /**
     * Retrieves a user by their internal database primary key.
     *
     * @param id the internal database user ID
     * @return an {@link Optional} containing the matching {@link UserRecord}, or empty if no user exists
     */
    Optional<UserRecord> findById(Long id);

    /**
     * Updates or clears the custom display name for the user identified by their Telegram ID.
     *
     * @param telegramId  the unique Telegram user ID
     * @param displayName the new display name, or {@code null} to clear it
     * @return {@code true} if a matching user record was updated, {@code false} otherwise
     */
    boolean updateDisplayName(Long telegramId, String displayName);

    /**
     * Records a ban expiration timestamp and reason for the specified user.
     *
     * @param userId      the internal database user ID
     * @param bannedUntil timestamp until which the user is banned, or {@code null} to lift the ban
     * @param banReason   optional human-readable reason for the ban
     * @return {@code true} if a matching user record was updated, {@code false} otherwise
     */
    boolean banUser(Long userId, Instant bannedUntil, String banReason);

    /**
     * Retrieves all users whose temporary ban is currently active, ordered by soonest expiration.
     *
     * @return a list of currently banned {@link UserRecord} entities
     */
    List<UserRecord> findCurrentlyBanned();

    /**
     * Clears the active ban timestamp and reason for the specified user.
     *
     * @param userId the internal database user identifier
     * @return {@code true} if a matching user record was updated, {@code false} otherwise
     */
    boolean unbanUser(Long userId);
}
