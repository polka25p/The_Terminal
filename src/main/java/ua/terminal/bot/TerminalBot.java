package ua.terminal.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.DeleteMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageReplyMarkup;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

/**
 * Main Telegram long-polling bot implementation that delegates incoming updates to an
 * {@link UpdateRouter} and implements {@link MessageSender} for outbound Telegram API calls.
 */
public class TerminalBot extends TelegramLongPollingBot implements MessageSender {
    private static final Logger log = LoggerFactory.getLogger(TerminalBot.class);

    private final String botUsername;
    private final UpdateRouter updateRouter;

    /**
     * Creates a new {@code TerminalBot} with injected credentials and update router.
     *
     * @param botToken     the Telegram Bot API authentication token
     * @param botUsername  the registered Telegram bot username
     * @param updateRouter the router handling incoming Telegram {@link Update} events
     */
    public TerminalBot(String botToken, String botUsername, UpdateRouter updateRouter) {
        super(botToken);
        this.botUsername = botUsername;
        this.updateRouter = updateRouter;
    }

    /**
     * Returns the configured Telegram bot username.
     *
     * @return the registered bot username
     */
    @Override
    public String getBotUsername() {
        return botUsername;
    }

    /**
     * Forwards an incoming Telegram {@link Update} to the configured {@link UpdateRouter}.
     *
     * @param update the incoming update from Telegram
     */
    @Override
    public void onUpdateReceived(Update update) {
        updateRouter.route(update);
    }

    /** {@inheritDoc} */
    @Override
    public Long sendHtmlMessage(Long chatId, String htmlText) {
        return sendHtmlMessage(String.valueOf(chatId), htmlText, null);
    }

    /** {@inheritDoc} */
    @Override
    public Long sendHtmlMessage(Long chatId, String htmlText, ReplyKeyboard keyboard) {
        return sendHtmlMessage(String.valueOf(chatId), htmlText, keyboard);
    }

    /**
     * {@inheritDoc}
     *
     * @throws RuntimeException if the Telegram Bot API rejects or fails to deliver the message
     */
    @Override
    public Long sendHtmlMessage(String chatIdOrUsername, String htmlText, ReplyKeyboard keyboard) {
        SendMessage msg = SendMessage.builder()
                .chatId(chatIdOrUsername)
                .text(htmlText)
                .parseMode("HTML")
                .disableWebPagePreview(true)
                .replyMarkup(keyboard)
                .build();
        try {
            Message sent = execute(msg);
            return Long.valueOf(sent.getMessageId());
        } catch (TelegramApiException e) {
            throw new RuntimeException("Failed to send Telegram message to chatId=" + chatIdOrUsername, e);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void editHtmlMessage(Long chatId, Integer messageId, String htmlText, InlineKeyboardMarkup keyboard) {
        EditMessageText edit = EditMessageText.builder()
                .chatId(String.valueOf(chatId))
                .messageId(messageId)
                .text(htmlText)
                .parseMode("HTML")
                .disableWebPagePreview(true)
                .replyMarkup(keyboard)
                .build();
        try {
            execute(edit);
        } catch (TelegramApiException e) {
            log.warn("Could not edit message id={} in chatId={}: {}", messageId, chatId, e.getMessage());
        }
    }

    /** {@inheritDoc} */
    @Override
    public void editMessageReplyMarkup(String chatIdOrUsername, Integer messageId, InlineKeyboardMarkup keyboard) {
        EditMessageReplyMarkup edit = EditMessageReplyMarkup.builder()
                .chatId(chatIdOrUsername)
                .messageId(messageId)
                .replyMarkup(keyboard)
                .build();
        try {
            execute(edit);
        } catch (TelegramApiException e) {
            log.warn("Could not update reply markup for message id={}: {}", messageId, e.getMessage());
        }
    }

    /** {@inheritDoc} */
    @Override
    public void answerCallback(String callbackQueryId, String text, boolean showAlert) {
        AnswerCallbackQuery answer = AnswerCallbackQuery.builder()
                .callbackQueryId(callbackQueryId)
                .text(text)
                .showAlert(showAlert)
                .build();
        try {
            execute(answer);
        } catch (TelegramApiException e) {
            log.warn("Failed to answer callbackQueryId={}: {}", callbackQueryId, e.getMessage());
        }
    }

    /** {@inheritDoc} */
    @Override
    public void deleteMessage(Long chatId, Integer messageId) {
        if (chatId == null || messageId == null) {
            return;
        }
        DeleteMessage delete = DeleteMessage.builder()
                .chatId(String.valueOf(chatId))
                .messageId(messageId)
                .build();
        try {
            execute(delete);
        } catch (TelegramApiException e) {
            log.debug("Could not delete message id={} in chatId={}: {}", messageId, chatId, e.getMessage());
        }
    }
}
