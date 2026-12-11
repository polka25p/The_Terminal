package ua.terminal.bot.view;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import ua.terminal.model.dto.CallbackData;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.ReactionType;
import ua.terminal.model.enums.RejectionReason;
import ua.terminal.model.enums.StatsPeriod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Factory for building Telegram reply and inline keyboards used across menus,
 * post creation wizard, moderation cards, statistics, and channel reactions.
 */
public final class KeyboardFactory {

    public static final String BTN_NEW_POST = "📝 Запропонувати пост";
    public static final String BTN_MY_POSTS = "🗂 Мої пости";
    public static final String BTN_USER_STATS = "📊 Моя статистика";
    public static final String BTN_CHANGE_NICK = "🎭 Змінити нікнейм";
    public static final String BTN_ADMIN_QUEUE = "🛠 Черга модерації";
    public static final String BTN_ADMIN_STATS = "📈 Аналітика каналу";
    public static final String BTN_ADMIN_BANNED = "🔓 Заблоковані";

    private KeyboardFactory() {
    }

    /**
     * Builds the main reply keyboard menu, appending moderator shortcuts when {@code isAdmin} is {@code true}.
     *
     * @param isAdmin whether the user has administrator privileges
     * @return the configured {@link ReplyKeyboardMarkup}
     */
    public static ReplyKeyboardMarkup mainMenu(boolean isAdmin) {
        List<KeyboardRow> rows = new ArrayList<>();

        KeyboardRow row1 = new KeyboardRow();
        row1.add(BTN_NEW_POST);
        row1.add(BTN_MY_POSTS);
        rows.add(row1);

        KeyboardRow row2 = new KeyboardRow();
        row2.add(BTN_USER_STATS);
        row2.add(BTN_CHANGE_NICK);
        rows.add(row2);

        if (isAdmin) {
            KeyboardRow adminRow1 = new KeyboardRow();
            adminRow1.add(BTN_ADMIN_QUEUE);
            adminRow1.add(BTN_ADMIN_STATS);
            rows.add(adminRow1);

            KeyboardRow adminRow2 = new KeyboardRow();
            adminRow2.add(BTN_ADMIN_BANNED);
            rows.add(adminRow2);
        }

        return ReplyKeyboardMarkup.builder()
                .keyboard(rows)
                .resizeKeyboard(true)
                .build();
    }

