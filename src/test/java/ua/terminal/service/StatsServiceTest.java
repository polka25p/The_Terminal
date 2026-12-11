package ua.terminal.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.dao.PostDao;
import ua.terminal.dao.ReactionDao;
import ua.terminal.dao.UserDao;
import ua.terminal.model.dto.AdminStatsDto;
import ua.terminal.model.dto.UserStatsDto;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.PostStatus;
import ua.terminal.model.enums.ReactionType;
import ua.terminal.model.enums.Role;
import ua.terminal.model.enums.StatsPeriod;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class StatsServiceTest {

    private StubPostDao postDao;
    private StubUserDao userDao;
    private StubReactionDao reactionDao;
    private StatsService statsService;

    @BeforeEach
    void setUp() {
        postDao = new StubPostDao();
        userDao = new StubUserDao();
        reactionDao = new StubReactionDao();
        statsService = new StatsService(postDao, userDao, reactionDao);

        Instant now = Instant.now();
        userDao.add(new UserRecord(1L, 1001L, "alice", "Alice Dev", Role.USER, null, null, now));
        userDao.add(new UserRecord(2L, 1002L, "bob", null, Role.USER, null, null, now));

        postDao.add(new PostRecord(10L, 1L, PostCategory.RELEASE, "Top Release", "Body", null, PostStatus.APPROVED, null, 501L, now, now));
        postDao.add(new PostRecord(11L, 1L, PostCategory.RELEASE, "Second Release", "Body", null, PostStatus.APPROVED, null, 502L, now, now));
        postDao.add(new PostRecord(12L, 1L, PostCategory.NEWS, "Rejected News", "Body", null, PostStatus.REJECTED, "Dup", null, now, null));
        postDao.add(new PostRecord(13L, 1L, PostCategory.TIL, "Pending Tip", "Body", null, PostStatus.PENDING, null, null, now, null));
        postDao.add(new PostRecord(14L, 2L, PostCategory.DISCUSS, "Bob Discussion", "Body", null, PostStatus.APPROVED, null, 503L, now, now));

        reactionDao.setCounts(10L, Map.of(ReactionType.FIRE, 7, ReactionType.INSIGHTFUL, 3));
        reactionDao.setCounts(11L, Map.of(ReactionType.INSIGHTFUL, 2));
        reactionDao.setCounts(14L, Map.of(ReactionType.FIRE, 5));
    }

    @Test
    @DisplayName("Should aggregate user submission counts, approval rate, reactions, and top post")
    void shouldCalculateUserStats() {
        UserStatsDto stats = statsService.getUserStats(1001L, StatsPeriod.ALL_TIME);

        assertEquals(StatsPeriod.ALL_TIME, stats.period());
        assertEquals(4, stats.totalSubmitted());
        assertEquals(2, stats.approvedCount());
        assertEquals(1, stats.rejectedCount());
        assertEquals(1, stats.pendingCount());
        assertEquals(12, stats.totalReactions());
        assertNotNull(stats.topPost());
        assertEquals(10L, stats.topPost().id());
        assertEquals(10, stats.topPostReactions());
        assertEquals(200.0 / 3.0, stats.approvalRatePercent(), 0.01);
    }

    @Test
    @DisplayName("Should throw IllegalStateException when requesting user stats for unregistered Telegram ID")
    void shouldThrowForUnknownUserStats() {
        assertThrows(IllegalStateException.class, () -> statsService.getUserStats(9999L, StatsPeriod.THIS_WEEK));
    }

    @Test
    @DisplayName("Should aggregate admin channel analytics, top category, top authors, and top post")
    void shouldCalculateAdminStats() {
        AdminStatsDto stats = statsService.getAdminStats(StatsPeriod.ALL_TIME);

        assertEquals(5, stats.totalSubmitted());
        assertEquals(3, stats.approvedCount());
        assertEquals(1, stats.rejectedCount());
        assertEquals(1, stats.currentPendingQueue());
        assertEquals(17, stats.totalReactions());
        assertEquals(PostCategory.RELEASE, stats.topCategory());
        assertEquals(2, stats.topCategoryCount());
        assertNotNull(stats.topPost());
        assertEquals(10L, stats.topPost().id());
        assertEquals(10, stats.topPostReactions());

        assertEquals(2, stats.topAuthors().size());
        assertEquals("Alice Dev", stats.topAuthors().get(0).authorName());
        assertEquals(2, stats.topAuthors().get(0).approvedPosts());
        assertEquals(12, stats.topAuthors().get(0).reactions());
        assertEquals("@bob", stats.topAuthors().get(1).authorName());
    }

    private static final class StubPostDao implements PostDao {
        private final List<PostRecord> posts = new ArrayList<>();

        void add(PostRecord post) { posts.add(post); }

        @Override public PostRecord save(PostRecord post) { return post; }
        @Override public Optional<PostRecord> findById(Long id) { return posts.stream().filter(p -> p.id().equals(id)).findFirst(); }
        @Override public List<PostRecord> findByStatus(PostStatus status) { return posts.stream().filter(p -> p.status() == status).toList(); }
        @Override public List<PostRecord> findByAuthorId(Long authorId, int limit, int offset) { return List.of(); }
        @Override public int countByAuthorId(Long authorId) { return 0; }
        @Override public boolean tryLockForPublishing(Long postId) { return false; }
        @Override public boolean approveAndPublish(Long postId, Long telegramMessageId) { return false; }
        @Override public boolean rejectPost(Long postId, String rejectionReason) { return false; }
        @Override public boolean updateStatus(Long postId, PostStatus newStatus) { return false; }
        @Override public List<PostRecord> findByPeriod(Instant from, Instant to) { return List.copyOf(posts); }
    }

    private static final class StubUserDao implements UserDao {
        private final Map<Long, UserRecord> byId = new HashMap<>();

        void add(UserRecord user) { byId.put(user.id(), user); }

        @Override public UserRecord save(UserRecord user) { return user; }
        @Override public Optional<UserRecord> findByTelegramId(Long telegramId) {
            return byId.values().stream().filter(u -> u.telegramId().equals(telegramId)).findFirst();
        }
        @Override public Optional<UserRecord> findById(Long id) { return Optional.ofNullable(byId.get(id)); }
        @Override public boolean updateDisplayName(Long telegramId, String displayName) { return false; }
        @Override public boolean banUser(Long userId, Instant bannedUntil, String banReason) { return false; }
        @Override public List<UserRecord> findCurrentlyBanned() { return List.of(); }
        @Override public boolean unbanUser(Long userId) { return false; }
    }

    private static final class StubReactionDao implements ReactionDao {
        private final Map<Long, Map<ReactionType, Integer>> counts = new HashMap<>();

        void setCounts(Long postId, Map<ReactionType, Integer> map) { counts.put(postId, map); }

        @Override public void toggleReaction(Long postId, Long userTelegramId, ReactionType reactionType) {}
        @Override public Map<ReactionType, Integer> countByPostId(Long postId) {
            return counts.getOrDefault(postId, Map.of());
        }
        @Override public int countTotalByAuthorId(Long authorId) { return 0; }
    }
}
