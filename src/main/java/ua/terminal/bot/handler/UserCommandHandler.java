package ua.terminal.bot.handler;

import ua.terminal.bot.view.HtmlEscaper;
import ua.terminal.bot.view.KeyboardFactory;
import ua.terminal.bot.MessageSender;
import ua.terminal.bot.view.PostMessageFormatter;
import ua.terminal.bot.fsm.SessionManager;
import ua.terminal.model.dto.CallbackContext;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.UserState;
import ua.terminal.service.PostService;
import ua.terminal.service.UserService;

import java.util.List;

/**
 * Handles user onboarding, public author nickname management, and paginated personal post history.
 */
public class UserCommandHandler {

    private static final int POSTS_PAGE_SIZE = 5;

    private final MessageSender sender;
    private final SessionManager sessionManager;
    private final UserService userService;
    private final PostService postService;
    private final String channelUsername;

    /**
     * Creates a new {@code UserCommandHandler} with the required bot and service dependencies.
     *
     * @param sender          outbound Telegram {@link MessageSender}
     * @param sessionManager  in-memory FSM state manager
     * @param userService     service managing user profiles and roles
     * @param postService     service querying user-authored posts
     * @param channelUsername public channel handle used to build post links
     */
    public UserCommandHandler(MessageSender sender,
                              SessionManager sessionManager,
                              UserService userService,
                              PostService postService,
                              String channelUsername) {
        this.sender = sender;
        this.sessionManager = sessionManager;
        this.userService = userService;
        this.postService = postService;
        this.channelUsername = channelUsername;
    }

    /**
     * Handles {@code /start} by resetting the session and either prompting first-time nickname onboarding
     * or displaying the main menu.
     *
     * @param user the registered {@link UserRecord}
     */
    public void handleStart(UserRecord user) {
        sessionManager.resetSession(user.telegramId());
        boolean isAdmin = userService.isAdmin(user.telegramId());

        if (user.displayName() == null || user.displayName().isBlank()) {
            sessionManager.setState(user.telegramId(), UserState.AWAITING_DISPLAY_NAME);
            sender.sendHtmlMessage(
                    user.telegramId(),
                    "📟 <b>Вітаємо у The Terminal!</b>\n\n"
                            + "Як підписувати ваші пости в каналі? Введіть бажаний псевдонім текстом "
                            + "(до 32 символів, наприклад <code>ghost_dev</code>) або оберіть варіант нижче:",
                    KeyboardFactory.nicknameSelection(user.username(), false)
            );
            return;
        }

        sender.sendHtmlMessage(
                user.telegramId(),
                "📟 <b>The Terminal готовий до роботи.</b>\n"
                        + "Ваш поточний підпис у каналі: <code>" + HtmlEscaper.escape(user.effectiveAuthorName()) + "</code>",
                KeyboardFactory.mainMenu(isAdmin)
        );
    }

    /**
     * Transitions the user into {@link UserState#AWAITING_DISPLAY_NAME} and prompts for a new public nickname.
     *
     * @param user the requesting {@link UserRecord}
     */
    public void promptChangeNickname(UserRecord user) {
        sessionManager.setState(user.telegramId(), UserState.AWAITING_DISPLAY_NAME);
        sender.sendHtmlMessage(
                user.telegramId(),
                "🎭 <b>Зміна публічного нікнейму</b>\n"
                        + "Поточний підпис: <code>" + HtmlEscaper.escape(user.effectiveAuthorName()) + "</code>\n\n"
                        + "Введіть новий псевдонім або натисніть одну з кнопок нижче:",
                KeyboardFactory.nicknameSelection(user.username(), true)
        );
    }

    /**
     * Validates and saves a custom text display name entered by the user.
     *
     * @param user the requesting {@link UserRecord}
     * @param text raw nickname input (must be 2–32 characters after trimming)
     */
    public void handleNicknameTextInput(UserRecord user, String text) {
        String clean = text == null ? "" : text.trim();
        if (clean.length() < 2 || clean.length() > 32) {
            sender.sendHtmlMessage(user.telegramId(), "⚠️ Псевдонім має містити від 2 до 32 символів. Спробуйте ще раз:");
            return;
        }
        applyNickname(user, clean);
    }

