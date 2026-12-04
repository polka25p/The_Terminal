package ua.terminal.bot.handler;

import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import ua.terminal.bot.TerminalBot;
import ua.terminal.bot.fsm.SessionManager;
import ua.terminal.config.AppConfig;
import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.UserState;
import ua.terminal.service.PostService;
import ua.terminal.service.UserService;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles regular user text messages, commands, and inline callback queries,
 * driving the multi-step FSM wizard for drafting and submitting posts as well as admin queue viewing.
 */
public class UserCommandHandler {
    private static final String BTN_NEW_POST = "📝 Запропонувати пост";
    private static final String BTN_MODERATION_QUEUE = "🛠 Черга модерації";

    private static final int MAX_TITLE_LENGTH = 120;
    private static final int MAX_CONTENT_LENGTH = 3000;

    private final TerminalBot bot;
    private final SessionManager sessionManager;
    private final UserService userService;
    private final PostService postService;

    /**
     * Creates a new {@code UserCommandHandler} with the required bot, session, and service dependencies.
     *
     * @param bot            the {@link TerminalBot} used to send and edit Telegram messages
     * @param sessionManager the FSM session manager tracking user states and in-progress drafts
     * @param userService    the service managing user registration and admin role checks
     * @param postService    the service used to persist submitted drafts and retrieve pending posts
     */
    public UserCommandHandler(TerminalBot bot,
                              SessionManager sessionManager,
                              UserService userService,
                              PostService postService) {
        this.bot = bot;
        this.sessionManager = sessionManager;
        this.userService = userService;
        this.postService = postService;
    }

    /**
     * Processes an incoming text {@link Message} from a Telegram user.
     * Registers or updates the user, handles top-level commands and menu buttons,
     * and dispatches free-form input according to the user's current {@link UserState}.
     *
     * @param message the incoming Telegram text message
     */
    public void handleMessage(Message message) {
        User tgUser = message.getFrom();
        Long userId = tgUser.getId();
        String text = message.getText().trim();

        userService.registerOrUpdate(userId, tgUser.getUserName());
        boolean isAdmin = userService.isAdmin(userId);

        if ("/start".equals(text)) {
            sessionManager.clearSession(userId);
            bot.sendHtmlMessageSafe(
                    userId,
                    "📟 <b>The Terminal</b> активовано.\nОберіть дію на панелі нижче:",
                    buildMainMenu(isAdmin)
            );
            return;
        }

        if (BTN_NEW_POST.equals(text)) {
            startNewPostWizard(userId);
            return;
        }

        if (BTN_MODERATION_QUEUE.equals(text) && isAdmin) {
            sendPendingQueueToAdmin(userId);
            return;
        }

        UserState currentState = sessionManager.getUserState(userId);
        switch (currentState) {
            case AWAITING_TITLE -> handleTitleStep(userId, text);
            case AWAITING_CONTENT -> handleContentStep(userId, text);
            case AWAITING_SOURCE_URL -> handleSourceUrlStep(userId, text);
            case AWAITING_CATEGORY, AWAITING_CONFIRMATION -> bot.sendHtmlMessageSafe(
                    userId,
                    "Будь ласка, скористайтеся кнопками під повідомленням вище.",
                    null
            );
            case IDLE -> bot.sendHtmlMessageSafe(
                    userId,
                    "Натисніть кнопку <b>«📝 Запропонувати пост»</b> знизу, щоб створити публікацію.",
                    buildMainMenu(isAdmin)
            );
        }
    }

