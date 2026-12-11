package ua.terminal.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.dao.PostDao;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.PostStatus;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ModerationServiceTest {

    private InMemoryPostDao postDao;
    private ModerationService moderationService;

    @BeforeEach
    void setUp() {
        postDao = new InMemoryPostDao();
        moderationService = new ModerationService(postDao);
    }

    @Test
    @DisplayName("Should lock, publish to channel, and mark pending post as APPROVED")
    void shouldApproveAndPublishPendingPost() {
        PostRecord pending = postDao.insert(1L, PostStatus.PENDING);

        boolean result = moderationService.approveAndPublish(pending.id(), post -> 777L);

        assertTrue(result);
        PostRecord updated = postDao.findById(1L).orElseThrow();
        assertEquals(PostStatus.APPROVED, updated.status());
        assertEquals(777L, updated.telegramMessageId());
        assertNotNull(updated.publishedAt());
    }

    @Test
    @DisplayName("Should roll back post status to PENDING when ChannelPublisher throws an exception")
    void shouldRollbackToPendingWhenPublisherFails() {
        PostRecord pending = postDao.insert(2L, PostStatus.PENDING);

        boolean result = moderationService.approveAndPublish(pending.id(), post -> {
            throw new RuntimeException("Telegram API unreachable");
        });

        assertFalse(result);
        PostRecord rolledBack = postDao.findById(2L).orElseThrow();
        assertEquals(PostStatus.PENDING, rolledBack.status());
        assertNull(rolledBack.telegramMessageId());
    }

    @Test
    @DisplayName("Should return false when post cannot be locked for publishing concurrently")
    void shouldReturnFalseWhenLockFails() {
        postDao.insert(3L, PostStatus.PENDING);
        postDao.failNextLock = true;

        boolean result = moderationService.approveAndPublish(3L, post -> 999L);

        assertFalse(result);
        assertEquals(PostStatus.PENDING, postDao.findById(3L).orElseThrow().status());
    }

    @Test
    @DisplayName("Should ignore already moderated post and throw IllegalArgumentException for missing post")
    void shouldGuardAgainstNonPendingAndMissingPosts() {
        postDao.insert(4L, PostStatus.APPROVED);

        assertFalse(moderationService.approveAndPublish(4L, post -> 123L));
        assertFalse(moderationService.rejectPost(4L, "Too late"));

        assertThrows(IllegalArgumentException.class, () -> moderationService.approveAndPublish(999L, post -> 123L));
        assertThrows(IllegalArgumentException.class, () -> moderationService.rejectPost(999L, "Missing"));
    }

    @Test
    @DisplayName("Should reject pending post with optional rejection reason")
    void shouldRejectPendingPostWithAndWithoutReason() {
        postDao.insert(5L, PostStatus.PENDING);
        postDao.insert(6L, PostStatus.PENDING);

        assertTrue(moderationService.rejectPost(5L, "Дублікат"));
        assertTrue(moderationService.rejectPost(6L));

        PostRecord rejectedWithReason = postDao.findById(5L).orElseThrow();
        assertEquals(PostStatus.REJECTED, rejectedWithReason.status());
        assertEquals("Дублікат", rejectedWithReason.rejectionReason());

        PostRecord rejectedWithoutReason = postDao.findById(6L).orElseThrow();
        assertEquals(PostStatus.REJECTED, rejectedWithoutReason.status());
        assertNull(rejectedWithoutReason.rejectionReason());
    }

    private static final class InMemoryPostDao implements PostDao {
        private final Map<Long, PostRecord> store = new HashMap<>();
        boolean failNextLock;

        PostRecord insert(Long id, PostStatus status) {
            PostRecord record = new PostRecord(
                    id, 10L, PostCategory.NEWS, "Title " + id, "Body", null,
                    status, null, null, Instant.now(), null
            );
            store.put(id, record);
            return record;
        }

        @Override
        public PostRecord save(PostRecord post) {
            store.put(post.id(), post);
            return post;
        }

        @Override
        public Optional<PostRecord> findById(Long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public List<PostRecord> findByStatus(PostStatus status) {
            return store.values().stream().filter(p -> p.status() == status).toList();
        }

        @Override
        public List<PostRecord> findByAuthorId(Long authorId, int limit, int offset) {
            return List.of();
        }

        @Override
        public int countByAuthorId(Long authorId) {
            return 0;
        }

        @Override
        public boolean tryLockForPublishing(Long postId) {
            if (failNextLock) {
                failNextLock = false;
                return false;
            }
            PostRecord post = store.get(postId);
            if (post == null || post.status() != PostStatus.PENDING) {
                return false;
            }
            store.put(postId, withStatus(post, PostStatus.PUBLISHING, post.rejectionReason(), post.telegramMessageId(), post.publishedAt()));
            return true;
        }

        @Override
        public boolean approveAndPublish(Long postId, Long telegramMessageId) {
            PostRecord post = store.get(postId);
            if (post == null || (post.status() != PostStatus.PENDING && post.status() != PostStatus.PUBLISHING)) {
                return false;
            }
            store.put(postId, withStatus(post, PostStatus.APPROVED, null, telegramMessageId, Instant.now()));
            return true;
        }

        @Override
        public boolean rejectPost(Long postId, String rejectionReason) {
            PostRecord post = store.get(postId);
            if (post == null || post.status() != PostStatus.PENDING) {
                return false;
            }
            store.put(postId, withStatus(post, PostStatus.REJECTED, rejectionReason, null, null));
            return true;
        }

        @Override
        public boolean updateStatus(Long postId, PostStatus newStatus) {
            PostRecord post = store.get(postId);
            if (post == null) {
                return false;
            }
            store.put(postId, withStatus(post, newStatus, post.rejectionReason(), post.telegramMessageId(), post.publishedAt()));
            return true;
        }

        @Override
        public List<PostRecord> findByPeriod(Instant from, Instant to) {
            return List.copyOf(store.values());
        }

        private PostRecord withStatus(PostRecord p, PostStatus status, String reason, Long msgId, Instant publishedAt) {
            return new PostRecord(
                    p.id(), p.authorId(), p.category(), p.title(), p.content(), p.sourceUrl(),
                    status, reason, msgId, p.createdAt(), publishedAt
            );
        }
    }
}
