package ua.terminal.model.enums;

/**
 * Supported user reaction types for published channel posts.
 */
public enum ReactionType {

    /** Positive reaction indicating strong approval or excitement. */
    FIRE("🔥"),

    /** Reaction highlighting a useful or thought-provoking publication. */
    INSIGHTFUL("💡"),

    /** Negative reaction indicating disagreement or low perceived value. */
    DISLIKE("👎");

    private final String emoji;

    ReactionType(String emoji) {
        this.emoji = emoji;
    }

    /**
     * Returns the emoji representation displayed on the reaction button.
     *
     * @return the reaction emoji
     */
    public String getEmoji() {
        return emoji;
    }
}
