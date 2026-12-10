package ua.terminal.dao;

import ua.terminal.model.enums.ReactionType;

import java.util.Map;

/**
 * Data Access Object contract for managing user reactions on published posts.
 */
public interface ReactionDao {

    /**
     * Toggles a user's reaction on a post: removes the reaction if the user already selected the same
     * {@link ReactionType}, or inserts/updates it to the new type otherwise.
     *
     * @param postId         the unique ID of the target post
     * @param userTelegramId the reacting user's Telegram ID
     * @param reactionType   the {@link ReactionType} selected by the user
     */
    void toggleReaction(Long postId, Long userTelegramId, ReactionType reactionType);

    /**
     * Counts reactions grouped by {@link ReactionType} for the specified post.
     *
     * @param postId the unique ID of the post
     * @return a map containing counts for every {@link ReactionType} (defaulting to {@code 0} when absent)
     */
    Map<ReactionType, Integer> countByPostId(Long postId);

    /**
     * Counts the total number of reactions received across all posts authored by the specified user.
     *
     * @param authorId internal database ID of the authoring user
     * @return total reaction count across the author's posts
     */
    int countTotalByAuthorId(Long authorId);
}
