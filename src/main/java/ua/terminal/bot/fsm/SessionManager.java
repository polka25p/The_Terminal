package ua.terminal.bot.fsm;

import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.enums.UserState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class SessionManager {
    private final Map<Long, UserState> userStates = new ConcurrentHashMap<>();
    private final Map<Long, PostDraft> userDrafts = new ConcurrentHashMap<>();

    public UserState getUserState(Long telegramId) {
        return userStates.getOrDefault(telegramId, UserState.IDLE);
    }

    public void setUserState(Long telegramId, UserState state) {
        if (state == null || state == UserState.IDLE) {
            userStates.remove(telegramId);
        } else {
            userStates.put(telegramId, state);
        }
    }

    public PostDraft getDraft(Long telegramId) {
        return userDrafts.get(telegramId);
    }

    public void updateDraft(Long telegramId, PostDraft draft) {
        if (draft == null) {
            userDrafts.remove(telegramId);
        } else {
            userDrafts.put(telegramId, draft);
        }
    }

    public void clearSession(Long telegramId) {
        userStates.remove(telegramId);
        userDrafts.remove(telegramId);
    }
}