    /**
     * Builds the inline keyboard for choosing a public author display name.
     *
     * @param telegramUsername the user's Telegram handle without {@code @}, or {@code null} if unset
     * @param allowCancel      whether to include a cancel button
     * @return the nickname selection {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup nicknameSelection(String telegramUsername, boolean allowCancel) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        if (telegramUsername != null && !telegramUsername.isBlank()) {
            rows.add(List.of(button("👤 Використати @" + telegramUsername, "nick_username")));
        }
        rows.add(List.of(button("🕵️ Залишитись Anonymous", "nick_anon")));

        if (allowCancel) {
            rows.add(List.of(button("❌ Скасувати", "nick_cancel")));
        }
        return new InlineKeyboardMarkup(rows);
    }

    /**
     * Builds the inline keyboard for selecting a {@link PostCategory} during step 1 of the post wizard.
     *
     * @return the category selection {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup categorySelection() {
        List<List<InlineKeyboardButton>> rows = List.of(
                List.of(
                        button("🚀 RELEASE", CallbackData.category(PostCategory.RELEASE.name())),
                        button("📰 NEWS", CallbackData.category(PostCategory.NEWS.name()))
                ),
                List.of(
                        button("💬 DISCUSS", CallbackData.category(PostCategory.DISCUSS.name())),
                        button("💡 TIL", CallbackData.category(PostCategory.TIL.name()))
                ),
                List.of(button("❌ Скасувати", "post_cancel"))
        );
        return new InlineKeyboardMarkup(rows);
    }

    /**
     * Builds an inline keyboard with back and cancel buttons for intermediate wizard steps.
     *
     * @return the navigation {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup stepBackAndCancel() {
        return new InlineKeyboardMarkup(List.of(
                List.of(
                        button("⬅️ Назад", "post_back"),
                        button("❌ Скасувати", "post_cancel")
                )
        ));
    }

    /**
     * Builds the inline keyboard for the optional source URL step with skip, back, and cancel actions.
     *
     * @return the source URL step {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup sourceUrlStep() {
        return new InlineKeyboardMarkup(List.of(
                List.of(button("⏭ Пропустити посилання", "post_skip_url")),
                List.of(
                        button("⬅️ Назад", "post_back"),
                        button("❌ Скасувати", "post_cancel")
                )
        ));
    }

    /**
     * Builds the inline keyboard for confirming, navigating back, or cancelling a previewed post draft.
     *
     * @return the confirmation {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup draftConfirmation() {
        return new InlineKeyboardMarkup(List.of(
                List.of(button("✅ Надіслати на модерацію", "post_confirm")),
                List.of(
                        button("⬅️ Назад", "post_back"),
                        button("❌ Скасувати", "post_cancel")
                )
        ));
    }

    /**
     * Builds previous/next pagination buttons and a back button for a user's post list.
     *
     * @param page       zero-based current page index
     * @param totalPages total number of available pages
     * @return the pagination {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup myPostsPagination(int page, int totalPages) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        List<InlineKeyboardButton> navRow = new ArrayList<>();
        if (page > 0) {
            navRow.add(button("⬅️ Попередні", CallbackData.myPostsPage(page - 1)));
        }
        if (page + 1 < totalPages) {
            navRow.add(button("Наступні ➡️", CallbackData.myPostsPage(page + 1)));
        }
        if (!navRow.isEmpty()) {
            rows.add(navRow);
        }
        rows.add(List.of(button("⬅️ Назад", "close_view")));
        return new InlineKeyboardMarkup(rows);
    }

    /**
     * Builds the inline keyboard for switching {@link StatsPeriod} intervals
     * and closing the view to return to the main menu.
     *
     * @param isAdminStats {@code true} for channel-wide admin stats callbacks, {@code false} for personal user stats
     * @return the period selector {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup statsPeriods(boolean isAdminStats) {
        List<List<InlineKeyboardButton>> rows = List.of(
                List.of(
                        periodButton(StatsPeriod.THIS_WEEK, isAdminStats),
                        periodButton(StatsPeriod.PREV_WEEK, isAdminStats)
                ),
                List.of(
                        periodButton(StatsPeriod.THIS_MONTH, isAdminStats),
                        periodButton(StatsPeriod.PREV_MONTH, isAdminStats)
                ),
                List.of(periodButton(StatsPeriod.ALL_TIME, isAdminStats)),
                List.of(button("⬅️ Назад", "close_view"))
        );
        return new InlineKeyboardMarkup(rows);
    }

    /**
     * Builds the inline reaction bar displayed beneath a published channel post.
     *
     * @param postId the unique ID of the published post
     * @param counts current reaction counts keyed by {@link ReactionType}
     * @return the reactions {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup channelReactions(Long postId, Map<ReactionType, Integer> counts) {
        List<InlineKeyboardButton> row = new ArrayList<>();
        for (ReactionType type : ReactionType.values()) {
            int count = counts.getOrDefault(type, 0);
            String label = count > 0 ? type.getEmoji() + " " + count : type.getEmoji();
            row.add(button(label, CallbackData.react(postId, type.name())));
        }
        return new InlineKeyboardMarkup(List.of(row));
    }

    /**
     * Builds the administrator moderation keyboard (approve, reject, and 24-hour author ban) for a pending post.
     *
     * @param postId the unique ID of the pending post
     * @return the moderation {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup moderationActions(Long postId) {
        return new InlineKeyboardMarkup(List.of(
                List.of(
                        button("✅ Опублікувати", CallbackData.approve(postId)),
                        button("❌ Відхилити", CallbackData.rejectMenu(postId))
                ),
                List.of(button("🔨 Бан автора на 24 год", CallbackData.ban24h(postId)))
        ));
    }

    /**
     * Builds the inline keyboard listing predefined {@link RejectionReason} options for rejecting a post.
     *
     * @param postId the unique ID of the post being rejected
     * @return the rejection reason {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup rejectionReasons(Long postId) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (RejectionReason reason : RejectionReason.values()) {
            rows.add(List.of(button(reason.getLabel(), CallbackData.rejectConfirm(postId, reason.name()))));
        }
        rows.add(List.of(button("➡️ Відхилити без причини", CallbackData.rejectConfirm(postId, "NONE"))));
        rows.add(List.of(button("⬅️ Назад до картки", CallbackData.rejectBack(postId))));
        return new InlineKeyboardMarkup(rows);
    }

    private static InlineKeyboardButton periodButton(StatsPeriod period, boolean isAdmin) {
        String data = isAdmin
                ? CallbackData.adminStats(period.name())
                : CallbackData.userStats(period.name());
        return button(period.getLabel(), data);
    }

    private static InlineKeyboardButton button(String text, String callbackData) {
        return InlineKeyboardButton.builder()
                .text(text)
                .callbackData(callbackData)
                .build();
    }

    /**
     * Builds an inline keyboard with a single button to unban the specified user.
     *
     * @param userId the internal database ID of the banned user
     * @return the unban {@link InlineKeyboardMarkup}
     */
    public static InlineKeyboardMarkup unbanKeyboard(Long userId) {
        return new InlineKeyboardMarkup(List.of(
                List.of(button("🔓 Розблокувати", CallbackData.unban(userId)))
        ));
    }
}