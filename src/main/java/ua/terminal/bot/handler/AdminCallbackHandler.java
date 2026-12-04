package ua.terminal.bot.handler;

import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import ua.terminal.bot.TerminalBot;
import ua.terminal.config.AppConfig;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.service.ModerationService;
import ua.terminal.service.PostService;

/**
 * Handles administrator moderation callback queries ({@code approve_<postId>} and {@code reject_<postId>}),
 * coordinating post approval, publication to the Telegram channel, rejection, and admin UI feedback.
 */
public class AdminCallbackHandler {
    private final TerminalBot bot;
    private final ModerationService moderationService;
    private final PostService postService;

    /**
     * Creates a new {@code AdminCallbackHandler} with the required bot and service dependencies.
     *
     * @param bot               the {@link TerminalBot} instance used to publish posts and send admin responses
     * @param moderationService the service handling post approval and rejection workflows
     * @param postService       the service used to retrieve post metadata for confirmation messages
     */
    public AdminCallbackHandler(TerminalBot bot,
                                ModerationService moderationService,
                                PostService postService) {
        this.bot = bot;
        this.moderationService = moderationService;
        this.postService = postService;
    }

    /**
     * Dispatches an administrator moderation {@link CallbackQuery} based on its callback data prefix
     * ({@code approve_} or {@code reject_}).
     *
     * @param callback the incoming Telegram callback query from an administrator
     */
    public void handleCallback(CallbackQuery callback) {
        Long adminId = callback.getFrom().getId();
        Integer messageId = callback.getMessage().getMessageId();
        String data = callback.getData();

        if (data.startsWith("approve_")) {
            Long postId = Long.parseLong(data.substring("approve_".length()));
            handleApprove(callback.getId(), adminId, messageId, postId);
        } else if (data.startsWith("reject_")) {
            Long postId = Long.parseLong(data.substring("reject_".length()));
            handleReject(callback.getId(), adminId, messageId, postId);
        }
    }

    /**
     * Approves the specified post, publishes it to the configured Telegram channel,
     * and updates the moderation card message with the publication outcome.
     *
     * @param callbackId the Telegram callback query ID to acknowledge
     * @param adminId    the Telegram ID of the moderating administrator
     * @param messageId  the message ID of the moderation card to edit
     * @param postId     the unique ID of the post to approve
     */
    private void handleApprove(String callbackId, Long adminId, Integer messageId, Long postId) {
        boolean approved = moderationService.approveAndPublish(postId, this::publishPostToChannel);

        if (approved) {
            PostRecord post = postService.getPostById(postId).orElse(null);
            String title = post != null ? escapeHtml(post.title()) : "#" + postId;

            bot.answerCallbackSafe(callbackId, "Опубліковано в канал!");
            bot.editHtmlMessageSafe(
                    adminId,
                    messageId,
                    "✅ <b>Опубліковано в каналі " + AppConfig.getChannelUsername() + "</b>\n" +
                            "Пост #" + postId + ": <b>" + title + "</b>"
            );
        } else {
            bot.answerCallbackSafe(callbackId, "Помилка публікації або пост вже оброблено");
            bot.sendHtmlMessageSafe(
                    adminId,
                    "⚠️ Не вдалося опублікувати пост #" + postId + ". Перевірте, чи бот є адміністратором каналу <code>"
                            + AppConfig.getChannelUsername() + "</code> або чи пост ще має статус PENDING.",
                    null
            );
        }
    }

    /**
     * Rejects the specified post and updates the moderation card message accordingly.
     *
     * @param callbackId the Telegram callback query ID to acknowledge
     * @param adminId    the Telegram ID of the moderating administrator
     * @param messageId  the message ID of the moderation card to edit
     * @param postId     the unique ID of the post to reject
     */
    private void handleReject(String callbackId, Long adminId, Integer messageId, Long postId) {
        boolean rejected = moderationService.rejectPost(postId);

        if (rejected) {
            bot.answerCallbackSafe(callbackId, "Відхилено");
            bot.editHtmlMessageSafe(
                    adminId,
                    messageId,
                    "❌ <b>Пост #" + postId + " відхилено.</b>"
            );
        } else {
            bot.answerCallbackSafe(callbackId, "Пост вже оброблено");
        }
    }

    /**
     * Formats a {@link PostRecord} as an HTML channel post and publishes it to the channel configured in {@link AppConfig}.
     *
     * @param post the approved {@link PostRecord} to publish
     * @return the Telegram message ID of the published channel post
     * @throws Exception if sending the message to Telegram fails
     */
    private Long publishPostToChannel(PostRecord post) throws Exception {
        String channelId = AppConfig.getChannelUsername();

        StringBuilder sb = new StringBuilder();
        sb.append("<code>[").append(post.category().name()).append("]</code> <b>")
                .append(escapeHtml(post.title())).append("</b>\n\n");
        sb.append(escapeHtml(post.content())).append("\n");

        if (post.sourceUrl() != null && !post.sourceUrl().isBlank()) {
            sb.append("\n🔗 <a href=\"").append(escapeHtml(post.sourceUrl())).append("\">Джерело</a>");
        }
        sb.append("\n\n#").append(post.category().name().toLowerCase());

        Message sent = bot.sendHtmlMessage(channelId, sb.toString(), null);
        return Long.valueOf(sent.getMessageId());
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
