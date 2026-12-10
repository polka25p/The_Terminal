package ua.terminal.service;

import ua.terminal.dao.PostDao;
import ua.terminal.dao.UserDao;
import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.PostStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Service managing user-submitted posts, including converting drafts into pending posts
 * and querying stored post records.
 */
public class PostService {
    private final PostDao postDao;
    private final UserDao userDao;

    /**
     * Creates a new {@code PostService} with the required DAO dependencies.
     *
     * @param postDao the DAO used to persist and query posts
     * @param userDao the DAO used to resolve post authors
     */
    public PostService(PostDao postDao, UserDao userDao) {
        this.postDao = postDao;
        this.userDao = userDao;
    }

    /**
     * Converts a {@link PostDraft} into a new {@link PostStatus#PENDING} {@link PostRecord}
     * associated with an existing author and persists it.
     *
     * @param draft the post draft submitted by a user
     * @return the persisted {@link PostRecord} populated with its generated ID and timestamps
     * @throws IllegalArgumentException if {@code draft} is {@code null} or incomplete
     * @throws IllegalStateException    if no registered user exists for {@link PostDraft#authorTelegramId()}
     */
    public PostRecord submitDraft(PostDraft draft) {
        if (draft == null || !draft.isComplete()) {
            throw new IllegalArgumentException("Draft is incomplete and cannot be submitted");
        }

        UserRecord author = userDao.findByTelegramId(draft.authorTelegramId())
                .orElseThrow(() -> new IllegalStateException(
                        "Author not found in database for telegramId=" + draft.authorTelegramId()
                ));

        PostRecord newPost = PostRecord.newPending(author.id(), draft, Instant.now());
        return postDao.save(newPost);
    }

    /**
     * Retrieves a post by its unique identifier.
     *
     * @param postId the unique post ID
     * @return an {@link Optional} containing the matching {@link PostRecord}, or empty if not found
     */
    public Optional<PostRecord> getPostById(Long postId) {
        return postDao.findById(postId);
    }

    /**
     * Retrieves all posts currently awaiting moderation with status {@link PostStatus#PENDING}.
     *
     * @return a list of pending {@link PostRecord} entries, or an empty list if none exist
     */
    public List<PostRecord> getPendingPosts() {
        return postDao.findByStatus(PostStatus.PENDING);
    }

    /**
     * Retrieves a paginated list of posts submitted by the user with the given Telegram ID.
     *
     * @param telegramId the author's unique Telegram user ID
     * @param limit      maximum number of posts to return
     * @param offset     number of posts to skip for pagination
     * @return a list of the user's {@link PostRecord} entries, or an empty list if the user is not found or has no posts
     */
    public List<PostRecord> getUserPosts(Long telegramId, int limit, int offset) {
        return userDao.findByTelegramId(telegramId)
                .map(user -> postDao.findByAuthorId(user.id(), limit, offset))
                .orElse(List.of());
    }

    /**
     * Counts the total number of posts submitted by the user with the given Telegram ID.
     *
     * @param telegramId the author's unique Telegram user ID
     * @return total post count for the user, or {@code 0} if the user is not found
     */
    public int countUserPosts(Long telegramId) {
        return userDao.findByTelegramId(telegramId)
                .map(user -> postDao.countByAuthorId(user.id()))
                .orElse(0);
    }
}
