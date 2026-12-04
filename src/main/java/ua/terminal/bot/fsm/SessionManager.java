package ua.terminal.bot.fsm;

import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.enums.UserState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory session manager that tracks per-user FSM states ({@link UserState})
 * and active {@link PostDraft} objects during multi-step bot interactions.
 */
public class SessionManager {
    private final Map<Long, UserState> userStates = new ConcurrentHashMap<>();
    private final Map<Long, PostDraft> userDrafts = new ConcurrentHashMap<>();

    /**
     * Returns the current FSM state for the specified user.
     *
     * @param telegramId the unique Telegram user identifier
     * @return the user's current {@link UserState}, or {@link UserState#IDLE} if no active state is stored
     */
    public UserState getUserState(Long telegramId) {
        return userStates.getOrDefault(telegramId, UserState.IDLE);
    }

    /**
     * Updates the FSM state for the specified user.
     * Passing {@code null} or {@link UserState#IDLE} removes the stored state entry.
     *
     * @param telegramId the unique Telegram user identifier
     * @param state      the new {@link UserState} to set, or {@code null}/{@link UserState#IDLE} to reset
     */
    public void setUserState(Long telegramId, UserState state) {
        if (state == null || state == UserState.IDLE) {
            userStates.remove(telegramId);
        } else {
            userStates.put(telegramId, state);
        }
    }

    /**
     * Retrieves the in-progress post draft associated with the specified user.
     *
     * @param telegramId the unique Telegram user identifier
     * @return the user's current {@link PostDraft}, or {@code null} if none is stored
     */
    public PostDraft getDraft(Long telegramId) {
        return userDrafts.get(telegramId);
    }

    /**
     * Stores or updates the in-progress post draft for the specified user.
     * Passing {@code null} removes any existing draft for the user.
     *
     * @param telegramId the unique Telegram user identifier
     * @param draft      the {@link PostDraft} to store, or {@code null} to clear the draft
     */
    public void updateDraft(Long telegramId, PostDraft draft) {
        if (draft == null) {
            userDrafts.remove(telegramId);
        } else {
            userDrafts.put(telegramId, draft);
        }
    }

    /**
     * Clears both the stored FSM state and any in-progress post draft for the specified user.
     *
     * @param telegramId the unique Telegram user identifier
     */
    public void clearSession(Long telegramId) {
        userStates.remove(telegramId);
        userDrafts.remove(telegramId);
    }
}
