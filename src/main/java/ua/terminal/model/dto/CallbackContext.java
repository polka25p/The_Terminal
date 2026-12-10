package ua.terminal.model.dto;

import org.telegram.telegrambots.meta.api.objects.CallbackQuery;

/**
 * Immutable context extracted from an incoming Telegram {@link CallbackQuery},
 * bundling the identifiers needed to acknowledge callbacks and edit source messages.
 *
 * @param callbackId unique identifier of the callback query
 * @param userId     Telegram ID of the user who triggered the callback
 * @param chatId     chat ID where the callback originated (falls back to {@code userId} if message is absent)
 * @param messageId  ID of the originating message, or {@code null} if unavailable
 */
public record CallbackContext(
        String callbackId,
        Long userId,
        Long chatId,
        Integer messageId
) {
    /**
     * Safely extracts a {@link CallbackContext} from a Telegram {@link CallbackQuery}.
     *
     * @param callback the incoming Telegram callback query
     * @return the constructed {@link CallbackContext}
     */
    public static CallbackContext from(CallbackQuery callback) {
        Long chatId = callback.getMessage() != null ? callback.getMessage().getChatId() : callback.getFrom().getId();
        Integer messageId = callback.getMessage() != null ? callback.getMessage().getMessageId() : null;
        return new CallbackContext(
                callback.getId(),
                callback.getFrom().getId(),
                chatId,
                messageId
        );
    }
}