package ua.terminal.dao;

import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.PostStatus;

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
     * Atomically transitions a {@link PostStatus#PENDING} post to {@link PostStatus#APPROVED}
     * and records its published Telegram message ID and publication timestamp.
     *
     * @param postId            the unique ID of the post to approve
     * @param telegramMessageId the ID of the published message in Telegram
     * @return {@code true} if the post was pending and successfully approved, {@code false} otherwise
     */
    boolean approveAndPublish(Long postId, Long telegramMessageId);

    /**
     * Updates the moderation status of an existing post.
     *
     * @param postId    the unique ID of the post to update
     * @param newStatus the new {@link PostStatus} to assign
     * @return {@code true} if a matching post was found and updated, {@code false} otherwise
     */
    boolean updateStatus(Long postId, PostStatus newStatus);
}