    /**
     * Processes user-facing inline keyboard {@link CallbackQuery} actions during the post creation wizard,
     * including cancellation, category selection, skipping the source URL, and confirming submission.
     *
     * @param callback the incoming Telegram callback query
     */
    public void handleCallback(CallbackQuery callback) {
        Long userId = callback.getFrom().getId();
        String data = callback.getData();
        Integer messageId = callback.getMessage().getMessageId();

        if ("post_cancel".equals(data)) {
            sessionManager.clearSession(userId);
            bot.answerCallbackSafe(callback.getId(), "Скасовано");
            bot.editHtmlMessageSafe(userId, messageId, "❌ Створення поста скасовано.");
            return;
        }

        if (data.startsWith("cat_") && sessionManager.getUserState(userId) == UserState.AWAITING_CATEGORY) {
            String categoryName = data.substring("cat_".length());
            PostCategory category = PostCategory.valueOf(categoryName);

            PostDraft draft = sessionManager.getDraft(userId).withCategory(category);
            sessionManager.updateDraft(userId, draft);
            sessionManager.setUserState(userId, UserState.AWAITING_TITLE);

            bot.answerCallbackSafe(callback.getId(), "Рубрика: " + category.name());
            bot.editHtmlMessageSafe(
                    userId,
                    messageId,
                    "📂 Рубрика: <b>[" + category.name() + "]</b>\n\nКрок 2/4. Введіть <b>заголовок</b> публікації (до " + MAX_TITLE_LENGTH + " символів):"
            );
            return;
        }

        if ("post_skip_url".equals(data) && sessionManager.getUserState(userId) == UserState.AWAITING_SOURCE_URL) {
            PostDraft draft = sessionManager.getDraft(userId).withSourceUrl(null);
            sessionManager.updateDraft(userId, draft);
            sessionManager.setUserState(userId, UserState.AWAITING_CONFIRMATION);

            bot.answerCallbackSafe(callback.getId(), "Джерело пропущено");
            sendPreviewMessage(userId, draft);
            return;
        }

        if ("post_confirm".equals(data) && sessionManager.getUserState(userId) == UserState.AWAITING_CONFIRMATION) {
            PostDraft draft = sessionManager.getDraft(userId);
            if (draft == null) {
                bot.answerCallbackSafe(callback.getId(), "Чернетку не знайдено");
                return;
            }

            PostRecord savedPost = postService.submitDraft(draft);
            sessionManager.clearSession(userId);

            bot.answerCallbackSafe(callback.getId(), "Надіслано!");
            bot.editHtmlMessageSafe(
                    userId,
                    messageId,
                    "✅ <b>Заявку #" + savedPost.id() + " прийнято!</b>\nПост передано на перевірку модератору."
            );

            notifyAdminAboutNewPost(savedPost, callback.getFrom().getUserName());
        }
    }

    /**
     * Initializes a fresh {@link PostDraft}, sets the user's state to {@link UserState#AWAITING_CATEGORY},
     * and prompts the user to choose a post category.
     *
     * @param userId the Telegram ID of the user starting a new post
     */
    private void startNewPostWizard(Long userId) {
        PostDraft emptyDraft = new PostDraft(userId, null, null, null, null);
        sessionManager.updateDraft(userId, emptyDraft);
        sessionManager.setUserState(userId, UserState.AWAITING_CATEGORY);

        bot.sendHtmlMessageSafe(
                userId,
                "📝 <b>Нова публікація</b>\n\nКрок 1/4. Оберіть тематичну рубрику:",
                buildCategoryKeyboard()
        );
    }

    /**
     * Validates and stores the post title, then advances the user to {@link UserState#AWAITING_CONTENT}.
     *
     * @param userId the Telegram ID of the user
     * @param title  the submitted post title
     */
    private void handleTitleStep(Long userId, String title) {
        if (title.length() > MAX_TITLE_LENGTH) {
            bot.sendHtmlMessageSafe(
                    userId,
                    "⚠️ Заголовок занадто довгий (" + title.length() + "/" + MAX_TITLE_LENGTH + "). Спробуйте коротше:",
                    buildCancelKeyboard()
            );
            return;
        }

        PostDraft draft = sessionManager.getDraft(userId).withTitle(title);
        sessionManager.updateDraft(userId, draft);
        sessionManager.setUserState(userId, UserState.AWAITING_CONTENT);

        bot.sendHtmlMessageSafe(
                userId,
                "Крок 3/4. Надішліть <b>основний текст</b> поста (до " + MAX_CONTENT_LENGTH + " символів):",
                buildCancelKeyboard()
        );
    }

    /**
     * Validates and stores the main post content, then advances the user to {@link UserState#AWAITING_SOURCE_URL}.
     *
     * @param userId  the Telegram ID of the user
     * @param content the submitted post body text
     */
    private void handleContentStep(Long userId, String content) {
        if (content.length() > MAX_CONTENT_LENGTH) {
            bot.sendHtmlMessageSafe(
                    userId,
                    "⚠️ Текст занадто довгий (" + content.length() + "/" + MAX_CONTENT_LENGTH + "). Скоротіть його:",
                    buildCancelKeyboard()
            );
            return;
        }

        PostDraft draft = sessionManager.getDraft(userId).withContent(content);
        sessionManager.updateDraft(userId, draft);
        sessionManager.setUserState(userId, UserState.AWAITING_SOURCE_URL);

        bot.sendHtmlMessageSafe(
                userId,
                "Крок 4/4. Вставте <b>посилання на джерело</b> (URL) або натисніть «Пропустити»:",
                buildSourceUrlKeyboard()
        );
    }

