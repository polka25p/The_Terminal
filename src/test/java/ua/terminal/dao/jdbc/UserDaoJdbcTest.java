package ua.terminal.dao.jdbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.config.DatabaseConfig;
import ua.terminal.dao.UserDao;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.Role;

import java.sql.Connection;
import java.sql.Statement;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class UserDaoJdbcTest {
    private UserDao userDao;

    @BeforeEach
    void setUp() throws Exception {
        userDao = new UserDaoJdbc();

        try (Connection conn = DatabaseConfig.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("DELETE FROM users WHERE telegram_id IN (111222333, 444555666)");
        }
    }

    @Test
    @DisplayName("RED: Should save a user and retrieve them by Telegram ID identically")
    void shouldSaveAndFindUserByTelegramId() {
        long telegramId = 111222333L;
        UserRecord newUser = new UserRecord(null, telegramId, "test_developer", Role.USER, Instant.now());

        UserRecord saved = userDao.save(newUser);

        assertNotNull(saved.id(), "Database ID must be generated");
        assertEquals(telegramId, saved.telegramId());
        assertEquals("test_developer", saved.username());
        assertEquals(Role.USER, saved.role());

        // Verify retrieval matches saved entity exactly (SDD / TDD requirement)
        Optional<UserRecord> foundOpt = userDao.findByTelegramId(telegramId);
        assertTrue(foundOpt.isPresent());
        UserRecord found = foundOpt.get();
        assertEquals(saved.id(), found.id());
        assertEquals(saved.telegramId(), found.telegramId());
        assertEquals(saved.username(), found.username());
        assertEquals(saved.role(), found.role());
    }

    @Test
    @DisplayName("RED: Should return empty Optional when user does not exist")
    void shouldReturnEmptyWhenUserNotFound() {
        Optional<UserRecord> result = userDao.findByTelegramId(99999999999L);
        assertTrue(result.isEmpty());
    }
}
