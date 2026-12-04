package ua.terminal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.terminal.dao.PostDao;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.PostStatus;

/**
 * Service handling post moderation workflows, including approving posts for channel publication
 * and rejecting pending submissions.
 */
public class ModerationService {
    private static final Logger log = LoggerFactory.getLogger(ModerationService.class);

    /**
     * Functional callback responsible for publishing an approved post to the target Telegram channel.
     */
    @FunctionalInterface
    public interface ChannelPublisher {
        /**
         * Publishes the given post to the Telegram channel.
         *
         * @param post the {@link PostRecord} to publish
         * @return the Telegram message identifier assigned to the published post
         * @throws Exception if publication to Telegram fails
         */
        Long publishToChannel(PostRecord post) throws Exception;
    }

    private final PostDao postDao;

    /**
     * Creates a new {@code ModerationService} backed by the given {@link PostDao}.
     *
     * @param postDao the DAO used to load and update moderated posts
     */
    public ModerationService(PostDao postDao) {
        this.postDao = postDao;
    }

    /**
     * Approves a {@link PostStatus#PENDING} post, publishes it via the provided {@link ChannelPublisher},
     * and persists the approval along with the resulting Telegram message ID.
     * If the post is not pending or publication fails, the database record is left unchanged.
     *
     * @param postId    the unique identifier of the post to approve and publish
     * @param publisher callback used to deliver the post to the Telegram channel
     * @return {@code true} if the post was published and marked approved in the database, {@code false} otherwise
     * @throws IllegalArgumentException if no post exists with the specified {@code postId}
     */
    public boolean approveAndPublish(Long postId, ChannelPublisher publisher) {
        PostRecord post = postDao.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found with id=" + postId));

        if (post.status() != PostStatus.PENDING) {
            log.warn("Cannot approve post id={}: current status is {}", postId, post.status());
            return false;
        }

        final Long telegramMessageId;
        try {
            telegramMessageId = publisher.publishToChannel(post);
        } catch (Exception e) {
            log.error("Failed to publish post id={} to Telegram channel. Database left untouched.", postId, e);
            return false;
        }

        boolean committed = postDao.approveAndPublish(postId, telegramMessageId);
        if (committed) {
            log.info("Post id={} approved and published with messageId={}", postId, telegramMessageId);
        } else {
            log.warn("Database update failed or post id={} was already moderated.", postId);
        }
        return committed;
    }

    /**
     * Rejects a {@link PostStatus#PENDING} post by updating its status to {@link PostStatus#REJECTED}.
     *
     * @param postId the unique identifier of the post to reject
     * @return {@code true} if the post was pending and successfully marked rejected, {@code false} otherwise
     * @throws IllegalArgumentException if no post exists with the specified {@code postId}
     */
    public boolean rejectPost(Long postId) {
        PostRecord post = postDao.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found with id=" + postId));

        if (post.status() != PostStatus.PENDING) {
            log.warn("Cannot reject post id={}: current status is {}", postId, post.status());
            return false;
        }

        boolean updated = postDao.updateStatus(postId, PostStatus.REJECTED);
        if (updated) {
            log.info("Post id={} has been rejected.", postId);
        }
        return updated;
    }
}
