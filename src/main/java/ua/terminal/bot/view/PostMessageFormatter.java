package ua.terminal.bot.view;

import ua.terminal.model.dto.AdminStatsDto;
import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.dto.UserStatsDto;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.PostStatus;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Formats HTML messages for draft previews, moderation cards, published channel posts,
 * paginated post history, and user/admin statistics dashboards.
 */
public final class PostMessageFormatter {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.of("Europe/Kyiv"));

    private PostMessageFormatter() {
    }

    /**
     * Formats an HTML preview of a completed {@link PostDraft} before submission.
     *
     * @param draft             the post draft to preview
     * @param authorDisplayName effective public author signature
     * @return HTML-formatted preview message
     */
    public static String formatDraftPreview(PostDraft draft, String authorDisplayName) {
        StringBuilder sb = new StringBuilder();
        sb.append("📟 <b>[PREVIEW // ").append(draft.category().name()).append("]</b>\n\n");
        sb.append("<b>").append(HtmlEscaper.escape(draft.title())).append("</b>\n\n");
        sb.append(HtmlEscaper.escape(draft.content())).append("\n");

        if (hasUrl(draft.sourceUrl())) {
            sb.append("\n🔗 <a href=\"").append(HtmlEscaper.escape(draft.sourceUrl())).append("\">Першоджерело</a>");
        }
        sb.append("\n\n✍️ Автор: <code>").append(HtmlEscaper.escape(authorDisplayName)).append("</code>");
        return sb.toString();
    }

    /**
     * Formats an HTML moderation card displaying both real author identity and public channel alias.
     *
     * @param post   the pending {@link PostRecord}
     * @param author the authoring {@link UserRecord}, or {@code null} if unavailable
     * @return HTML-formatted moderation card message
     */
    public static String formatModerationCard(PostRecord post, UserRecord author) {
        String realHandle = (author != null && author.username() != null && !author.username().isBlank())
                ? "@" + HtmlEscaper.escape(author.username())
                : "без @username";
        String telegramIdStr = author != null ? String.valueOf(author.telegramId()) : "DB#" + post.authorId();
        String publicAlias = author != null ? HtmlEscaper.escape(author.effectiveAuthorName()) : "Anonymous";

        StringBuilder sb = new StringBuilder();
        sb.append("🛠 <b>[MODERATION QUEUE // #").append(post.id()).append("]</b>\n");
        sb.append("👤 Реальний автор: ").append(realHandle).append(" (<code>").append(telegramIdStr).append("</code>)\n");
        sb.append("🎭 Підпис у каналі: <code>").append(publicAlias).append("</code>\n");
        sb.append("📂 Рубрика: <code>[").append(post.category().name()).append("]</code>\n");
        sb.append("────────────────────\n\n");
        sb.append("<b>").append(HtmlEscaper.escape(post.title())).append("</b>\n\n");
        sb.append(HtmlEscaper.escape(post.content())).append("\n");

        if (hasUrl(post.sourceUrl())) {
            sb.append("\n🔗 Джерело: ").append(HtmlEscaper.escape(post.sourceUrl()));
        }
        return sb.toString();
    }

    /**
     * Formats an approved {@link PostRecord} for publication in the public Telegram channel.
     *
     * @param post              the approved post to format
     * @param authorDisplayName effective public author signature
     * @return HTML-formatted channel post text
     */
    public static String formatChannelPost(PostRecord post, String authorDisplayName) {
        StringBuilder sb = new StringBuilder();
        sb.append("<code>[").append(post.category().name()).append("]</code> <b>")
                .append(HtmlEscaper.escape(post.title())).append("</b>\n\n");
        sb.append(HtmlEscaper.escape(post.content())).append("\n");

        if (hasUrl(post.sourceUrl())) {
            sb.append("\n🔗 <a href=\"").append(HtmlEscaper.escape(post.sourceUrl())).append("\">Джерело</a>");
        }
        sb.append("\n\n✍️ <i>").append(HtmlEscaper.escape(authorDisplayName)).append("</i>");
        sb.append("\n#").append(post.category().name().toLowerCase());
        return sb.toString();
    }

    /**
     * Formats a paginated HTML summary of a user's submitted posts, including channel links or rejection reasons.
     *
     * @param posts           the slice of {@link PostRecord} entries for the current page
     * @param page            zero-based current page index
     * @param totalPages      total number of pages
     * @param totalCount      total number of posts submitted by the user
     * @param channelUsername public channel handle used to construct post deep-links
     * @return HTML-formatted post list page
     */
    public static String formatUserPostsPage(List<PostRecord> posts, int page, int totalPages, int totalCount, String channelUsername) {
        if (posts.isEmpty()) {
            return "🗂 <b>Мої пости</b>\n\nУ вас ще немає поданих постів. Натисніть <b>📝 Запропонувати пост</b>, щоб створити перший!";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("🗂 <b>Мої пости</b> (всього: ").append(totalCount).append(" | стор. ")
                .append(page + 1).append("/").append(totalPages).append(")\n");
        sb.append("────────────────────\n\n");

        String cleanChannel = channelUsername != null ? channelUsername.replace("@", "") : "";

        for (PostRecord post : posts) {
            String statusBadge = switch (post.status()) {
                case APPROVED -> "✅ Опубліковано";
                case REJECTED -> "❌ Відхилено";
                case PENDING, PUBLISHING -> "⏳ На модерації";
            };

            sb.append("<b>#").append(post.id()).append("</b> ")
                    .append("<code>[").append(post.category().name()).append("]</code> ")
                    .append(HtmlEscaper.escape(post.title())).append("\n");
            sb.append("Статус: ").append(statusBadge)
                    .append(" • ").append(DATE_FMT.format(post.createdAt())).append("\n");

            if (post.status() == PostStatus.APPROVED
                    && post.telegramMessageId() != null && !cleanChannel.isBlank()) {
                sb.append("🔗 <a href=\"https://t.me/").append(cleanChannel).append("/")
                        .append(post.telegramMessageId()).append("\">Відкрити в каналі</a>\n");
            } else if (post.status() == PostStatus.REJECTED
                    && post.rejectionReason() != null && !post.rejectionReason().isBlank()) {
                sb.append("💬 Причина: <i>").append(HtmlEscaper.escape(post.rejectionReason())).append("</i>\n");
            }
            sb.append("\n");
        }
        return sb.toString().trim();
    }

    /**
     * Formats an HTML summary of personal submission and reaction statistics for a user.
     *
     * @param stats the aggregated {@link UserStatsDto}
     * @return HTML-formatted user statistics message
     */
    public static String formatUserStats(UserStatsDto stats) {
        StringBuilder sb = new StringBuilder();
        sb.append("📊 <b>Ваша статистика — ").append(stats.period().getLabel()).append("</b>\n");
        sb.append("────────────────────\n");
        sb.append("📨 Подано постів: <b>").append(stats.totalSubmitted()).append("</b>\n");
        sb.append("✅ Опубліковано: <b>").append(stats.approvedCount()).append("</b>\n");
        sb.append("❌ Відхилено: <b>").append(stats.rejectedCount()).append("</b>\n");
        sb.append("⏳ На модерації: <b>").append(stats.pendingCount()).append("</b>\n");
        sb.append(String.format("🎯 Відсоток схвалення: <b>%.0f%%</b>\n", stats.approvalRatePercent()));
        sb.append("🔥 Зібрано реакцій: <b>").append(stats.totalReactions()).append("</b>\n");

        if (stats.topPost() != null) {
            sb.append("\n🏆 <b>Найкращий пост періоду:</b>\n");
            sb.append("«").append(HtmlEscaper.escape(stats.topPost().title())).append("» (")
                    .append(stats.topPostReactions()).append(" реакцій)");
        }
        return sb.toString();
    }

    /**
     * Formats an HTML analytics dashboard for administrators, including top category, authors, and post.
     *
     * @param stats the aggregated {@link AdminStatsDto}
     * @return HTML-formatted admin analytics message
     */
    public static String formatAdminStats(AdminStatsDto stats) {
        StringBuilder sb = new StringBuilder();
        sb.append("📈 <b>Аналітика каналу — ").append(stats.period().getLabel()).append("</b>\n");
        sb.append("────────────────────\n");
        sb.append("📨 Усього заявок: <b>").append(stats.totalSubmitted()).append("</b>\n");
        sb.append("✅ Опубліковано: <b>").append(stats.approvedCount()).append("</b>\n");
        sb.append("❌ Відхилено: <b>").append(stats.rejectedCount()).append("</b>\n");
        sb.append("📥 Зараз у черзі: <b>").append(stats.currentPendingQueue()).append("</b>\n");
        sb.append(String.format("🎯 Approval rate: <b>%.0f%%</b>\n", stats.approvalRatePercent()));
        sb.append("🔥 Реакцій читачів: <b>").append(stats.totalReactions()).append("</b>\n");

        if (stats.topCategory() != null) {
            sb.append("📂 Топ рубрика: <code>[").append(stats.topCategory().name()).append("]</code> (")
                    .append(stats.topCategoryCount()).append(")\n");
        }

        if (!stats.topAuthors().isEmpty()) {
            sb.append("\n🏅 <b>Топ авторів періоду:</b>\n");
            int rank = 1;
            for (var author : stats.topAuthors()) {
                sb.append(rank++).append(". <b>").append(HtmlEscaper.escape(author.authorName())).append("</b> — ")
                        .append(author.approvedPosts()).append(" постів, ")
                        .append(author.reactions()).append(" реакцій\n");
            }
        }

        if (stats.topPost() != null) {
            sb.append("\n🔥 <b>Топ пост періоду:</b>\n");
            sb.append("«").append(HtmlEscaper.escape(stats.topPost().title())).append("» (")
                    .append(stats.topPostReactions()).append(" реакцій)");
        }
        return sb.toString();
    }

    private static boolean hasUrl(String url) {
        return url != null && !url.isBlank();
    }
}