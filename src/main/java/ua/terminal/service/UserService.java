package ua.terminal.service;

import ua.terminal.config.AppConfig;
import ua.terminal.dao.UserDao;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.Role;

import java.time.Instant;
import java.util.Optional;

/**
 * Service managing user registration, lookup, and administrator role checks.
 */
public class UserService {
    private final UserDao userDao;

    /**
     * Creates a new {@code UserService} backed by the given {@link UserDao}.
     *
     * @param userDao the DAO used for user persistence operations
     */
    public UserService(UserDao userDao) {
        this.userDao = userDao;
    }

    /**
     * Registers a new user or updates the username of an existing user identified by their Telegram ID.
     * Existing users retain their current {@link Role} and creation timestamp; new users are assigned
     * {@link Role#ADMIN} if their Telegram ID matches the configured administrator ID, or {@link Role#USER} otherwise.
     *
     * @param telegramId the unique Telegram user identifier
     * @param username   the current Telegram username
     * @return the persisted {@link UserRecord}
     */
    public UserRecord registerOrUpdate(Long telegramId, String username) {
        Optional<UserRecord> existingUser = userDao.findByTelegramId(telegramId);

        Role role = existingUser
                .map(UserRecord::role)
                .orElseGet(() -> isConfiguredAdmin(telegramId) ? Role.ADMIN : Role.USER);

        UserRecord userToSave = new UserRecord(
                existingUser.map(UserRecord::id).orElse(null),
                telegramId,
                username,
                role,
                existingUser.map(UserRecord::createdAt).orElse(Instant.now())
        );

        return userDao.save(userToSave);
    }

    /**
     * Finds a registered user by their Telegram identifier.
     *
     * @param telegramId the unique Telegram user ID
     * @return an {@link Optional} containing the matching {@link UserRecord}, or empty if not found
     */
    public Optional<UserRecord> findByTelegramId(Long telegramId) {
        return userDao.findByTelegramId(telegramId);
    }

    /**
     * Determines whether the specified Telegram user has administrator privileges,
     * either via {@link AppConfig#getAdminTelegramId()} or by holding {@link Role#ADMIN} in the database.
     *
     * @param telegramId the unique Telegram user ID to check
     * @return {@code true} if the user is an administrator, {@code false} otherwise
     */
    public boolean isAdmin(Long telegramId) {
        if (isConfiguredAdmin(telegramId)) {
            return true;
        }
        return userDao.findByTelegramId(telegramId)
                .map(user -> user.role() == Role.ADMIN)
                .orElse(false);
    }

    /**
     * Checks whether the given Telegram ID matches the administrator ID configured in {@link AppConfig}.
     *
     * @param telegramId the Telegram user ID to compare
     * @return {@code true} if a non-zero admin ID is configured and equals {@code telegramId}, {@code false} otherwise
     */
    private boolean isConfiguredAdmin(Long telegramId) {
        Long adminId = AppConfig.getAdminTelegramId();
        return adminId != null && adminId != 0L && adminId.equals(telegramId);
    }
}
