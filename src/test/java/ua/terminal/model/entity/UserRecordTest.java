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
        UserRecord user1 = new UserRecord(1L, 99999L, "developer", Role.USER, now);
        UserRecord user2 = new UserRecord(1L, 99999L, "developer", Role.USER, now);

        assertEquals(1L, user1.id());
        assertEquals(99999L, user1.telegramId());
        assertEquals("developer", user1.username());
        assertEquals(Role.USER, user1.role());
        assertEquals(now, user1.createdAt());

        assertEquals(user1, user2);
        assertEquals(user1.hashCode(), user2.hashCode());
    }
}