package ua.terminal.model.enums;

/**
 * User access roles used for Role-Based Access Control (RBAC).
 */
public enum Role {

    /** System administrator with post moderation and channel broadcasting privileges. */
    ADMIN,

    /** Regular platform user with permissions to draft and submit publications. */
    USER
}
