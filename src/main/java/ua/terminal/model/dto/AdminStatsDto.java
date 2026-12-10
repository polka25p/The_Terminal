package ua.terminal.model.dto;

import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.StatsPeriod;

import java.util.List;

/**
 * Immutable summary of channel-wide moderation and engagement statistics for administrators.
 *
 * @param period              the reporting time period covered by these metrics
 * @param totalSubmitted      total number of posts submitted during the period
 * @param approvedCount       number of posts approved during the period
 * @param rejectedCount       number of posts rejected during the period
 * @param currentPendingQueue current global count of posts awaiting moderation
 * @param totalReactions      total reactions accumulated on approved posts in the period
 * @param topAuthors          leaderboard of the most active approved authors
 * @param topCategory         most popular {@link PostCategory} in the period, or {@code null} if none
 * @param topCategoryCount    number of posts in {@code topCategory}
 * @param topPost             approved post with the highest reaction count, or {@code null} if none
 * @param topPostReactions    reaction count on {@code topPost}
 */
public record AdminStatsDto(
        StatsPeriod period,
        int totalSubmitted,
        int approvedCount,
        int rejectedCount,
        int currentPendingQueue,
        int totalReactions,
        List<AuthorLeaderboardItem> topAuthors,
        PostCategory topCategory,
        int topCategoryCount,
        PostRecord topPost,
        int topPostReactions
) {
    /**
     * Leaderboard entry summarizing an author's approved posts and total reactions.
     *
     * @param authorName    effective display label of the author
     * @param approvedPosts number of approved posts by the author in the period
     * @param reactions     total reactions received on those approved posts
     */
    public record AuthorLeaderboardItem(
            String authorName,
            int approvedPosts,
            int reactions
    ) {}

    /**
     * Computes the percentage of moderated posts that were approved.
     *
     * @return approval rate in the range {@code 0.0}–{@code 100.0}, or {@code 0.0} if no posts were decided
     */
    public double approvalRatePercent() {
        int decided = approvedCount + rejectedCount;
        return decided == 0 ? 0.0 : (approvedCount * 100.0) / decided;
    }
}
