package ua.terminal.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.BotApiMethod;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import ua.terminal.config.AppConfig;

import java.io.Serializable;

/**
 * Main Telegram long-polling bot implementation that delegates incoming updates to an
 * {@link UpdateRouter} and provides helper methods for sending, editing, and acknowledging Telegram messages.
 */
public class TerminalBot extends TelegramLongPollingBot {
    private static final Logger log = LoggerFactory.getLogger(TerminalBot.class);

    private UpdateRouter updateRouter;

    /**
     * Initializes the bot using the Telegram bot token configured in {@link AppConfig}.
     */
    public TerminalBot() {
        super(AppConfig.getBotToken());
    }

    /**
     * Sets the {@link UpdateRouter} responsible for dispatching incoming Telegram updates.
     *
     * @param updateRouter the router instance to delegate updates to
     */
    public void setUpdateRouter(UpdateRouter updateRouter) {
        this.updateRouter = updateRouter;
    }

    /**
     * Returns the bot username configured in {@link AppConfig}.
     *
     * @return the registered Telegram bot username
     */
    @Override
    public String getBotUsername() {
        return AppConfig.getBotUsername();
    }

    /**
     * Receives an incoming Telegram {@link Update} and forwards it to the configured {@link UpdateRouter}, if set.
     *
     * @param update the incoming update from Telegram
     */
    @Override
    public void onUpdateReceived(Update update) {
        if (updateRouter != null) {
            updateRouter.route(update);
        }
    }

    /**
     * Sends an HTML-formatted message with web page previews disabled and an optional keyboard.
     *
     * @param chatId   the target Telegram chat ID or channel username
     * @param htmlText the HTML-formatted message content
     * @param keyboard an optional {@link ReplyKeyboard} to attach, or {@code null} for no keyboard
     * @return the sent {@link Message} returned by the Telegram Bot API
     * @throws TelegramApiException if sending the message fails
     */
    public Message sendHtmlMessage(String chatId, String htmlText, ReplyKeyboard keyboard) throws TelegramApiException {
        SendMessage message = new SendMessage();
        message.setChatId(chatId);
        message.setText(htmlText);
        message.setParseMode("HTML");
        message.disableWebPagePreview();
        if (keyboard != null) {
            message.setReplyMarkup(keyboard);
        }
        return execute(message);
    }

    /**
     * Sends an HTML-formatted message to the specified numeric chat ID, logging any {@link TelegramApiException}
     * instead of propagating it.
     *
     * @param chatId   the target numeric Telegram chat ID
     * @param htmlText the HTML-formatted message content
     * @param keyboard an optional {@link ReplyKeyboard} to attach, or {@code null} for no keyboard
     */
    public void sendHtmlMessageSafe(Long chatId, String htmlText, ReplyKeyboard keyboard) {
        try {
            sendHtmlMessage(String.valueOf(chatId), htmlText, keyboard);
        } catch (TelegramApiException e) {
            log.error("Failed to send message to chatId={}", chatId, e);
        }
    }

    /**
     * Edits an existing message with new HTML-formatted text and web page previews disabled,
     * logging any {@link TelegramApiException} instead of propagating it.
     *
     * @param chatId      the numeric Telegram chat ID containing the message
     * @param messageId   the identifier of the message to edit
     * @param newHtmlText the replacement HTML-formatted text
     */
    public void editHtmlMessageSafe(Long chatId, Integer messageId, String newHtmlText) {
        EditMessageText edit = new EditMessageText();
        edit.setChatId(String.valueOf(chatId));
        edit.setMessageId(messageId);
        edit.setText(newHtmlText);
        edit.setParseMode("HTML");
        edit.disableWebPagePreview();
        try {
            execute(edit);
        } catch (TelegramApiException e) {
            log.error("Failed to edit messageId={} in chatId={}", messageId, chatId, e);
        }
    }

    /**
     * Acknowledges an incoming callback query with an optional notification text,
     * logging any {@link TelegramApiException} instead of propagating it.
     *
     * @param callbackQueryId the unique identifier of the callback query to answer
     * @param text            optional notification text shown to the user; omitted if {@code null} or blank
     */
    public void answerCallbackSafe(String callbackQueryId, String text) {
        AnswerCallbackQuery answer = new AnswerCallbackQuery();
        answer.setCallbackQueryId(callbackQueryId);
        if (text != null && !text.isBlank()) {
            answer.setText(text);
        }
        try {
            execute(answer);
        } catch (TelegramApiException e) {
            log.error("Failed to answer callbackQueryId={}", callbackQueryId, e);
        }
    }

    /**
     * Executes an arbitrary Telegram {@link BotApiMethod}.
     *
     * @param <T>      the serializable return type of the API method
     * @param <Method> the concrete {@link BotApiMethod} type
     * @param method   the Telegram Bot API method to execute
     * @return the API response returned by Telegram
     * @throws TelegramApiException if executing the API method fails
     */
    public <T extends Serializable, Method extends BotApiMethod<T>> T executeMethod(Method method) throws TelegramApiException {
        return execute(method);
    }
}