    /**
     * Sets the user's public author signature to their Telegram {@code @username} (or {@code Anonymous} if unset).
     *
     * @param ctx  originating callback context
     * @param user the requesting {@link UserRecord}
     */
    public void handleNicknameUseUsername(CallbackContext ctx, UserRecord user) {
        sender.answerCallback(ctx.callbackId(), "Обрано @username", false);
        String handle = (user.username() != null && !user.username().isBlank())
                ? "@" + user.username()
                : "Anonymous";
        applyNickname(user, handle);
    }

    /**
     * Sets the user's public author signature to {@code Anonymous}.
     *
     * @param ctx  originating callback context
     * @param user the requesting {@link UserRecord}
     */
    public void handleNicknameAnonymous(CallbackContext ctx, UserRecord user) {
        sender.answerCallback(ctx.callbackId(), "Обрано Anonymous", false);
        applyNickname(user, "Anonymous");
    }

    /**
     * Cancels an in-progress nickname change and returns the user to {@link UserState#IDLE}.
     *
     * @param ctx  originating callback context
     * @param user the requesting {@link UserRecord}
     */
    public void handleNicknameCancel(CallbackContext ctx, UserRecord user) {
        sender.answerCallback(ctx.callbackId(), "Скасовано", false);
        sessionManager.setState(user.telegramId(), UserState.IDLE);
        sender.editHtmlMessage(ctx.chatId(), ctx.messageId(), "✅ Зміну нікнейму скасовано.", null);
    }

    /**
     * Sends a new message displaying the requested page of the user's submitted posts.
     *
     * @param telegramId the user's Telegram ID
     * @param page       zero-based page index
     */
    public void showMyPosts(Long telegramId, int page) {
        int totalCount = postService.countUserPosts(telegramId);
        int totalPages = Math.max(1, (int) Math.ceil((double) totalCount / POSTS_PAGE_SIZE));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));

        List<PostRecord> posts = postService.getUserPosts(telegramId, POSTS_PAGE_SIZE, safePage * POSTS_PAGE_SIZE);
        String text = PostMessageFormatter.formatUserPostsPage(posts, safePage, totalPages, totalCount, channelUsername);

        sender.sendHtmlMessage(telegramId, text, KeyboardFactory.myPostsPagination(safePage, totalPages));
    }

    /**
     * Updates an existing post history message when the user clicks a pagination button.
     *
     * @param ctx  originating callback context
     * @param page zero-based target page index
     */
    public void handleMyPostsPageCallback(CallbackContext ctx, int page) {
        sender.answerCallback(ctx.callbackId(), "", false);
        int totalCount = postService.countUserPosts(ctx.userId());
        int totalPages = Math.max(1, (int) Math.ceil((double) totalCount / POSTS_PAGE_SIZE));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));

        List<PostRecord> posts = postService.getUserPosts(ctx.userId(), POSTS_PAGE_SIZE, safePage * POSTS_PAGE_SIZE);
        String text = PostMessageFormatter.formatUserPostsPage(posts, safePage, totalPages, totalCount, channelUsername);

        sender.editHtmlMessage(ctx.chatId(), ctx.messageId(), text, KeyboardFactory.myPostsPagination(safePage, totalPages));
    }

    private void applyNickname(UserRecord user, String newDisplayName) {
        userService.updateDisplayName(user.telegramId(), newDisplayName);
        sessionManager.setState(user.telegramId(), UserState.IDLE);
        boolean isAdmin = userService.isAdmin(user.telegramId());
        sender.sendHtmlMessage(
                user.telegramId(),
                "✅ Збережено! Ваші пости підписуватимуться як: <code>" + HtmlEscaper.escape(newDisplayName) + "</code>",
                KeyboardFactory.mainMenu(isAdmin)
        );
    }
}