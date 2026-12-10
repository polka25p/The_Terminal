package ua.terminal.model.enums;

/**
 * Represents the conversational state of a user within the bot's finite-state machine (FSM) wizard.
 */
public enum UserState {

    /** Default idle state when no active draft creation workflow is in progress. */
    IDLE,

    /** Waiting for the user to enter a custom display name for their author profile. */
    AWAITING_DISPLAY_NAME,

    /** Waiting for the user to select a post category. */
    AWAITING_CATEGORY,

    /** Waiting for the user to provide the post title. */
    AWAITING_TITLE,

    /** Waiting for the user to enter the main content or body text. */
    AWAITING_CONTENT,

    /** Waiting for the user to supply a source link or skip this optional step. */
    AWAITING_SOURCE_URL,

    /** Waiting for the user to verify the generated preview and confirm submission. */
    AWAITING_CONFIRMATION
}
