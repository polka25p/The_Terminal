package ua.terminal.service;

import ua.terminal.config.AppConfig;
import ua.terminal.dao.UserDao;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.Role;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Service managing user registration, lookup, display names, bans, and administrator role checks.
 */
public class UserService {
    private final UserDao userDao;
    private final Long configuredAdminId;

    /**
     * Creates a new {@code UserService} backed by the given {@link UserDao} and the default
     * administrator Telegram ID from {@link AppConfig}.
     *
     * @param userDao the DAO used for user persistence operations
     */
    public UserService(UserDao userDao) {
        this(userDao, AppConfig.getAdminTelegramId());
    }

    /**
     * Creates a new {@code UserService} with an explicit administrator Telegram ID for dependency injection.
     *
     * @param userDao           the DAO used for user persistence operations
     * @param configuredAdminId the Telegram user ID granted administrator privileges, or {@code null}/{@code 0L} if none
     */
    public UserService(UserDao userDao, Long configuredAdminId) {
        this.userDao = userDao;
        this.configuredAdminId = configuredAdminId;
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
                existingUser.map(UserRecord::displayName).orElse(null),
                role,
                existingUser.map(UserRecord::bannedUntil).orElse(null),
                existingUser.map(UserRecord::banReason).orElse(null),
                existingUser.map(UserRecord::createdAt).orElse(Instant.now())
        );

        return userDao.save(userToSave);
    }

    /**
     * Updates or clears the custom author display name for the user with the given Telegram ID.
     * Blank or {@code null} values reset the display name to {@code null}.
     *
     * @param telegramId  the unique Telegram user ID
     * @param displayName the new display name, or {@code null}/blank to clear it
     * @return {@code true} if the user's display name was updated, {@code false} otherwise
     */
    public boolean updateDisplayName(Long telegramId, String displayName) {
        String normalized = (displayName == null || displayName.isBlank()) ? null : displayName.trim();
        return userDao.updateDisplayName(telegramId, normalized);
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
     * Finds a registered user by their internal database ID.
     *
     * @param id the internal database primary key of the user
     * @return an {@link Optional} containing the matching {@link UserRecord}, or empty if not found
     */
    public Optional<UserRecord> findById(Long id) {
        return userDao.findById(id);
    }

    /**
     * Bans the specified user for the given duration starting from the current instant.
     *
     * @param userId   the internal database ID of the user to ban
     * @param duration length of the ban from now
     * @param reason   human-readable reason for the ban
     * @return {@code true} if the ban was recorded, {@code false} otherwise
     */
    public boolean banUser(Long userId, Duration duration, String reason) {
        Instant bannedUntil = Instant.now().plus(duration);
        return userDao.banUser(userId, bannedUntil, reason);
    }

    /**
     * Determines whether the specified Telegram user has administrator privileges,
     * either matching {@code configuredAdminId} or by holding {@link Role#ADMIN} in the database.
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
     * Checks whether the given Telegram ID matches the configured administrator ID.
     *
     * @param telegramId the Telegram user ID to compare
     * @return {@code true} if a non-zero admin ID is configured and equals {@code telegramId}, {@code false} otherwise
     */
    private boolean isConfiguredAdmin(Long telegramId) {
        return configuredAdminId != null && configuredAdminId != 0L && configuredAdminId.equals(telegramId);
    }

    /**
     * Returns all users who currently have an active temporary ban.
     *
     * @return list of currently banned {@link UserRecord} instances
     */
    public List<UserRecord> getCurrentlyBannedUsers() {
        return userDao.findCurrentlyBanned();
    }

    /**
     * Removes an active ban from the specified user.
     *
     * @param userId the internal database user ID
     * @return {@code true} if the user was unbanned, {@code false} otherwise
     */
    public boolean unbanUser(Long userId) {
        return userDao.unbanUser(userId);
    }
}
