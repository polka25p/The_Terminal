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

public class TerminalBot extends TelegramLongPollingBot {
    private static final Logger log = LoggerFactory.getLogger(TerminalBot.class);

    private UpdateRouter updateRouter;

    public TerminalBot() {
        super(AppConfig.getBotToken());
    }

    public void setUpdateRouter(UpdateRouter updateRouter) {
        this.updateRouter = updateRouter;
    }

    @Override
    public String getBotUsername() {
        return AppConfig.getBotUsername();
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (updateRouter != null) {
            updateRouter.route(update);
        }
    }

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

    public void sendHtmlMessageSafe(Long chatId, String htmlText, ReplyKeyboard keyboard) {
        try {
            sendHtmlMessage(String.valueOf(chatId), htmlText, keyboard);
        } catch (TelegramApiException e) {
            log.error("Failed to send message to chatId={}", chatId, e);
        }
    }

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

    public <T extends Serializable, Method extends BotApiMethod<T>> T executeMethod(Method method) throws TelegramApiException {
        return execute(method);
    }
}
