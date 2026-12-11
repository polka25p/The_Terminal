package ua.terminal.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.dao.UserDao;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.Role;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {

    private static final Long ADMIN_TG_ID = 777L;

    private InMemoryUserDao userDao;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userDao = new InMemoryUserDao();
        userService = new UserService(userDao, ADMIN_TG_ID);
    }

    @Test
    @DisplayName("Should assign ADMIN role to configured admin ID and USER role to regular users")
    void shouldRegisterUsersWithAppropriateRoles() {
        UserRecord admin = userService.registerOrUpdate(ADMIN_TG_ID, "root_admin");
        UserRecord regular = userService.registerOrUpdate(100L, "regular_dev");

        assertEquals(Role.ADMIN, admin.role());
        assertEquals(Role.USER, regular.role());
        assertTrue(userService.isAdmin(ADMIN_TG_ID));
        assertFalse(userService.isAdmin(100L));
    }

    @Test
    @DisplayName("Should preserve existing role, displayName, ban fields, and createdAt when updating username")
    void shouldPreserveExistingUserAttributesOnUpdate() {
        UserRecord created = userService.registerOrUpdate(100L, "old_name");
        userService.updateDisplayName(100L, "  Custom Alias  ");
        userService.banUser(created.id(), Duration.ofHours(24), "Spam");

        UserRecord updated = userService.registerOrUpdate(100L, "new_name");

        assertEquals(created.id(), updated.id());
        assertEquals("new_name", updated.username());
        assertEquals("Custom Alias", updated.displayName());
        assertEquals(Role.USER, updated.role());
        assertNotNull(updated.bannedUntil());
        assertEquals("Spam", updated.banReason());
        assertEquals(created.createdAt(), updated.createdAt());
    }

    @Test
    @DisplayName("Should normalize blank displayName to null and trim non-blank values")
    void shouldNormalizeDisplayName() {
        userService.registerOrUpdate(200L, "dev");

        assertTrue(userService.updateDisplayName(200L, "  Alice  "));
        assertEquals("Alice", userService.findByTelegramId(200L).orElseThrow().displayName());

        assertTrue(userService.updateDisplayName(200L, "   "));
        assertNull(userService.findByTelegramId(200L).orElseThrow().displayName());
    }

    @Test
    @DisplayName("Should ban, list currently banned users, and unban a user")
    void shouldManageUserBans() {
        UserRecord user = userService.registerOrUpdate(300L, "spammer");

        assertTrue(userService.banUser(user.id(), Duration.ofHours(24), "Rule violation"));
        assertEquals(1, userService.getCurrentlyBannedUsers().size());
        assertEquals(user.id(), userService.getCurrentlyBannedUsers().get(0).id());

        assertTrue(userService.unbanUser(user.id()));
        assertTrue(userService.getCurrentlyBannedUsers().isEmpty());
    }

    private static final class InMemoryUserDao implements UserDao {
        private final Map<Long, UserRecord> byId = new LinkedHashMap<>();
        private long seq = 1L;

        @Override
        public UserRecord save(UserRecord user) {
            Long id = user.id() != null ? user.id() : seq++;
            UserRecord stored = new UserRecord(
                    id, user.telegramId(), user.username(), user.displayName(),
                    user.role(), user.bannedUntil(), user.banReason(), user.createdAt()
            );
            byId.put(id, stored);
            return stored;
        }

        @Override
        public Optional<UserRecord> findByTelegramId(Long telegramId) {
            return byId.values().stream().filter(u -> u.telegramId().equals(telegramId)).findFirst();
        }

        @Override
        public Optional<UserRecord> findById(Long id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public boolean updateDisplayName(Long telegramId, String displayName) {
            Optional<UserRecord> found = findByTelegramId(telegramId);
            if (found.isEmpty()) {
                return false;
            }
            UserRecord u = found.get();
            byId.put(u.id(), new UserRecord(
                    u.id(), u.telegramId(), u.username(), displayName,
                    u.role(), u.bannedUntil(), u.banReason(), u.createdAt()
            ));
            return true;
        }

        @Override
        public boolean banUser(Long userId, Instant bannedUntil, String banReason) {
            UserRecord u = byId.get(userId);
            if (u == null) {
                return false;
            }
            byId.put(userId, new UserRecord(
                    u.id(), u.telegramId(), u.username(), u.displayName(),
                    u.role(), bannedUntil, banReason, u.createdAt()
            ));
            return true;
        }

        @Override
        public List<UserRecord> findCurrentlyBanned() {
            Instant now = Instant.now();
            return byId.values().stream().filter(u -> u.isBanned(now)).toList();
        }

        @Override
        public boolean unbanUser(Long userId) {
            UserRecord u = byId.get(userId);
            if (u == null) {
                return false;
            }
            byId.put(userId, new UserRecord(
                    u.id(), u.telegramId(), u.username(), u.displayName(),
                    u.role(), null, null, u.createdAt()
            ));
            return true;
        }
    }
}
