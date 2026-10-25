package ua.terminal.model.enums;

/**
 * Defines the moderation and publication lifecycle statuses of a post.
 */
public enum PostStatus {

    /** In-memory draft currently being authored by the user. */
    DRAFT,

    /** Submitted publication awaiting review by an administrator. */
    PENDING,

    /** Approved publication successfully broadcast to the public channel. */
    APPROVED,

    /** Submission rejected during the moderation process. */
    REJECTED
}
