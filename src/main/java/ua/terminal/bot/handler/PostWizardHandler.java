package ua.terminal.bot.handler;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import ua.terminal.bot.view.HtmlEscaper;
import ua.terminal.bot.view.KeyboardFactory;
import ua.terminal.bot.MessageSender;
import ua.terminal.bot.view.PostMessageFormatter;
import ua.terminal.bot.fsm.SessionManager;
import ua.terminal.model.dto.CallbackContext;
import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.UserState;
import ua.terminal.service.PostService;

import java.time.Instant;

/**
 * Drives the 4-step FSM post creation wizard (category, title, content, optional source URL, and preview confirmation),
 * enforcing hourly rate limits and notifying the administrator upon submission.
 */
public class PostWizardHandler {

    private static final int MAX_TITLE_LENGTH = 200;
    private static final int MAX_CONTENT_LENGTH = 3500;

    private final MessageSender sender;
    private final SessionManager sessionManager;
    private final PostService postService;
    private final Long adminTelegramId;

    /**
     * Creates a new {@code PostWizardHandler} with the required messaging, session, and post service dependencies.
     *
     * @param sender          outbound Telegram {@link MessageSender}
     * @param sessionManager  in-memory FSM state, draft, and rate-limit manager
     * @param postService     service used to persist submitted drafts
     * @param adminTelegramId configured administrator Telegram ID for new-post notifications
     */
    public PostWizardHandler(MessageSender sender,
                             SessionManager sessionManager,
                             PostService postService,
                             Long adminTelegramId) {
        this.sender = sender;
        this.sessionManager = sessionManager;
        this.postService = postService;
        this.adminTelegramId = adminTelegramId;
    }

    /**
     * Starts a fresh post creation wizard if the user has not exceeded the hourly submission rate limit.
     *
     * @param userId the user's Telegram ID
     */
    public void startWizard(Long userId) {
        if (!sessionManager.canSubmitPost(userId, Instant.now())) {
            sender.sendHtmlMessage(userId, "⏳ Ви досягли ліміту: не більше 3 заявок на годину. Спробуйте трохи пізніше.");
            return;
        }

        sessionManager.saveDraft(userId, PostDraft.empty(userId));
        sessionManager.setState(userId, UserState.AWAITING_CATEGORY);
        sendStepPrompt(
                userId,
                "📝 <b>Крок 1/4:</b> Оберіть рубрику публікації:",
                KeyboardFactory.categorySelection()
        );
    }

    /**
     * Records the selected {@link PostCategory} in the user's draft and advances to the title input step.
     *
     * @param ctx         originating callback context
     * @param categoryArg enum name of the chosen {@link PostCategory}
     */
    public void handleCategorySelected(CallbackContext ctx, String categoryArg) {
        PostDraft draft = sessionManager.getDraft(ctx.userId());
        if (draft == null) {
            sender.answerCallback(ctx.callbackId(), "Чернетку не знайдено. Почніть заново.", true);
            return;
        }

        PostCategory category = PostCategory.valueOf(categoryArg);
        sessionManager.saveDraft(ctx.userId(), draft.withCategory(category));
        sessionManager.setState(ctx.userId(), UserState.AWAITING_TITLE);

        sender.answerCallback(ctx.callbackId(), "Рубрика: " + category.name(), false);
        sender.editHtmlMessage(
                ctx.chatId(),
                ctx.messageId(),
                "📌 Рубрика: <code>[" + category.name() + "]</code>\n\n"
                        + "<b>Крок 2/4:</b> Введіть заголовок поста (до " + MAX_TITLE_LENGTH + " символів):",
                KeyboardFactory.stepBackAndCancel()
        );
    }

