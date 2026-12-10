package ua.terminal.service;

import ua.terminal.dao.ReactionDao;
import ua.terminal.model.enums.ReactionType;

import java.util.Map;

/**
 * Service managing user reactions on published channel posts.
 */
public class ReactionService {

    private final ReactionDao reactionDao;

    /**
     * Creates a new {@code ReactionService} backed by the given {@link ReactionDao}.
     *
     * @param reactionDao the DAO used to persist and aggregate post reactions
     */
    public ReactionService(ReactionDao reactionDao) {
        this.reactionDao = reactionDao;
    }

    /**
     * Toggles a user's reaction on a post and returns the refreshed reaction counts.
     *
     * @param postId         the unique ID of the target post
     * @param userTelegramId the reacting user's Telegram ID
     * @param type           the {@link ReactionType} selected by the user
     * @return updated reaction counts keyed by {@link ReactionType}
     */
    public Map<ReactionType, Integer> toggleAndGetCounts(Long postId, Long userTelegramId, ReactionType type) {
        reactionDao.toggleReaction(postId, userTelegramId, type);
        return reactionDao.countByPostId(postId);
    }

    /**
     * Retrieves the current reaction counts for the specified post.
     *
     * @param postId the unique ID of the post
     * @return reaction counts keyed by {@link ReactionType}
     */
    public Map<ReactionType, Integer> getCountsForPost(Long postId) {
        return reactionDao.countByPostId(postId);
    }
}