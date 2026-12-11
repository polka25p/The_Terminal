package ua.terminal.dao.jdbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.config.DatabaseConfig;
import ua.terminal.dao.PostDao;
import ua.terminal.dao.UserDao;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.PostStatus;
import ua.terminal.model.enums.Role;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class PostDaoJdbcTest {

    private static final long TEST_AUTHOR_TELEGRAM_ID = 777888999L;
    private static final long NON_EXISTENT_POST_ID = 99999999999L;

    private PostDao postDao;
    private UserDao userDao;
    private Long testAuthorId;

    @BeforeEach
    void setUp() throws Exception {
        postDao = new PostDaoJdbc();
        userDao = new UserDaoJdbc();

        cleanUpTestData();

        UserRecord author = userDao.save(new UserRecord(
                null,
                TEST_AUTHOR_TELEGRAM_ID,
                "post_test_author",
                null,
                Role.USER,
                null,
                null,
                Instant.now().truncatedTo(ChronoUnit.MICROS)
        ));
        testAuthorId = author.id();
    }

    @AfterEach
    void tearDown() throws Exception {
        cleanUpTestData();
    }

    private void cleanUpTestData() throws Exception {
        try (Connection conn = DatabaseConfig.getConnection()) {
            try (PreparedStatement deletePosts = conn.prepareStatement(
                    "DELETE FROM posts WHERE author_id IN (SELECT id FROM users WHERE telegram_id = ?)")) {
                deletePosts.setLong(1, TEST_AUTHOR_TELEGRAM_ID);
                deletePosts.executeUpdate();
            }
            try (PreparedStatement deleteUsers = conn.prepareStatement(
                    "DELETE FROM users WHERE telegram_id = ?")) {
                deleteUsers.setLong(1, TEST_AUTHOR_TELEGRAM_ID);
                deleteUsers.executeUpdate();
            }
        }
    }

    @Test
    @DisplayName("Should save a post and retrieve it by ID with all fields matching")
    void shouldSaveAndFindPostById() {
        Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        PostRecord newPost = new PostRecord(
                null,
                testAuthorId,
                PostCategory.RELEASE,
                "Java 21 LTS",
                "Virtual threads and pattern matching are now production ready.",
                "https://openjdk.org/projects/jdk/21/",
                PostStatus.PENDING,
                null,
                null,
                createdAt,
                null
        );

        PostRecord saved = postDao.save(newPost);

        assertNotNull(saved.id(), "Database ID must be generated");
        assertEquals(testAuthorId, saved.authorId());
        assertEquals(PostCategory.RELEASE, saved.category());
        assertEquals("Java 21 LTS", saved.title());
        assertEquals("Virtual threads and pattern matching are now production ready.", saved.content());
        assertEquals("https://openjdk.org/projects/jdk/21/", saved.sourceUrl());
        assertEquals(PostStatus.PENDING, saved.status());
        assertNull(saved.rejectionReason());
        assertNull(saved.telegramMessageId());
        assertEquals(createdAt, saved.createdAt());
        assertNull(saved.publishedAt());

        Optional<PostRecord> foundOpt = postDao.findById(saved.id());
        assertTrue(foundOpt.isPresent());
        assertEquals(saved, foundOpt.get());
    }

    @Test
    @DisplayName("Should default status to PENDING, createdAt to now, and allow null sourceUrl when saving")
    void shouldSavePostWithDefaultStatusCreatedAtAndNullSourceUrl() {
        PostRecord newPost = new PostRecord(
                null,
                testAuthorId,
                PostCategory.TIL,
                "HikariCP try-with-resources",
                "Always close JDBC connections via try-with-resources to avoid pool exhaustion.",
                null,
                null,
                null,
                null,
                null,
                null
        );

        PostRecord saved = postDao.save(newPost);

        assertNotNull(saved.id());
        assertEquals(PostStatus.PENDING, saved.status());
        assertNotNull(saved.createdAt());
        assertNull(saved.sourceUrl());
        assertNull(saved.telegramMessageId());
        assertNull(saved.publishedAt());
    }

    @Test
    @DisplayName("Should return empty Optional when post ID does not exist")
    void shouldReturnEmptyWhenPostNotFound() {
        Optional<PostRecord> result = postDao.findById(NON_EXISTENT_POST_ID);
        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("Should find posts by status ordered chronologically by created_at ascending")
    void shouldFindPostsByStatusOrderedByCreatedAtAsc() {
        Instant olderTime = Instant.now().minusSeconds(120).truncatedTo(ChronoUnit.MICROS);
        Instant newerTime = Instant.now().minusSeconds(60).truncatedTo(ChronoUnit.MICROS);

        PostRecord newerPending = postDao.save(new PostRecord(
                null, testAuthorId, PostCategory.NEWS, "Newer Pending", "Content 2", null,
                PostStatus.PENDING, null, null, newerTime, null
        ));
        PostRecord olderPending = postDao.save(new PostRecord(
                null, testAuthorId, PostCategory.DISCUSS, "Older Pending", "Content 1", null,
                PostStatus.PENDING, null, null, olderTime, null
        ));
        PostRecord rejectedPost = postDao.save(new PostRecord(
                null, testAuthorId, PostCategory.TIL, "Rejected Post", "Content 3", null,
                PostStatus.REJECTED, "Duplicate", null, Instant.now().truncatedTo(ChronoUnit.MICROS), null
        ));

        List<PostRecord> pendingByAuthor = postDao.findByStatus(PostStatus.PENDING).stream()
                .filter(p -> testAuthorId.equals(p.authorId()))
                .toList();

        assertEquals(2, pendingByAuthor.size());
        assertEquals(olderPending.id(), pendingByAuthor.get(0).id());
        assertEquals(newerPending.id(), pendingByAuthor.get(1).id());

        List<PostRecord> rejectedByAuthor = postDao.findByStatus(PostStatus.REJECTED).stream()
                .filter(p -> testAuthorId.equals(p.authorId()))
                .toList();

        assertEquals(1, rejectedByAuthor.size());
        assertEquals(rejectedPost.id(), rejectedByAuthor.get(0).id());
    }

    @Test
    @DisplayName("Should approve pending post, set telegramMessageId and publishedAt, and reject duplicate approval")
    void shouldApproveAndPublishPendingPostOnce() {
        PostRecord pending = postDao.save(new PostRecord(
                null, testAuthorId, PostCategory.NEWS, "PostgreSQL 17", "Performance improvements.",
                "https://www.postgresql.org", PostStatus.PENDING, null, null,
                Instant.now().truncatedTo(ChronoUnit.MICROS), null
        ));

        boolean firstAttempt = postDao.approveAndPublish(pending.id(), 42001L);
        assertTrue(firstAttempt, "Approving a PENDING post should succeed");

        PostRecord approved = postDao.findById(pending.id()).orElseThrow();
        assertEquals(PostStatus.APPROVED, approved.status());
        assertEquals(42001L, approved.telegramMessageId());
        assertNotNull(approved.publishedAt());

        boolean secondAttempt = postDao.approveAndPublish(pending.id(), 99999L);
        assertFalse(secondAttempt, "Approving an already APPROVED post must return false");

        PostRecord unchanged = postDao.findById(pending.id()).orElseThrow();
        assertEquals(42001L, unchanged.telegramMessageId());
        assertEquals(approved.publishedAt(), unchanged.publishedAt());
    }

    @Test
    @DisplayName("Should not approve a rejected or non-existent post")
    void shouldNotApproveRejectedOrNonExistentPost() {
        PostRecord rejected = postDao.save(new PostRecord(
                null, testAuthorId, PostCategory.DISCUSS, "Rejected Topic", "Body", null,
                PostStatus.REJECTED, "Off-topic", null, Instant.now().truncatedTo(ChronoUnit.MICROS), null
        ));

        assertFalse(postDao.approveAndPublish(rejected.id(), 55555L));
        assertFalse(postDao.approveAndPublish(NON_EXISTENT_POST_ID, 55555L));

        PostRecord stillRejected = postDao.findById(rejected.id()).orElseThrow();
        assertEquals(PostStatus.REJECTED, stillRejected.status());
        assertNull(stillRejected.telegramMessageId());
        assertNull(stillRejected.publishedAt());
    }

    @Test
    @DisplayName("Should update post status for existing post and return false for non-existent post")
    void shouldUpdateStatus() {
        PostRecord saved = postDao.save(new PostRecord(
                null, testAuthorId, PostCategory.TIL, "JDBC Transactions", "Use setAutoCommit(false).",
                null, PostStatus.PENDING, null, null, Instant.now().truncatedTo(ChronoUnit.MICROS), null
        ));

        boolean updated = postDao.updateStatus(saved.id(), PostStatus.REJECTED);
        assertTrue(updated);

        PostRecord reloaded = postDao.findById(saved.id()).orElseThrow();
        assertEquals(PostStatus.REJECTED, reloaded.status());

        assertFalse(postDao.updateStatus(NON_EXISTENT_POST_ID, PostStatus.REJECTED));
    }

    @Test
    @DisplayName("Should throw RuntimeException when saving a post with non-existent authorId")
    void shouldThrowExceptionWhenAuthorDoesNotExist() {
        PostRecord invalidPost = new PostRecord(
                null,
                NON_EXISTENT_POST_ID,
                PostCategory.NEWS,
                "Orphan Post",
                "Invalid foreign key test",
                null,
                PostStatus.PENDING,
                null,
                null,
                Instant.now().truncatedTo(ChronoUnit.MICROS),
                null
        );

        assertThrows(RuntimeException.class, () -> postDao.save(invalidPost));
    }
}
