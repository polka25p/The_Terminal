package ua.terminal.bot.fsm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.UserState;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class SessionManagerTest {

    private SessionManager sessionManager;

    @BeforeEach
    void setUp() {
        sessionManager = new SessionManager();
    }

    @Test
    @DisplayName("Should default to IDLE, update state, and clear both state and draft on reset")
    void shouldManageUserStateAndDraftLifecycle() {
        Long userId = 1001L;
        assertEquals(UserState.IDLE, sessionManager.getState(userId));
        assertNull(sessionManager.getDraft(userId));

        PostDraft draft = PostDraft.empty(userId).withCategory(PostCategory.NEWS);
        sessionManager.setState(userId, UserState.AWAITING_TITLE);
        sessionManager.saveDraft(userId, draft);
        sessionManager.setLastPromptMessageId(userId, 555);

        assertEquals(UserState.AWAITING_TITLE, sessionManager.getState(userId));
        assertEquals(draft, sessionManager.getDraft(userId));
        assertEquals(555, sessionManager.getLastPromptMessageId(userId));

        sessionManager.setState(userId, null);
        sessionManager.setLastPromptMessageId(userId, null);
        assertEquals(UserState.IDLE, sessionManager.getState(userId));
        assertNull(sessionManager.getLastPromptMessageId(userId));

        sessionManager.setState(userId, UserState.AWAITING_CONTENT);
        sessionManager.setLastPromptMessageId(userId, 777);
        sessionManager.resetSession(userId);

        assertEquals(UserState.IDLE, sessionManager.getState(userId));
        assertNull(sessionManager.getDraft(userId));
        assertNull(sessionManager.getLastPromptMessageId(userId));
    }

    @Test
    @DisplayName("Should enforce 3 submissions per hour sliding window and allow again after expiration")
    void shouldEnforceSlidingWindowRateLimit() {
        Long userId = 2002L;
        Instant t0 = Instant.parse("2026-05-01T10:00:00Z");

        assertTrue(sessionManager.canSubmitPost(userId, t0));
        sessionManager.recordSubmission(userId, t0);
        sessionManager.recordSubmission(userId, t0.plusSeconds(600));
        sessionManager.recordSubmission(userId, t0.plusSeconds(1200));

        assertFalse(sessionManager.canSubmitPost(userId, t0.plusSeconds(1800)),
                "4th submission within 1 hour must be blocked");

        assertTrue(sessionManager.canSubmitPost(userId, t0.plusSeconds(3601)),
                "Once the oldest submission is older than 1 hour, user can submit again");
    }

    @Test
    @DisplayName("Should isolate rate limits per user")
    void shouldIsolateRateLimitsPerUser() {
        Instant now = Instant.parse("2026-05-01T10:00:00Z");
        sessionManager.recordSubmission(1L, now);
        sessionManager.recordSubmission(1L, now.plusSeconds(10));
        sessionManager.recordSubmission(1L, now.plusSeconds(20));

        assertFalse(sessionManager.canSubmitPost(1L, now.plusSeconds(30)));
        assertTrue(sessionManager.canSubmitPost(2L, now.plusSeconds(30)));
    }
}
