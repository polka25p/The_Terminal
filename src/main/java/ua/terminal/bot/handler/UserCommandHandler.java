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

public class UserCommandHandler {
    private static final String BTN_NEW_POST = "📝 Запропонувати пост";
    private static final String BTN_MODERATION_QUEUE = "🛠 Черга модерації";

    private static final int MAX_TITLE_LENGTH = 120;
    private static final int MAX_CONTENT_LENGTH = 3000;

    private final TerminalBot bot;
    private final SessionManager sessionManager;
    private final UserService userService;
    private final PostService postService;

    public UserCommandHandler(TerminalBot bot,
                              SessionManager sessionManager,
                              UserService userService,
                              PostService postService) {
        this.bot = bot;
        this.sessionManager = sessionManager;
        this.userService = userService;
        this.postService = postService;
    }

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

    private InlineKeyboardMarkup buildCancelKeyboard() {
        return new InlineKeyboardMarkup(List.of(
                List.of(inlineBtn("❌ Скасувати", "post_cancel"))
        ));
    }

    private InlineKeyboardMarkup buildSourceUrlKeyboard() {
        return new InlineKeyboardMarkup(List.of(
                List.of(
                        inlineBtn("⏭ Пропустити", "post_skip_url"),
                        inlineBtn("❌ Скасувати", "post_cancel")
                )
        ));
    }

    private InlineKeyboardMarkup buildConfirmKeyboard() {
        return new InlineKeyboardMarkup(List.of(
                List.of(
                        inlineBtn("✅ Надіслати на модерацію", "post_confirm"),
                        inlineBtn("❌ Скасувати", "post_cancel")
                )
        ));
    }

    private InlineKeyboardMarkup buildModerationKeyboard(Long postId) {
        return new InlineKeyboardMarkup(List.of(
                List.of(
                        inlineBtn("✅ Опублікувати", "approve_" + postId),
                        inlineBtn("❌ Відхилити", "reject_" + postId)
                )
        ));
    }

    private InlineKeyboardButton inlineBtn(String text, String callbackData) {
        InlineKeyboardButton btn = new InlineKeyboardButton();
        btn.setText(text);
        btn.setCallbackData(callbackData);
        return btn;
    }

    private String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
