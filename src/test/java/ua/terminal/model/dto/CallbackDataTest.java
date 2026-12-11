package ua.terminal.model.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.model.dto.CallbackData.Action;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CallbackDataTest {

    @Test
    @DisplayName("Should parse fixed callback actions accurately")
    void shouldParseFixedActions() {
        assertEquals(Optional.of(new CallbackData(Action.NICKNAME_USE_USERNAME, null, null)), CallbackData.parse("nick_username"));
        assertEquals(Optional.of(new CallbackData(Action.NICKNAME_ANONYMOUS, null, null)), CallbackData.parse("nick_anon"));
        assertEquals(Optional.of(new CallbackData(Action.NICKNAME_CANCEL, null, null)), CallbackData.parse("nick_cancel"));
        assertEquals(Optional.of(new CallbackData(Action.SKIP_URL, null, null)), CallbackData.parse("post_skip_url"));
        assertEquals(Optional.of(new CallbackData(Action.BACK_STEP, null, null)), CallbackData.parse("post_back"));
        assertEquals(Optional.of(new CallbackData(Action.CONFIRM_POST, null, null)), CallbackData.parse("post_confirm"));
        assertEquals(Optional.of(new CallbackData(Action.CANCEL_POST, null, null)), CallbackData.parse("post_cancel"));
        assertEquals(Optional.of(new CallbackData(Action.CLOSE_VIEW, null, null)), CallbackData.parse("close_view"));
    }

    @Test
    @DisplayName("Should round-trip parameterized callback payloads built by helper methods")
    void shouldParsePrefixedPayloads() {
        assertEquals(Optional.of(new CallbackData(Action.SELECT_CATEGORY, null, "RELEASE")),
                CallbackData.parse(CallbackData.category("RELEASE")));
        assertEquals(Optional.of(new CallbackData(Action.MY_POSTS_PAGE, 2L, null)),
                CallbackData.parse(CallbackData.myPostsPage(2)));
        assertEquals(Optional.of(new CallbackData(Action.USER_STATS_PERIOD, null, "THIS_WEEK")),
                CallbackData.parse(CallbackData.userStats("THIS_WEEK")));
        assertEquals(Optional.of(new CallbackData(Action.ADMIN_STATS_PERIOD, null, "ALL_TIME")),
                CallbackData.parse(CallbackData.adminStats("ALL_TIME")));
        assertEquals(Optional.of(new CallbackData(Action.REACT_POST, 42L, "FIRE")),
                CallbackData.parse(CallbackData.react(42L, "FIRE")));
        assertEquals(Optional.of(new CallbackData(Action.APPROVE_POST, 15L, null)),
                CallbackData.parse(CallbackData.approve(15L)));
        assertEquals(Optional.of(new CallbackData(Action.REJECT_MENU, 15L, null)),
                CallbackData.parse(CallbackData.rejectMenu(15L)));
        assertEquals(Optional.of(new CallbackData(Action.REJECT_CONFIRM, 15L, "OFF_TOPIC")),
                CallbackData.parse(CallbackData.rejectConfirm(15L, "OFF_TOPIC")));
        assertEquals(Optional.of(new CallbackData(Action.REJECT_BACK, 15L, null)),
                CallbackData.parse(CallbackData.rejectBack(15L)));
        assertEquals(Optional.of(new CallbackData(Action.BAN_USER_24H, 15L, null)),
                CallbackData.parse(CallbackData.ban24h(15L)));
        assertEquals(Optional.of(new CallbackData(Action.UNBAN_USER, 7L, null)),
                CallbackData.parse(CallbackData.unban(7L)));
    }

    @Test
    @DisplayName("Should return empty Optional for null, blank, unknown, or malformed payloads")
    void shouldReturnEmptyForInvalidPayloads() {
        assertTrue(CallbackData.parse(null).isEmpty());
        assertTrue(CallbackData.parse("").isEmpty());
        assertTrue(CallbackData.parse("   ").isEmpty());
        assertTrue(CallbackData.parse("unknown_action").isEmpty());
        assertTrue(CallbackData.parse("approve_notanumber").isEmpty());
        assertTrue(CallbackData.parse("react_42").isEmpty());
        assertTrue(CallbackData.parse("react_abc_FIRE").isEmpty());
        assertTrue(CallbackData.parse("reject_do_10").isEmpty());
        assertTrue(CallbackData.parse("unban_xyz").isEmpty());
    }

    @Test
    @DisplayName("Should enforce adminOnly RBAC flags on administrative actions only")
    void shouldExposeCorrectAdminOnlyFlags() {
        assertTrue(Action.ADMIN_STATS_PERIOD.isAdminOnly());
        assertTrue(Action.APPROVE_POST.isAdminOnly());
        assertTrue(Action.REJECT_MENU.isAdminOnly());
        assertTrue(Action.REJECT_CONFIRM.isAdminOnly());
        assertTrue(Action.REJECT_BACK.isAdminOnly());
        assertTrue(Action.BAN_USER_24H.isAdminOnly());
        assertTrue(Action.UNBAN_USER.isAdminOnly());

        assertFalse(Action.SELECT_CATEGORY.isAdminOnly());
        assertFalse(Action.REACT_POST.isAdminOnly());
        assertFalse(Action.MY_POSTS_PAGE.isAdminOnly());
        assertFalse(Action.CLOSE_VIEW.isAdminOnly());
    }
}
