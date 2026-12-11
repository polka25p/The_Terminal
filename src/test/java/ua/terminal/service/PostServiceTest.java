package ua.terminal.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.dao.PostDao;
import ua.terminal.dao.UserDao;
import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.PostStatus;
import ua.terminal.model.enums.Role;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PostServiceTest {

    private StubPostDao postDao;
    private StubUserDao userDao;
    private PostService postService;

    @BeforeEach
    void setUp() {
        postDao = new StubPostDao();
        userDao = new StubUserDao();
        postService = new PostService(postDao, userDao);
    }

    @Test
    @DisplayName("Should convert a complete draft into a PENDING post for a registered author")
    void shouldSubmitValidDraft() {
        userDao.add(new UserRecord(10L, 500L, "alice", null, Role.USER, null, null, Instant.now()));

        PostDraft draft = PostDraft.empty(500L)
                .withCategory(PostCategory.RELEASE)
                .withTitle("Spring Boot 4")
                .withContent("Key highlights.")
                .withSourceUrl("https://spring.io");

        PostRecord saved = postService.submitDraft(draft);

        assertNotNull(saved.id());
        assertEquals(10L, saved.authorId());
        assertEquals(PostStatus.PENDING, saved.status());
        assertEquals("Spring Boot 4", saved.title());
        assertEquals(1, postService.countUserPosts(500L));
        assertEquals(1, postService.getUserPosts(500L, 10, 0).size());
    }

    @Test
    @DisplayName("Should reject null or incomplete drafts with IllegalArgumentException")
    void shouldRejectIncompleteDraft() {
        PostDraft incomplete = PostDraft.empty(500L).withCategory(PostCategory.NEWS).withTitle("Only title");

        assertThrows(IllegalArgumentException.class, () -> postService.submitDraft(null));
        assertThrows(IllegalArgumentException.class, () -> postService.submitDraft(incomplete));
    }

    @Test
    @DisplayName("Should throw IllegalStateException when submitting draft for unknown author")
    void shouldThrowWhenAuthorNotFound() {
        PostDraft draft = PostDraft.empty(9999L)
                .withCategory(PostCategory.TIL)
                .withTitle("Tip")
                .withContent("Details");

        assertThrows(IllegalStateException.class, () -> postService.submitDraft(draft));
        assertTrue(postService.getUserPosts(9999L, 5, 0).isEmpty());
        assertEquals(0, postService.countUserPosts(9999L));
    }

    private static final class StubUserDao implements UserDao {
        private final Map<Long, UserRecord> byTelegramId = new HashMap<>();

        void add(UserRecord user) {
            byTelegramId.put(user.telegramId(), user);
        }

        @Override public UserRecord save(UserRecord user) { return user; }
        @Override public Optional<UserRecord> findByTelegramId(Long telegramId) { return Optional.ofNullable(byTelegramId.get(telegramId)); }
        @Override public Optional<UserRecord> findById(Long id) { return Optional.empty(); }
        @Override public boolean updateDisplayName(Long telegramId, String displayName) { return false; }
        @Override public boolean banUser(Long userId, Instant bannedUntil, String banReason) { return false; }
        @Override public List<UserRecord> findCurrentlyBanned() { return List.of(); }
        @Override public boolean unbanUser(Long userId) { return false; }
    }

    private static final class StubPostDao implements PostDao {
        private final List<PostRecord> posts = new ArrayList<>();
        private long seq = 1L;

        @Override
        public PostRecord save(PostRecord post) {
            PostRecord saved = new PostRecord(
                    seq++, post.authorId(), post.category(), post.title(), post.content(), post.sourceUrl(),
                    post.status(), post.rejectionReason(), post.telegramMessageId(), post.createdAt(), post.publishedAt()
            );
            posts.add(saved);
            return saved;
        }

        @Override public Optional<PostRecord> findById(Long id) { return posts.stream().filter(p -> p.id().equals(id)).findFirst(); }
        @Override public List<PostRecord> findByStatus(PostStatus status) { return posts.stream().filter(p -> p.status() == status).toList(); }
        @Override public List<PostRecord> findByAuthorId(Long authorId, int limit, int offset) {
            return posts.stream().filter(p -> p.authorId().equals(authorId)).skip(offset).limit(limit).toList();
        }
        @Override public int countByAuthorId(Long authorId) {
            return (int) posts.stream().filter(p -> p.authorId().equals(authorId)).count();
        }
        @Override public boolean tryLockForPublishing(Long postId) { return false; }
        @Override public boolean approveAndPublish(Long postId, Long telegramMessageId) { return false; }
        @Override public boolean rejectPost(Long postId, String rejectionReason) { return false; }
        @Override public boolean updateStatus(Long postId, PostStatus newStatus) { return false; }
        @Override public List<PostRecord> findByPeriod(Instant from, Instant to) { return List.copyOf(posts); }
    }
}
