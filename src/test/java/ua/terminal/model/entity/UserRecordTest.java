package ua.terminal.model.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.model.enums.Role;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class UserRecordTest {

    @Test
    @DisplayName("Should correctly initialize all fields and maintain value-based equality")
    void shouldCreateUserRecordAndVerifyEquality() {
        Instant now = Instant.now();
        UserRecord user1 = new UserRecord(1L, 99999L, "developer", "Dev Nick", Role.USER, null, null, now);
        UserRecord user2 = new UserRecord(1L, 99999L, "developer", "Dev Nick", Role.USER, null, null, now);

        assertEquals(1L, user1.id());
        assertEquals(99999L, user1.telegramId());
        assertEquals("developer", user1.username());
        assertEquals("Dev Nick", user1.displayName());
        assertEquals(Role.USER, user1.role());
        assertNull(user1.bannedUntil());
        assertNull(user1.banReason());
        assertEquals(now, user1.createdAt());

        assertEquals(user1, user2);
        assertEquals(user1.hashCode(), user2.hashCode());
    }

    @Test
    @DisplayName("Should detect active, expired, and absent bans accurately")
    void shouldEvaluateBanStatus() {
        Instant now = Instant.parse("2026-05-01T12:00:00Z");

        UserRecord activeBan = new UserRecord(1L, 10L, "u", null, Role.USER, now.plusSeconds(60), "Spam", now);
        UserRecord expiredBan = new UserRecord(2L, 20L, "u", null, Role.USER, now.minusSeconds(1), "Old", now);
        UserRecord boundaryBan = new UserRecord(3L, 30L, "u", null, Role.USER, now, "Boundary", now);
        UserRecord noBan = new UserRecord(4L, 40L, "u", null, Role.USER, null, null, now);

        assertTrue(activeBan.isBanned(now));
        assertFalse(expiredBan.isBanned(now));
        assertFalse(boundaryBan.isBanned(now));
        assertFalse(noBan.isBanned(now));
    }

    @Test
    @DisplayName("Should resolve effectiveAuthorName with priority displayName > @username > Anonymous")
    void shouldResolveEffectiveAuthorName() {
        Instant now = Instant.now();

        UserRecord withDisplayName = new UserRecord(1L, 10L, "jdoe", "Senior Dev", Role.USER, null, null, now);
        UserRecord withBlankDisplayName = new UserRecord(2L, 20L, "jdoe", "   ", Role.USER, null, null, now);
        UserRecord withoutUsername = new UserRecord(3L, 30L, null, null, Role.USER, null, null, now);
        UserRecord withBlankBoth = new UserRecord(4L, 40L, "  ", "", Role.USER, null, null, now);

        assertEquals("Senior Dev", withDisplayName.effectiveAuthorName());
        assertEquals("@jdoe", withBlankDisplayName.effectiveAuthorName());
        assertEquals("Anonymous", withoutUsername.effectiveAuthorName());
        assertEquals("Anonymous", withBlankBoth.effectiveAuthorName());
    }
}
