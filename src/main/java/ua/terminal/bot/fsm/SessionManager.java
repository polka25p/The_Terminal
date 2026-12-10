package ua.terminal.bot.fsm;

import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.enums.UserState;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory session manager that tracks per-user FSM states ({@link UserState}),
 * active {@link PostDraft} objects, and sliding-window hourly post submission rate limits.
 */
public class SessionManager {
    private static final int MAX_SUBMISSIONS_PER_HOUR = 3;
    private static final Duration RATE_WINDOW = Duration.ofHours(1);

    private final Map<Long, UserState> states = new ConcurrentHashMap<>();
    private final Map<Long, PostDraft> drafts = new ConcurrentHashMap<>();
    private final Map<Long, Deque<Instant>> submissionTimestamps = new ConcurrentHashMap<>();

    /**
     * Returns the current FSM state for the specified user.
     *
     * @param userId the unique Telegram user ID
     * @return the user's active {@link UserState}, or {@link UserState#IDLE} if none is stored
     */
    public UserState getState(Long userId) {
        return states.getOrDefault(userId, UserState.IDLE);
    }

    /**
     * Updates the FSM state for the specified user; passing {@code null} or {@link UserState#IDLE} clears it.
     *
     * @param userId the unique Telegram user ID
     * @param state  the new {@link UserState} to assign
     */
    public void setState(Long userId, UserState state) {
        if (state == null || state == UserState.IDLE) {
            states.remove(userId);
        } else {
            states.put(userId, state);
        }
    }

    /**
     * Retrieves the active {@link PostDraft} for the specified user.
     *
     * @param userId the unique Telegram user ID
     * @return the user's current {@link PostDraft}, or {@code null} if none is stored
     */
    public PostDraft getDraft(Long userId) {
        return drafts.get(userId);
    }

    /**
     * Stores or replaces the active {@link PostDraft} for the specified user.
     *
     * @param userId the unique Telegram user ID
     * @param draft  the {@link PostDraft} to store
     */
    public void saveDraft(Long userId, PostDraft draft) {
        drafts.put(userId, draft);
    }

    /**
     * Clears both the stored FSM state and any active post draft for the specified user.
     *
     * @param userId the unique Telegram user ID
     */
    public void resetSession(Long userId) {
        states.remove(userId);
        drafts.remove(userId);
    }

    /**
     * Checks whether the user is within the allowed hourly post submission limit at the given instant.
     *
     * @param userId the unique Telegram user ID
     * @param now    current reference timestamp
     * @return {@code true} if the user has fewer than {@value #MAX_SUBMISSIONS_PER_HOUR} submissions in the last hour
     */
    public boolean canSubmitPost(Long userId, Instant now) {
        Deque<Instant> timestamps = submissionTimestamps.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            pruneOld(timestamps, now);
            return timestamps.size() < MAX_SUBMISSIONS_PER_HOUR;
        }
    }

    /**
     * Records a completed post submission timestamp for rate-limit tracking.
     *
     * @param userId the unique Telegram user ID
     * @param now    timestamp of the submission
     */
    public void recordSubmission(Long userId, Instant now) {
        Deque<Instant> timestamps = submissionTimestamps.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            pruneOld(timestamps, now);
            timestamps.addLast(now);
        }
    }

    private void pruneOld(Deque<Instant> timestamps, Instant now) {
        Instant cutoff = now.minus(RATE_WINDOW);
        while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
            timestamps.pollFirst();
        }
    }
}
