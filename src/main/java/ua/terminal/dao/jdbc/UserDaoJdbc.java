package ua.terminal.dao.jdbc;

import ua.terminal.config.DatabaseConfig;
import ua.terminal.dao.UserDao;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.Role;

import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.Optional;

/**
 * JDBC implementation of {@link UserDao} for managing user persistence in PostgreSQL.
 */
public class UserDaoJdbc implements UserDao {
    private static final String UPSERT_SQL = """
            INSERT INTO users (telegram_id, username, role, created_at)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (telegram_id) DO UPDATE
            SET username = EXCLUDED.username
            RETURNING id, telegram_id, username, role, created_at
            """;

    private static final String FIND_BY_TELEGRAM_ID_SQL = """
            SELECT id, telegram_id, username, role, created_at
            FROM users
            WHERE telegram_id = ?
            """;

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
            stmt.setString(3, role.name());
            stmt.setTimestamp(4, Timestamp.from(createdAt));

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
     * Maps the current row of a {@link ResultSet} into a {@link UserRecord}.
     *
     * @param rs the active result set positioned at a valid user row
     * @return the constructed {@link UserRecord}
     * @throws SQLException if a column access error occurs
     */
    private UserRecord mapRow(ResultSet rs) throws SQLException {
        return new UserRecord(
                rs.getLong("id"),
                rs.getLong("telegram_id"),
                rs.getString("username"),
                Role.valueOf(rs.getString("role")),
                rs.getTimestamp("created_at").toInstant()
        );
    }
}
