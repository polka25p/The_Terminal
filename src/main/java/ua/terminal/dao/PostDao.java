package ua.terminal.dao;

import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.PostStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object contract for managing {@link PostRecord} persistence operations.
 */
public interface PostDao {

    /**
     * Persists a new post record in the database.
     *
     * @param post the post entity to save
     * @return the persisted {@link PostRecord} populated with its database-generated ID and timestamps
     */
    PostRecord save(PostRecord post);

    /**
     * Retrieves a post by its unique identifier.
     *
     * @param id the unique post ID
     * @return an {@link Optional} containing the matching {@link PostRecord}, or empty if no post exists
     */
    Optional<PostRecord> findById(Long id);

    /**
     * Retrieves all posts matching the specified moderation status, ordered chronologically by creation time.
     *
     * @param status the {@link PostStatus} to filter by
     * @return a list of matching {@link PostRecord} entries, or an empty list if none are found
     */
    List<PostRecord> findByStatus(PostStatus status);

    /**
     * Retrieves a paginated list of posts created by the specified author, ordered newest first.
     *
     * @param authorId internal database ID of the authoring user
     * @param limit    maximum number of posts to return
     * @param offset   number of posts to skip for pagination
     * @return a list of matching {@link PostRecord} entries, or an empty list if none exist
     */
    List<PostRecord> findByAuthorId(Long authorId, int limit, int offset);

    /**
     * Counts the total number of posts submitted by the specified author.
     *
     * @param authorId internal database ID of the authoring user
     * @return total number of posts authored by the user
     */
    int countByAuthorId(Long authorId);

    /**
     * Atomically transitions a {@link PostStatus#PENDING} post to {@link PostStatus#PUBLISHING}
     * to prevent concurrent duplicate publication attempts.
     *
     * @param postId the unique ID of the post to lock
     * @return {@code true} if the post was pending and successfully locked, {@code false} otherwise
     */
    boolean tryLockForPublishing(Long postId);

    /**
     * Atomically transitions a {@link PostStatus#PENDING} or {@link PostStatus#PUBLISHING} post
     * to {@link PostStatus#APPROVED} and records its published Telegram message ID and publication timestamp.
     *
     * @param postId            the unique ID of the post to approve
     * @param telegramMessageId the ID of the published message in Telegram
     * @return {@code true} if the post was pending or publishing and successfully approved, {@code false} otherwise
     */
    boolean approveAndPublish(Long postId, Long telegramMessageId);

    /**
     * Transitions a {@link PostStatus#PENDING} post to {@link PostStatus#REJECTED} and records the rejection reason.
     *
     * @param postId          the unique ID of the post to reject
     * @param rejectionReason human-readable reason explaining the rejection
     * @return {@code true} if the post was pending and successfully rejected, {@code false} otherwise
     */
    boolean rejectPost(Long postId, String rejectionReason);

    /**
     * Updates the moderation status of an existing post.
     *
     * @param postId    the unique ID of the post to update
     * @param newStatus the new {@link PostStatus} to assign
     * @return {@code true} if a matching post was found and updated, {@code false} otherwise
     */
    boolean updateStatus(Long postId, PostStatus newStatus);

    /**
     * Retrieves all posts created within the given half-open time interval {@code [from, to)},
     * ordered newest first. Either bound may be {@code null} to leave that side unbounded.
     *
     * @param from inclusive lower bound on {@code created_at}, or {@code null} for no lower bound
     * @param to   exclusive upper bound on {@code created_at}, or {@code null} for no upper bound
     * @return a list of matching {@link PostRecord} entries, or an empty list if none match
     */
    List<PostRecord> findByPeriod(Instant from, Instant to);
}
