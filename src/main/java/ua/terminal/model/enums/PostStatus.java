package ua.terminal.model.enums;

/**
 * Defines the moderation and publication lifecycle statuses of a post.
 */
public enum PostStatus {

    /** Submitted publication awaiting review by an administrator. */
    PENDING,

    /** Publication claimed by a moderator and currently being broadcast to the channel. */
    PUBLISHING,

    /** Approved publication successfully broadcast to the public channel. */
    APPROVED,

    /** Submission rejected during the moderation process. */
    REJECTED
}
