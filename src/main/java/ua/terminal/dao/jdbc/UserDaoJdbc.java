package ua.terminal.dao.jdbc;

import ua.terminal.config.DatabaseConfig;
import ua.terminal.dao.UserDao;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.Role;

import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of {@link UserDao} for managing user persistence in PostgreSQL.
 */
public class UserDaoJdbc implements UserDao {
    private static final String USER_COLUMNS =
            "id, telegram_id, username, display_name, role, banned_until, ban_reason, created_at";

    private static final String UPSERT_SQL =
            "INSERT INTO users (telegram_id, username, display_name, role, banned_until, ban_reason, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?) "
                    + "ON CONFLICT (telegram_id) DO UPDATE SET username = EXCLUDED.username "
                    + "RETURNING " + USER_COLUMNS;

    private static final String FIND_BY_TELEGRAM_ID_SQL =
            "SELECT " + USER_COLUMNS + " FROM users WHERE telegram_id = ?";

    private static final String FIND_BY_ID_SQL =
            "SELECT " + USER_COLUMNS + " FROM users WHERE id = ?";

    private static final String UPDATE_DISPLAY_NAME_SQL =
            "UPDATE users SET display_name = ? WHERE telegram_id = ?";

    private static final String BAN_USER_SQL =
            "UPDATE users SET banned_until = ?, ban_reason = ? WHERE id = ?";

    private static final String FIND_BANNED_SQL = """
        SELECT id, telegram_id, username, display_name, role, banned_until, ban_reason, created_at
        FROM users
        WHERE banned_until IS NOT NULL AND banned_until > NOW()
        ORDER BY banned_until ASC
        """;

    private static final String UNBAN_USER_SQL =
            "UPDATE users SET banned_until = NULL, ban_reason = NULL WHERE id = ?";

    private final DataSource dataSource;

    /**
     * Creates a {@code UserDaoJdbc} backed by the default {@link DataSource} from {@link DatabaseConfig}.
     */
    public UserDaoJdbc() {
        this(DatabaseConfig.getDataSource());
    }

    /**
     * Creates a {@code UserDaoJdbc} using the provided {@link DataSource}.
     *
     * @param dataSource the JDBC {@link DataSource} used to acquire database connections
     */
    public UserDaoJdbc(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Inserts a new user or updates the username of an existing user on {@code telegram_id} conflict.
     *
     * @param user the user entity to persist; defaults {@code createdAt} to current time and {@code role} to {@link Role#USER} if {@code null}
     * @return the persisted {@link UserRecord} with database-assigned fields
     * @throws IllegalStateException if the database fails to return the persisted row
     * @throws RuntimeException      if a database access error occurs
     */
    @Override
    public UserRecord save(UserRecord user) {
        Instant createdAt = user.createdAt() != null ? user.createdAt() : Instant.now();
        Role role = user.role() != null ? user.role() : Role.USER;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(UPSERT_SQL)) {

            stmt.setLong(1, user.telegramId());
            stmt.setString(2, user.username());
            stmt.setString(3, user.displayName());
            stmt.setString(4, role.name());
            stmt.setTimestamp(5, user.bannedUntil() != null ? Timestamp.from(user.bannedUntil()) : null);
            stmt.setString(6, user.banReason());
            stmt.setTimestamp(7, Timestamp.from(createdAt));

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
                throw new IllegalStateException("Failed to save user: no row returned");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error saving user with telegramId=" + user.telegramId(), e);
        }
    }

    /**
     * Queries the {@code users} table for a record matching the specified Telegram ID.
     *
     * @param telegramId the unique Telegram user identifier
     * @return an {@link Optional} containing the mapped {@link UserRecord}, or empty if not found
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public Optional<UserRecord> findByTelegramId(Long telegramId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(FIND_BY_TELEGRAM_ID_SQL)) {

            stmt.setLong(1, telegramId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error finding user by telegramId=" + telegramId, e);
        }
    }

    /**
     * Queries the {@code users} table for a record matching the specified internal database ID.
     *
     * @param id the internal database user identifier
     * @return an {@link Optional} containing the mapped {@link UserRecord}, or empty if not found
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public Optional<UserRecord> findById(Long id) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(FIND_BY_ID_SQL)) {

            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error finding user by id=" + id, e);
        }
    }

    /**
     * Updates the {@code display_name} column for the user matching the specified Telegram ID.
     *
     * @param telegramId  the unique Telegram user identifier
     * @param displayName the new display name, or {@code null} to clear it
     * @return {@code true} if exactly one user record was updated, {@code false} otherwise
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public boolean updateDisplayName(Long telegramId, String displayName) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(UPDATE_DISPLAY_NAME_SQL)) {

            stmt.setString(1, displayName);
            stmt.setLong(2, telegramId);
            return stmt.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("Error updating displayName for telegramId=" + telegramId, e);
        }
    }

    /**
     * Updates the {@code banned_until} and {@code ban_reason} columns for the specified user.
     *
     * @param userId      the internal database user identifier
     * @param bannedUntil timestamp until which the user is banned, or {@code null} to clear the ban
     * @param banReason   optional explanation for the ban
     * @return {@code true} if exactly one user record was updated, {@code false} otherwise
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public boolean banUser(Long userId, Instant bannedUntil, String banReason) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(BAN_USER_SQL)) {

            stmt.setTimestamp(1, bannedUntil != null ? Timestamp.from(bannedUntil) : null);
            stmt.setString(2, banReason);
            stmt.setLong(3, userId);
            return stmt.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("Error banning user id=" + userId, e);
        }
    }

    /**
     * Queries all users with a non-null {@code banned_until} timestamp in the future,
     * ordered by ascending expiration time.
     *
     * @return a list of currently banned {@link UserRecord} entities
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public List<UserRecord> findCurrentlyBanned() {
        List<UserRecord> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(FIND_BANNED_SQL);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                result.add(mapRow(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Error fetching banned users", e);
        }
    }

    /**
     * Resets {@code banned_until} and {@code ban_reason} to {@code NULL} for the specified user.
     *
     * @param userId the internal database user identifier
     * @return {@code true} if a matching user record was updated, {@code false} otherwise
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public boolean unbanUser(Long userId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(UNBAN_USER_SQL)) {
            stmt.setLong(1, userId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error unbanning userId=" + userId, e);
        }
    }

    /**
     * Maps the current row of a {@link ResultSet} into a {@link UserRecord}.
     *
     * @param rs the active result set positioned at a valid user row
     * @return the constructed {@link UserRecord}
     * @throws SQLException if a column access error occurs
     */
    private UserRecord mapRow(ResultSet rs) throws SQLException {
        Timestamp bannedUntilTs = rs.getTimestamp("banned_until");
        Timestamp createdAtTs = rs.getTimestamp("created_at");

        return new UserRecord(
                rs.getLong("id"),
                rs.getLong("telegram_id"),
                rs.getString("username"),
                rs.getString("display_name"),
                Role.valueOf(rs.getString("role")),
                bannedUntilTs != null ? bannedUntilTs.toInstant() : null,
                rs.getString("ban_reason"),
                createdAtTs != null ? createdAtTs.toInstant() : null
        );
    }
}
