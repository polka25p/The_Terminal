package ua.terminal.model.dto;

import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.StatsPeriod;

/**
 * Immutable summary of an individual author's submission and reaction statistics for a given period.
 *
 * @param period           the reporting time period covered by these metrics
 * @param totalSubmitted   total number of posts submitted by the user in the period
 * @param approvedCount    number of approved posts in the period
 * @param rejectedCount    number of rejected posts in the period
 * @param pendingCount     number of pending or publishing posts in the period
 * @param totalReactions   total reactions received across the user's approved posts
 * @param topPost          highest-reacted approved post by the user, or {@code null} if none
 * @param topPostReactions reaction count on {@code topPost}
 */
public record UserStatsDto(
        StatsPeriod period,
        int totalSubmitted,
        int approvedCount,
        int rejectedCount,
        int pendingCount,
        int totalReactions,
        PostRecord topPost,
        int topPostReactions
) {
    /**
     * Computes the percentage of the user's moderated posts that were approved.
     *
     * @return approval rate in the range {@code 0.0}–{@code 100.0}, or {@code 0.0} if no posts were decided
     */
    public double approvalRatePercent() {
        int decided = approvedCount + rejectedCount;
        return decided == 0 ? 0.0 : (approvedCount * 100.0) / decided;
    }
}
