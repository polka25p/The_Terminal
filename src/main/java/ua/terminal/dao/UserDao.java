package ua.terminal.dao;

import ua.terminal.model.entity.UserRecord;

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
}