    /**
     * Processes free-form text input for the user's current wizard step (title, content, or source URL).
     *
     * @param user the authoring {@link UserRecord}
     * @param text raw text message submitted by the user
     */
    public void handleTextStep(UserRecord user, String text) {
        Long userId = user.telegramId();
        UserState state = sessionManager.getState(userId);
        PostDraft draft = sessionManager.getDraft(userId);

        if (draft == null) {
            sessionManager.resetSession(userId);
            return;
        }

        String trimmed = text == null ? "" : text.trim();

        switch (state) {
            case AWAITING_TITLE -> {
                if (trimmed.isEmpty() || trimmed.length() > MAX_TITLE_LENGTH) {
                    sendStepPrompt(userId, "⚠️ Заголовок має бути від 1 до " + MAX_TITLE_LENGTH + " символів.", KeyboardFactory.stepBackAndCancel());
                    return;
                }
                sessionManager.saveDraft(userId, draft.withTitle(trimmed));
                sessionManager.setState(userId, UserState.AWAITING_CONTENT);
                sendStepPrompt(
                        userId,
                        "📄 <b>Крок 3/4:</b> Введіть основний текст поста (до " + MAX_CONTENT_LENGTH + " символів):",
                        KeyboardFactory.stepBackAndCancel()
                );
            }
            case AWAITING_CONTENT -> {
                if (trimmed.isEmpty() || trimmed.length() > MAX_CONTENT_LENGTH) {
                    sendStepPrompt(userId, "⚠️ Текст має бути від 1 до " + MAX_CONTENT_LENGTH + " символів.", KeyboardFactory.stepBackAndCancel());
                    return;
                }
                sessionManager.saveDraft(userId, draft.withContent(trimmed));
                sessionManager.setState(userId, UserState.AWAITING_SOURCE_URL);
                sendStepPrompt(
                        userId,
                        "🔗 <b>Крок 4/4:</b> Надішліть посилання на першоджерело (<code>https://...</code>) або натисніть «Пропустити»:",
                        KeyboardFactory.sourceUrlStep()
                );
            }
            case AWAITING_SOURCE_URL -> {
                if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                    sendStepPrompt(userId, "⚠️ Посилання має починатися з <code>http://</code> або <code>https://</code>, або натисніть «Пропустити».", KeyboardFactory.sourceUrlStep());
                    return;
                }
                PostDraft updated = draft.withSourceUrl(trimmed);
                sessionManager.saveDraft(userId, updated);
                showPreview(user, updated);
            }
            default -> {
            }
        }
    }

    /**
     * Skips the optional source URL step and displays the draft preview for confirmation.
     *
     * @param ctx  originating callback context
     * @param user the authoring {@link UserRecord}
     */
    public void handleSkipUrl(CallbackContext ctx, UserRecord user) {
        PostDraft draft = sessionManager.getDraft(ctx.userId());
        if (draft == null) {
            sender.answerCallback(ctx.callbackId(), "Чернетку не знайдено", true);
            return;
        }
        sender.answerCallback(ctx.callbackId(), "Посилання пропущено", false);
        PostDraft updated = draft.withSourceUrl(null);
        sessionManager.saveDraft(ctx.userId(), updated);
        sessionManager.setState(ctx.userId(), UserState.AWAITING_CONFIRMATION);

        String preview = PostMessageFormatter.formatDraftPreview(updated, user.effectiveAuthorName());
        sender.editHtmlMessage(ctx.chatId(), ctx.messageId(), preview, KeyboardFactory.draftConfirmation());
    }

    /**
     * Moves the user one step backward in the post creation wizard and updates the prompt message.
     *
     * @param ctx  originating callback context
     * @param user the authoring {@link UserRecord}
     */
    public void handleBackStep(CallbackContext ctx, UserRecord user) {
        Long userId = ctx.userId();
        UserState state = sessionManager.getState(userId);
        PostDraft draft = sessionManager.getDraft(userId);

        if (draft == null) {
            sender.answerCallback(ctx.callbackId(), "Немає активної чернетки", true);
            return;
        }

        sender.answerCallback(ctx.callbackId(), "⬅️ Повернення назад", false);

        switch (state) {
            case AWAITING_TITLE -> {
                sessionManager.setState(userId, UserState.AWAITING_CATEGORY);
                sender.editHtmlMessage(
                        ctx.chatId(),
                        ctx.messageId(),
                        "📝 <b>Крок 1/4:</b> Оберіть рубрику публікації:",
                        KeyboardFactory.categorySelection()
                );
            }
            case AWAITING_CONTENT -> {
                sessionManager.setState(userId, UserState.AWAITING_TITLE);
                String currentTitle = draft.title() != null
                        ? "\nПоточний заголовок: <i>" + HtmlEscaper.escape(draft.title()) + "</i>"
                        : "";
                sender.editHtmlMessage(
                        ctx.chatId(),
                        ctx.messageId(),
                        "<b>Крок 2/4:</b> Введіть новий заголовок поста:" + currentTitle,
                        KeyboardFactory.stepBackAndCancel()
                );
            }
            case AWAITING_SOURCE_URL -> {
                sessionManager.setState(userId, UserState.AWAITING_CONTENT);
                sender.editHtmlMessage(
                        ctx.chatId(),
                        ctx.messageId(),
                        "📄 <b>Крок 3/4:</b> Введіть новий основний текст поста:",
                        KeyboardFactory.stepBackAndCancel()
                );
            }
            case AWAITING_CONFIRMATION -> {
                sessionManager.setState(userId, UserState.AWAITING_SOURCE_URL);
                sender.editHtmlMessage(
                        ctx.chatId(),
                        ctx.messageId(),
                        "🔗 <b>Крок 4/4:</b> Надішліть нове посилання на джерело або натисніть «Пропустити»:",
                        KeyboardFactory.sourceUrlStep()
                );
            }
            default -> {
            }
        }
    }

    /**
     * Submits the completed draft to moderation, records the submission for rate limiting,
     * and dispatches a moderation card to the configured administrator.
     *
     * @param ctx  originating callback context
     * @param user the authoring {@link UserRecord}
     */
    public void handleConfirmPost(CallbackContext ctx, UserRecord user) {
        Long userId = ctx.userId();
        PostDraft draft = sessionManager.getDraft(userId);

        if (draft == null || !draft.isComplete()) {
            sender.answerCallback(ctx.callbackId(), "Чернетка не заповнена або застаріла", true);
            sessionManager.resetSession(userId);
            return;
        }

        PostRecord savedPost = postService.submitDraft(draft);
        sessionManager.recordSubmission(userId, Instant.now());
        sessionManager.resetSession(userId);

        sender.answerCallback(ctx.callbackId(), "✅ Надіслано!", false);
        sender.editHtmlMessage(
                ctx.chatId(),
                ctx.messageId(),
                "✅ <b>Пост #" + savedPost.id() + " надіслано на модерацію!</b>\nВи отримаєте сповіщення після перевірки.",
                null
        );

        if (adminTelegramId != null && adminTelegramId != 0L) {
            String card = PostMessageFormatter.formatModerationCard(savedPost, user);
            sender.sendHtmlMessage(adminTelegramId, card, KeyboardFactory.moderationActions(savedPost.id()));
        }
    }

    /**
     * Cancels the active post wizard, resets the user's session, and updates the source message.
     *
     * @param ctx originating callback context
     */
    public void handleCancelPost(CallbackContext ctx) {
        sessionManager.resetSession(ctx.userId());
        sender.answerCallback(ctx.callbackId(), "Скасовано", false);
        sender.editHtmlMessage(ctx.chatId(), ctx.messageId(), "❌ Створення поста скасовано.", null);
    }

    private void showPreview(UserRecord user, PostDraft draft) {
        sessionManager.setState(user.telegramId(), UserState.AWAITING_CONFIRMATION);
        String preview = PostMessageFormatter.formatDraftPreview(draft, user.effectiveAuthorName());
        sendStepPrompt(user.telegramId(), preview, KeyboardFactory.draftConfirmation());
    }

    private void sendStepPrompt(Long userId, String htmlText, ReplyKeyboard keyboard) {
        Integer prevId = sessionManager.getLastPromptMessageId(userId);
        if (prevId != null) {
            sender.deleteMessage(userId, prevId);
        }
        Long sentId = sender.sendHtmlMessage(userId, htmlText, keyboard);
        sessionManager.setLastPromptMessageId(userId, sentId != null ? sentId.intValue() : null);
    }
}