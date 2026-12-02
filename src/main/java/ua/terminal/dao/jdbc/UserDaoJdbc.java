package ua.terminal.dao.jdbc;

import ua.terminal.config.DatabaseConfig;
import ua.terminal.dao.UserDao;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.Role;

import java.sql.*;
import java.time.Instant;
import java.util.Optional;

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

    @Override
    public UserRecord save(UserRecord user) {
        Instant createdAt = user.createdAt() != null ? user.createdAt() : Instant.now();
        Role role = user.role() != null ? user.role() : Role.USER;

        try (Connection conn = DatabaseConfig.getConnection();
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

    @Override
    public Optional<UserRecord> findByTelegramId(Long telegramId) {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(FIND_BY_TELEGRAM_ID_SQL)) {

            stmt.setLong(1, telegramId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error finding user by telegramId=" + telegramId, e);
        }
    }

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
