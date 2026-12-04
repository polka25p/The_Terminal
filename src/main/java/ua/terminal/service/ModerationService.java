package ua.terminal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.terminal.dao.PostDao;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.PostStatus;

public class ModerationService {
    private static final Logger log = LoggerFactory.getLogger(ModerationService.class);

    @FunctionalInterface
    public interface ChannelPublisher {
        Long publishToChannel(PostRecord post) throws Exception;
    }

    private final PostDao postDao;

    public ModerationService(PostDao postDao) {
        this.postDao = postDao;
    }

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
