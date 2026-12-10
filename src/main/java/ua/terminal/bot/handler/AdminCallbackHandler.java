package ua.terminal.bot.handler;

import ua.terminal.bot.MessageSender;
import ua.terminal.bot.view.HtmlEscaper;
import ua.terminal.bot.view.KeyboardFactory;
import ua.terminal.bot.view.PostMessageFormatter;
import ua.terminal.model.dto.CallbackContext;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.ReactionType;
import ua.terminal.model.enums.RejectionReason;
import ua.terminal.service.ModerationService;
import ua.terminal.service.PostService;
import ua.terminal.service.ReactionService;
import ua.terminal.service.UserService;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Handles administrator moderation workflows: displaying the pending queue, approving and publishing posts
 * to the channel, rejecting submissions with optional reasons, and issuing 24-hour author bans.
 */
public class AdminCallbackHandler {
    private final MessageSender sender;
    private final ModerationService moderationService;
    private final PostService postService;
    private final UserService userService;
    private final ReactionService reactionService;
    private final String channelUsername;

    /**
     * Creates a new {@code AdminCallbackHandler} with the required messaging, service, and channel dependencies.
     *
     * @param sender            outbound Telegram {@link MessageSender}
     * @param moderationService service coordinating post approval and rejection transitions
     * @param postService       service used to load pending and individual post records
     * @param userService       service used to resolve authors and record bans
     * @param reactionService   service providing initial reaction counters for newly published posts
     * @param channelUsername   target public channel handle for publishing approved posts
     */
    public AdminCallbackHandler(MessageSender sender,
                                ModerationService moderationService,
                                PostService postService,
                                UserService userService,
                                ReactionService reactionService,
                                String channelUsername) {
        this.sender = sender;
        this.moderationService = moderationService;
        this.postService = postService;
        this.userService = userService;
        this.reactionService = reactionService;
        this.channelUsername = channelUsername;
    }

    /**
     * Sends all currently pending posts as interactive moderation cards to the administrator.
     *
     * @param adminTelegramId the administrator's Telegram ID
     */
    public void showPendingQueue(Long adminTelegramId) {
        List<PostRecord> pending = postService.getPendingPosts();
        if (pending.isEmpty()) {
            sender.sendHtmlMessage(adminTelegramId, "✅ Черга модерації порожня!");
            return;
        }
        sender.sendHtmlMessage(adminTelegramId, "🛠 <b>У черзі на перевірку:</b> " + pending.size() + " пост(ів)");
        for (PostRecord post : pending) {
            UserRecord author = userService.findById(post.authorId()).orElse(null);
            String card = PostMessageFormatter.formatModerationCard(post, author);
            sender.sendHtmlMessage(adminTelegramId, card, KeyboardFactory.moderationActions(post.id()));
        }
    }

    /**
     * Approves a pending post, publishes it to the channel with reaction buttons, updates the admin card,
     * and notifies the author.
     *
     * @param ctx    originating callback context
     * @param postId the unique ID of the post to approve
     */
    public void handleApprove(CallbackContext ctx, Long postId) {
        PostRecord post = postService.getPostById(postId).orElse(null);
        if (post == null) {
            sender.answerCallback(ctx.callbackId(), "Пост не знайдено", true);
            return;
        }

        UserRecord author = userService.findById(post.authorId()).orElse(null);
        String authorDisplayName = author != null ? author.effectiveAuthorName() : "Anonymous";
        Map<ReactionType, Integer> initialCounts = reactionService.getCountsForPost(postId);

        boolean published = moderationService.approveAndPublish(postId, p -> {
            String channelText = PostMessageFormatter.formatChannelPost(p, authorDisplayName);
            return sender.sendHtmlMessage(
                    channelUsername,
                    channelText,
                    KeyboardFactory.channelReactions(postId, initialCounts)
            );
        });

        if (!published) {
            sender.answerCallback(ctx.callbackId(), "Пост уже промодеровано або сталася помилка", true);
            return;
        }

        sender.answerCallback(ctx.callbackId(), "✅ Опубліковано в канал!", false);
        sender.editHtmlMessage(ctx.chatId(), ctx.messageId(), "✅ <b>Пост #" + postId + " опубліковано в канал!</b>", null);

        if (author != null) {
            sender.sendHtmlMessage(
                    author.telegramId(),
                    "🎉 Ваш пост <b>«" + HtmlEscaper.escape(post.title()) + "»</b> схвалено та опубліковано у " + channelUsername + "!"
            );
        }
    }