    /**
     * Validates that the provided source URL uses {@code http://} or {@code https://}, stores it in the draft,
     * advances the user to {@link UserState#AWAITING_CONFIRMATION}, and sends a formatted preview.
     *
     * @param userId the Telegram ID of the user
     * @param url    the submitted source URL
     */
    private void handleSourceUrlStep(Long userId, String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            bot.sendHtmlMessageSafe(
                    userId,
                    "⚠️ Посилання має починатися з <code>http://</code> або <code>https://</code>. Введіть коректний URL або натисніть «Пропустити»:",
                    buildSourceUrlKeyboard()
            );
            return;
        }

        PostDraft draft = sessionManager.getDraft(userId).withSourceUrl(url);
        sessionManager.updateDraft(userId, draft);
        sessionManager.setUserState(userId, UserState.AWAITING_CONFIRMATION);

        sendPreviewMessage(userId, draft);
    }

    /**
     * Sends an HTML-formatted preview of the completed {@link PostDraft} along with confirmation buttons.
     *
     * @param userId the Telegram ID of the user
     * @param draft  the completed post draft to preview
     */
    private void sendPreviewMessage(Long userId, PostDraft draft) {
        StringBuilder sb = new StringBuilder();
        sb.append("📟 <b>Попередній перегляд:</b>\n\n");
        sb.append("<code>[").append(draft.category().name()).append("]</code> <b>")
                .append(escapeHtml(draft.title())).append("</b>\n\n");
        sb.append(escapeHtml(draft.content())).append("\n");

        if (draft.sourceUrl() != null && !draft.sourceUrl().isBlank()) {
            sb.append("\n🔗 <a href=\"").append(escapeHtml(draft.sourceUrl())).append("\">Джерело</a>");
        }

        bot.sendHtmlMessageSafe(userId, sb.toString(), buildConfirmKeyboard());
    }

    /**
     * Sends a moderation card for a newly submitted post to the configured administrator, if an admin ID is set.
     *
     * @param post           the persisted {@link PostRecord} awaiting moderation
     * @param authorUsername the author's Telegram username, or {@code null} if unavailable
     */
    private void notifyAdminAboutNewPost(PostRecord post, String authorUsername) {
        Long adminId = AppConfig.getAdminTelegramId();
        if (adminId == null || adminId == 0L) {
            return;
        }

        String author = (authorUsername != null && !authorUsername.isBlank())
                ? "@" + escapeHtml(authorUsername)
                : "ID: " + post.authorId();

        String card = buildModerationCardText(post, author);
        bot.sendHtmlMessageSafe(adminId, card, buildModerationKeyboard(post.id()));
    }

    /**
     * Sends all currently pending posts as moderation cards to the specified administrator,
     * or notifies them if the queue is empty.
     *
     * @param adminId the Telegram ID of the administrator requesting the queue
     */
    private void sendPendingQueueToAdmin(Long adminId) {
        List<PostRecord> pending = postService.getPendingPosts();
        if (pending.isEmpty()) {
            bot.sendHtmlMessageSafe(adminId, "✅ Черга модерації порожня.", null);
            return;
        }

        for (PostRecord post : pending) {
            String card = buildModerationCardText(post, "author_id=" + post.authorId());
            bot.sendHtmlMessageSafe(adminId, card, buildModerationKeyboard(post.id()));
        }
    }

    /**
     * Formats an HTML moderation card describing a pending post for administrator review.
     *
     * @param post        the {@link PostRecord} to format
     * @param authorLabel the display label identifying the post author
     * @return the HTML-formatted moderation card text
     */
    private String buildModerationCardText(PostRecord post, String authorLabel) {
        StringBuilder sb = new StringBuilder();
        sb.append("🛠 <b>Заявка на модерацію #").append(post.id()).append("</b>\n");
        sb.append("👤 Автор: ").append(authorLabel).append("\n");
        sb.append("📂 Рубрика: <code>[").append(post.category().name()).append("]</code>\n");
        sb.append("────────────────────\n\n");
        sb.append("<b>").append(escapeHtml(post.title())).append("</b>\n\n");
        sb.append(escapeHtml(post.content())).append("\n");

        if (post.sourceUrl() != null && !post.sourceUrl().isBlank()) {
            sb.append("\n🔗 Джерело: ").append(escapeHtml(post.sourceUrl()));
        }
        return sb.toString();
    }

    /**
     * Builds the main reply keyboard menu, including the moderation queue button for administrators.
     *
     * @param isAdmin {@code true} if the user has administrator privileges
     * @return the configured {@link ReplyKeyboardMarkup}
     */
    private ReplyKeyboardMarkup buildMainMenu(boolean isAdmin) {
        KeyboardRow row = new KeyboardRow();
        row.add(BTN_NEW_POST);
        if (isAdmin) {
            row.add(BTN_MODERATION_QUEUE);
        }
        ReplyKeyboardMarkup markup = new ReplyKeyboardMarkup();
        markup.setKeyboard(List.of(row));
        markup.setResizeKeyboard(true);
        return markup;
    }

    /**
     * Builds the inline keyboard for selecting a {@link PostCategory} or cancelling post creation.
     *
     * @return the category selection {@link InlineKeyboardMarkup}
     */
    private InlineKeyboardMarkup buildCategoryKeyboard() {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        rows.add(List.of(
                inlineBtn("🚀 RELEASE", "cat_" + PostCategory.RELEASE.name()),
                inlineBtn("📰 NEWS", "cat_" + PostCategory.NEWS.name())
        ));
        rows.add(List.of(
                inlineBtn("💬 DISCUSS", "cat_" + PostCategory.DISCUSS.name()),
                inlineBtn("💡 TIL", "cat_" + PostCategory.TIL.name())
        ));
        rows.add(List.of(inlineBtn("❌ Скасувати", "post_cancel")));
        return new InlineKeyboardMarkup(rows);
    }

    /**
     * Builds a single-button inline keyboard allowing the user to cancel the current post wizard.
     *
     * @return the cancel {@link InlineKeyboardMarkup}
     */
    private InlineKeyboardMarkup buildCancelKeyboard() {
        return new InlineKeyboardMarkup(List.of(
                List.of(inlineBtn("❌ Скасувати", "post_cancel"))
        ));
    }

    /**
     * Builds the inline keyboard for the source URL step, offering skip and cancel actions.
     *
     * @return the source URL {@link InlineKeyboardMarkup}
     */
    private InlineKeyboardMarkup buildSourceUrlKeyboard() {
        return new InlineKeyboardMarkup(List.of(
                List.of(
                        inlineBtn("⏭ Пропустити", "post_skip_url"),
                        inlineBtn("❌ Скасувати", "post_cancel")
                )
        ));
    }

    /**
     * Builds the inline keyboard for confirming or cancelling submission of a previewed draft.
     *
     * @return the confirmation {@link InlineKeyboardMarkup}
     */
    private InlineKeyboardMarkup buildConfirmKeyboard() {
        return new InlineKeyboardMarkup(List.of(
                List.of(
                        inlineBtn("✅ Надіслати на модерацію", "post_confirm"),
                        inlineBtn("❌ Скасувати", "post_cancel")
                )
        ));
    }

    /**
     * Builds the inline keyboard with approve and reject actions for moderating a specific post.
     *
     * @param postId the unique ID of the post being moderated
     * @return the moderation {@link InlineKeyboardMarkup}
     */
    private InlineKeyboardMarkup buildModerationKeyboard(Long postId) {
        return new InlineKeyboardMarkup(List.of(
                List.of(
                        inlineBtn("✅ Опублікувати", "approve_" + postId),
                        inlineBtn("❌ Відхилити", "reject_" + postId)
                )
        ));
    }

    /**
     * Creates an {@link InlineKeyboardButton} with the given label text and callback data.
     *
     * @param text         the visible button caption
     * @param callbackData the callback payload sent when the button is pressed
     * @return the configured {@link InlineKeyboardButton}
     */
    private InlineKeyboardButton inlineBtn(String text, String callbackData) {
        InlineKeyboardButton btn = new InlineKeyboardButton();
        btn.setText(text);
        btn.setCallbackData(callbackData);
        return btn;
    }

    /**
     * Escapes special HTML characters ({@code &}, {@code <}, {@code >}) for safe rendering in Telegram HTML parse mode.
     *
     * @param text the raw text to escape, or {@code null}
     * @return the HTML-escaped string, or an empty string if {@code text} is {@code null}
     */
    private String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
