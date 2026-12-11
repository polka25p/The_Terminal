package ua.terminal.bot;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;

/**
 * Outbound Telegram messaging abstraction used by handlers and services to send, edit,
 * and acknowledge messages without depending directly on {@link TerminalBot}.
 */
public interface MessageSender {

    /**
     * Sends an HTML-formatted message to a numeric Telegram chat ID without a keyboard.
     *
     * @param chatId   the target numeric Telegram chat ID
     * @param htmlText the HTML-formatted message content
     * @return the Telegram message ID of the sent message
     */
    Long sendHtmlMessage(Long chatId, String htmlText);

    /**
     * Sends an HTML-formatted message to a numeric Telegram chat ID with an optional keyboard.
     *
     * @param chatId   the target numeric Telegram chat ID
     * @param htmlText the HTML-formatted message content
     * @param keyboard an optional {@link ReplyKeyboard} to attach, or {@code null}
     * @return the Telegram message ID of the sent message
     */
    Long sendHtmlMessage(Long chatId, String htmlText, ReplyKeyboard keyboard);

    /**
     * Sends an HTML-formatted message to a numeric chat ID string or public channel {@code @username}.
     *
     * @param chatIdOrUsername the target chat ID or channel username
     * @param htmlText         the HTML-formatted message content
     * @param keyboard         an optional {@link ReplyKeyboard} to attach, or {@code null}
     * @return the Telegram message ID of the sent message
     */
    Long sendHtmlMessage(String chatIdOrUsername, String htmlText, ReplyKeyboard keyboard);

    /**
     * Replaces the HTML text and optional inline keyboard of an existing message.
     *
     * @param chatId    the numeric Telegram chat ID containing the message
     * @param messageId the ID of the message to edit
     * @param htmlText  the replacement HTML-formatted message content
     * @param keyboard  an optional {@link InlineKeyboardMarkup}, or {@code null} to remove buttons
     */
    void editHtmlMessage(Long chatId, Integer messageId, String htmlText, InlineKeyboardMarkup keyboard);

    /**
     * Replaces only the inline keyboard attached to an existing message without altering its text.
     *
     * @param chatIdOrUsername the target chat ID or channel username
     * @param messageId        the ID of the message whose keyboard should be updated
     * @param keyboard         the new {@link InlineKeyboardMarkup}, or {@code null} to clear buttons
     */
    void editMessageReplyMarkup(String chatIdOrUsername, Integer messageId, InlineKeyboardMarkup keyboard);

    /**
     * Acknowledges an incoming Telegram callback query, optionally displaying a toast or modal alert.
     *
     * @param callbackQueryId the unique identifier of the callback query
     * @param text            optional notification text shown to the user
     * @param showAlert       {@code true} to show a modal alert dialog, {@code false} for a brief toast
     */
    void answerCallback(String callbackQueryId, String text, boolean showAlert);

    /**
     * Deletes an existing message from the specified Telegram chat.
     *
     * @param chatId    the numeric Telegram chat ID containing the message
     * @param messageId the ID of the message to delete
     */
    void deleteMessage(Long chatId, Integer messageId);
}