    /**
     * Replaces the moderation card with a menu of predefined {@link RejectionReason} buttons.
     *
     * @param ctx    originating callback context
     * @param postId the unique ID of the post being rejected
     */
    public void handleRejectMenu(CallbackContext ctx, Long postId) {
        sender.answerCallback(ctx.callbackId(), "Оберіть причину відмови", false);
        sender.editHtmlMessage(
                ctx.chatId(),
                ctx.messageId(),
                "❓ <b>Оберіть причину відхилення поста #" + postId + ":</b>",
                KeyboardFactory.rejectionReasons(postId)
        );
    }

    /**
     * Restores the full moderation card when the administrator cancels out of the rejection reason menu.
     *
     * @param ctx    originating callback context
     * @param postId the unique ID of the pending post
     */
    public void handleRejectBack(CallbackContext ctx, Long postId) {
        PostRecord post = postService.getPostById(postId).orElse(null);
        if (post == null) {
            sender.answerCallback(ctx.callbackId(), "Пост не знайдено", true);
            return;
        }
        sender.answerCallback(ctx.callbackId(), "Повернення до картки", false);
        UserRecord author = userService.findById(post.authorId()).orElse(null);
        String card = PostMessageFormatter.formatModerationCard(post, author);
        sender.editHtmlMessage(ctx.chatId(), ctx.messageId(), card, KeyboardFactory.moderationActions(postId));
    }

    /**
     * Rejects a pending post with the chosen {@link RejectionReason} (or without reason if {@code "NONE"}),
     * updates the admin card, and notifies the author.
     *
     * @param ctx       originating callback context
     * @param postId    the unique ID of the post to reject
     * @param reasonArg enum name of {@link RejectionReason}, or {@code "NONE"} for no reason
     */
    public void handleRejectConfirm(CallbackContext ctx, Long postId, String reasonArg) {
        PostRecord post = postService.getPostById(postId).orElse(null);
        if (post == null) {
            sender.answerCallback(ctx.callbackId(), "Пост не знайдено", true);
            return;
        }

        String reasonLabel = "NONE".equals(reasonArg)
                ? null
                : RejectionReason.valueOf(reasonArg).getLabel();

        if (!moderationService.rejectPost(postId, reasonLabel)) {
            sender.answerCallback(ctx.callbackId(), "Пост уже оброблено", true);
            return;
        }

        sender.answerCallback(ctx.callbackId(), "❌ Відхилено", false);
        String adminSummary = "❌ <b>Пост #" + postId + " відхилено.</b>"
                + (reasonLabel != null ? "\nПричина: <i>" + HtmlEscaper.escape(reasonLabel) + "</i>" : "");
        sender.editHtmlMessage(ctx.chatId(), ctx.messageId(), adminSummary, null);

        userService.findById(post.authorId()).ifPresent(author -> {
            String userNotice = "😔 На жаль, ваш пост <b>«" + HtmlEscaper.escape(post.title()) + "»</b> було відхилено модератором."
                    + (reasonLabel != null ? "\n💬 Причина: <i>" + HtmlEscaper.escape(reasonLabel) + "</i>" : "");
            sender.sendHtmlMessage(author.telegramId(), userNotice);
        });
    }

    /**
     * Rejects the post for spam/rule violation, bans its author for 24 hours, and notifies both admin and author.
     *
     * @param ctx    originating callback context
     * @param postId the unique ID of the offending post
     */
    public void handleBan24h(CallbackContext ctx, Long postId) {
        PostRecord post = postService.getPostById(postId).orElse(null);
        if (post == null) {
            sender.answerCallback(ctx.callbackId(), "Пост не знайдено", true);
            return;
        }

        String banReason = "Спам / порушення правил публікацій";
        moderationService.rejectPost(postId, banReason);
        userService.banUser(post.authorId(), Duration.ofHours(24), banReason);

        sender.answerCallback(ctx.callbackId(), "🔨 Користувача заблоковано на 24 год", false);
        sender.editHtmlMessage(
                ctx.chatId(),
                ctx.messageId(),
                "🔨 <b>Пост #" + postId + " відхилено, автора заблоковано на 24 години.</b>",
                null
        );

        userService.findById(post.authorId()).ifPresent(author ->
                sender.sendHtmlMessage(
                        author.telegramId(),
                        "⛔ Ваш пост відхилено, а доступ до створення публікацій обмежено на 24 години.\nПричина: <i>" + banReason + "</i>"
                )
        );
    }
}
