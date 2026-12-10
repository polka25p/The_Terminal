package ua.terminal.service;

import ua.terminal.dao.PostDao;
import ua.terminal.dao.ReactionDao;
import ua.terminal.dao.UserDao;
import ua.terminal.model.dto.AdminStatsDto;
import ua.terminal.model.dto.UserStatsDto;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.PostStatus;
import ua.terminal.model.enums.StatsPeriod;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/**
 * Service that aggregates per-user and channel-wide moderation and reaction statistics
 * across configurable {@link StatsPeriod} intervals.
 */
public class StatsService {
    private final PostDao postDao;
    private final UserDao userDao;
    private final ReactionDao reactionDao;

    /**
     * Creates a new {@code StatsService} with the required DAO dependencies.
     *
     * @param postDao     the DAO used to query posts by period and status
     * @param userDao     the DAO used to resolve authors by Telegram or internal ID
     * @param reactionDao the DAO used to count post reactions
     */
    public StatsService(PostDao postDao, UserDao userDao, ReactionDao reactionDao) {
        this.postDao = postDao;
        this.userDao = userDao;
        this.reactionDao = reactionDao;
    }

    /**
     * Computes submission, moderation, and reaction statistics for a single user over the specified period.
     *
     * @param telegramId the user's unique Telegram identifier
     * @param period     the {@link StatsPeriod} to aggregate
     * @return an immutable {@link UserStatsDto} containing the user's metrics
     * @throws IllegalStateException if no registered user exists for {@code telegramId}
     */
    public UserStatsDto getUserStats(Long telegramId, StatsPeriod period) {
        UserRecord user = userDao.findByTelegramId(telegramId)
                .orElseThrow(() -> new IllegalStateException("User not found for telegramId=" + telegramId));

        DateRange range = resolveDateRange(period);
        List<PostRecord> userPosts = postDao.findByPeriod(range.from(), range.to()).stream()
                .filter(p -> p.authorId().equals(user.id()))
                .toList();

        int approved = 0;
        int rejected = 0;
        int pending = 0;
        int totalReactions = 0;
        PostRecord topPost = null;
        int topPostReactions = -1;

        for (PostRecord post : userPosts) {
            switch (post.status()) {
                case APPROVED -> approved++;
                case REJECTED -> rejected++;
                case PENDING, PUBLISHING -> pending++;
            }

            if (post.status() == PostStatus.APPROVED) {
                int reactions = countPostReactions(post.id());
                totalReactions += reactions;
                if (reactions > topPostReactions) {
                    topPostReactions = reactions;
                    topPost = post;
                }
            }
        }

        return new UserStatsDto(
                period,
                userPosts.size(),
                approved,
                rejected,
                pending,
                totalReactions,
                topPost,
                Math.max(topPostReactions, 0)
        );
    }

    /**
     * Computes channel-wide moderation statistics, top authors leaderboard, top category,
     * and top reacted post for administrators over the specified period.
     *
     * @param period the {@link StatsPeriod} to aggregate
     * @return an immutable {@link AdminStatsDto} containing platform-level metrics
     */
    public AdminStatsDto getAdminStats(StatsPeriod period) {
        DateRange range = resolveDateRange(period);
        List<PostRecord> posts = postDao.findByPeriod(range.from(), range.to());
        int currentPendingQueue = postDao.findByStatus(PostStatus.PENDING).size();

        int approved = 0;
        int rejected = 0;
        int totalReactions = 0;

        Map<PostCategory, Integer> categoryCounts = new EnumMap<>(PostCategory.class);
        Map<Long, Integer> authorApprovedCounts = new HashMap<>();
        Map<Long, Integer> authorReactionsCounts = new HashMap<>();

        PostRecord topPost = null;
        int topPostReactions = -1;

        for (PostRecord post : posts) {
            categoryCounts.merge(post.category(), 1, Integer::sum);

            if (post.status() == PostStatus.APPROVED) {
                approved++;
                int reactions = countPostReactions(post.id());
                totalReactions += reactions;

                authorApprovedCounts.merge(post.authorId(), 1, Integer::sum);
                authorReactionsCounts.merge(post.authorId(), reactions, Integer::sum);

                if (reactions > topPostReactions) {
                    topPostReactions = reactions;
                    topPost = post;
                }
            } else if (post.status() == PostStatus.REJECTED) {
                rejected++;
            }
        }

        List<AdminStatsDto.AuthorLeaderboardItem> topAuthors = authorApprovedCounts.entrySet().stream()
                .sorted(Map.Entry.<Long, Integer>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(e -> authorReactionsCounts.getOrDefault(e.getKey(), 0), Comparator.reverseOrder()))
                .limit(3)
                .map(entry -> {
                    String name = userDao.findById(entry.getKey())
                            .map(UserRecord::effectiveAuthorName)
                            .orElse("Author #" + entry.getKey());
                    return new AdminStatsDto.AuthorLeaderboardItem(
                            name,
                            entry.getValue(),
                            authorReactionsCounts.getOrDefault(entry.getKey(), 0)
                    );
                })
                .toList();

        var topCategoryEntry = categoryCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElse(null);

        return new AdminStatsDto(
                period,
                posts.size(),
                approved,
                rejected,
                currentPendingQueue,
                totalReactions,
                topAuthors,
                topCategoryEntry != null ? topCategoryEntry.getKey() : null,
                topCategoryEntry != null ? topCategoryEntry.getValue() : 0,
                topPost,
                Math.max(topPostReactions, 0)
        );
    }

    /**
     * Sums all reaction counts across every {@link ua.terminal.model.enums.ReactionType} for a post.
     *
     * @param postId the unique ID of the post
     * @return total reaction count for the post
     */
    private int countPostReactions(Long postId) {
        return reactionDao.countByPostId(postId).values().stream()
                .mapToInt(Integer::intValue)
                .sum();
    }

    /**
     * Resolves a {@link StatsPeriod} into a half-open UTC {@link DateRange} {@code [from, to)}.
     *
     * @param period the reporting period to translate
     * @return the resolved {@link DateRange} (with {@code null} bounds where unbounded)
     */
    private DateRange resolveDateRange(StatsPeriod period) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        return switch (period) {
            case ALL_TIME -> new DateRange(null, null);
            case THIS_WEEK -> {
                LocalDate startOfWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                yield new DateRange(startOfWeek.atStartOfDay(ZoneOffset.UTC).toInstant(), null);
            }
            case PREV_WEEK -> {
                LocalDate startOfThisWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                LocalDate startOfPrevWeek = startOfThisWeek.minusWeeks(1);
                yield new DateRange(
                        startOfPrevWeek.atStartOfDay(ZoneOffset.UTC).toInstant(),
                        startOfThisWeek.atStartOfDay(ZoneOffset.UTC).toInstant()
                );
            }
            case THIS_MONTH -> {
                LocalDate startOfMonth = today.withDayOfMonth(1);
                yield new DateRange(startOfMonth.atStartOfDay(ZoneOffset.UTC).toInstant(), null);
            }
            case PREV_MONTH -> {
                LocalDate startOfThisMonth = today.withDayOfMonth(1);
                LocalDate startOfPrevMonth = startOfThisMonth.minusMonths(1);
                yield new DateRange(
                        startOfPrevMonth.atStartOfDay(ZoneOffset.UTC).toInstant(),
                        startOfThisMonth.atStartOfDay(ZoneOffset.UTC).toInstant()
                );
            }
        };
    }

    private record DateRange(Instant from, Instant to) {}
}
