package ua.terminal.model.dto;

import java.util.Optional;

/**
 * Typed representation of inline keyboard callback payloads, centralizing both parsing
 * and payload construction so routers, handlers, and keyboard builders stay in sync.
 *
 * @param action   the parsed {@link Action} type
 * @param targetId optional numeric target identifier (such as post ID or page number)
 * @param argument optional string parameter (such as category, period, reaction, or rejection reason)
 */
public record CallbackData(
        Action action,
        Long targetId,
        String argument
) {
    /**
     * Supported inline callback actions along with whether each action requires administrator privileges.
     */
    public enum Action {
        NICKNAME_USE_USERNAME(false),
        NICKNAME_ANONYMOUS(false),
        NICKNAME_CANCEL(false),
        SELECT_CATEGORY(false),
        SKIP_URL(false),
        BACK_STEP(false),
        CONFIRM_POST(false),
        CANCEL_POST(false),
        MY_POSTS_PAGE(false),
        USER_STATS_PERIOD(false),
        ADMIN_STATS_PERIOD(true),
        REACT_POST(false),
        APPROVE_POST(true),
        REJECT_MENU(true),
        REJECT_CONFIRM(true),
        REJECT_BACK(true),
        /** Closes the current inline view and returns to the main menu prompt. */
        CLOSE_VIEW(false),
        /** Removes an active ban from a user by their internal database ID. */
        UNBAN_USER(true),
        BAN_USER_24H(true);

        private final boolean adminOnly;

        Action(boolean adminOnly) {
            this.adminOnly = adminOnly;
        }

        /**
         * Indicates whether invoking this action requires administrator privileges.
         *
         * @return {@code true} if restricted to administrators, {@code false} otherwise
         */
        public boolean isAdminOnly() {
            return adminOnly;
        }
    }

    /**
     * Parses a raw Telegram callback payload string into a typed {@link CallbackData} instance.
     *
     * @param rawData the raw callback payload received from Telegram
     * @return an {@link Optional} containing the parsed {@link CallbackData}, or empty if unrecognized or malformed
     */
    public static Optional<CallbackData> parse(String rawData) {
        if (rawData == null || rawData.isBlank()) {
            return Optional.empty();
        }

        try {
            return switch (rawData) {
                case "nick_username" -> Optional.of(new CallbackData(Action.NICKNAME_USE_USERNAME, null, null));
                case "nick_anon" -> Optional.of(new CallbackData(Action.NICKNAME_ANONYMOUS, null, null));
                case "nick_cancel" -> Optional.of(new CallbackData(Action.NICKNAME_CANCEL, null, null));
                case "post_skip_url" -> Optional.of(new CallbackData(Action.SKIP_URL, null, null));
                case "post_back" -> Optional.of(new CallbackData(Action.BACK_STEP, null, null));
                case "post_confirm" -> Optional.of(new CallbackData(Action.CONFIRM_POST, null, null));
                case "post_cancel" -> Optional.of(new CallbackData(Action.CANCEL_POST, null, null));
                case "close_view" -> Optional.of(new CallbackData(Action.CLOSE_VIEW, null, null));
                default -> parsePrefixed(rawData);
            };
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /**
     * Parses parameterized callback payloads that encode target IDs or arguments via known prefixes
     * (including multi-part payloads {@code react_<postId>_<REACTION_TYPE>} and {@code reject_do_<postId>_<REASON>}).
     *
     * @param rawData the non-blank callback payload to parse
     * @return an {@link Optional} containing the parsed {@link CallbackData}, or empty if no prefix matches
     */
    private static Optional<CallbackData> parsePrefixed(String rawData) {
        if (rawData.startsWith("cat_")) {
            return Optional.of(new CallbackData(Action.SELECT_CATEGORY, null, rawData.substring(4)));
        }
        if (rawData.startsWith("myposts_")) {
            return Optional.of(new CallbackData(Action.MY_POSTS_PAGE, Long.parseLong(rawData.substring(8)), null));
        }
        if (rawData.startsWith("ustats_")) {
            return Optional.of(new CallbackData(Action.USER_STATS_PERIOD, null, rawData.substring(7)));
        }
        if (rawData.startsWith("astats_")) {
            return Optional.of(new CallbackData(Action.ADMIN_STATS_PERIOD, null, rawData.substring(7)));
        }
        if (rawData.startsWith("react_")) {
            String[] parts = rawData.split("_", 3);
            if (parts.length == 3) {
                return Optional.of(new CallbackData(Action.REACT_POST, Long.parseLong(parts[1]), parts[2]));
            }
        }
        if (rawData.startsWith("approve_")) {
            return Optional.of(new CallbackData(Action.APPROVE_POST, Long.parseLong(rawData.substring(8)), null));
        }
        if (rawData.startsWith("reject_menu_")) {
            return Optional.of(new CallbackData(Action.REJECT_MENU, Long.parseLong(rawData.substring(12)), null));
        }
        if (rawData.startsWith("reject_do_")) {
            String[] parts = rawData.split("_", 4);
            if (parts.length == 4) {
                return Optional.of(new CallbackData(Action.REJECT_CONFIRM, Long.parseLong(parts[2]), parts[3]));
            }
        }
        if (rawData.startsWith("reject_back_")) {
            return Optional.of(new CallbackData(Action.REJECT_BACK, Long.parseLong(rawData.substring(12)), null));
        }
        if (rawData.startsWith("ban24_")) {
            return Optional.of(new CallbackData(Action.BAN_USER_24H, Long.parseLong(rawData.substring(6)), null));
        }
        if (rawData.startsWith("unban_")) {
            return Optional.of(new CallbackData(Action.UNBAN_USER, Long.parseLong(rawData.substring(6)), null));
        }
        return Optional.empty();
    }

    /** Builds a callback payload for selecting a post category. */
    public static String category(String categoryName) { return "cat_" + categoryName; }

    /** Builds a callback payload for navigating to a specific page of a user's posts. */
    public static String myPostsPage(int page) { return "myposts_" + page; }

    /** Builds a callback payload for switching the user statistics period. */
    public static String userStats(String periodName) { return "ustats_" + periodName; }

    /** Builds a callback payload for switching the administrator statistics period. */
    public static String adminStats(String periodName) { return "astats_" + periodName; }

    /** Builds a callback payload for toggling a reaction on a published post. */
    public static String react(Long postId, String reactionName) { return "react_" + postId + "_" + reactionName; }

    /** Builds a callback payload for approving and publishing a pending post. */
    public static String approve(Long postId) { return "approve_" + postId; }

    /** Builds a callback payload for opening the rejection reason menu for a post. */
    public static String rejectMenu(Long postId) { return "reject_menu_" + postId; }

    /** Builds a callback payload for confirming post rejection with a specific reason key. */
    public static String rejectConfirm(Long postId, String reasonName) { return "reject_do_" + postId + "_" + reasonName; }

    /** Builds a callback payload for returning from the rejection menu back to the moderation card. */
    public static String rejectBack(Long postId) { return "reject_back_" + postId; }

    /** Builds a callback payload for banning a post's author for 24 hours. */
    public static String ban24h(Long postId) { return "ban24_" + postId; }

    /** Builds a callback payload for unbanning a user by their internal database ID. */
    public static String unban(Long userId) { return "unban_" + userId; }
}
