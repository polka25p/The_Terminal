package ua.terminal.config;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import ua.terminal.bot.MessageSender;
import ua.terminal.bot.fsm.SessionManager;
import ua.terminal.bot.TerminalBot;
import ua.terminal.bot.UpdateRouter;
import ua.terminal.bot.handler.AdminCallbackHandler;
import ua.terminal.bot.handler.PostWizardHandler;
import ua.terminal.bot.handler.ReactionCallbackHandler;
import ua.terminal.bot.handler.StatsHandler;
import ua.terminal.bot.handler.UserCommandHandler;
import ua.terminal.dao.PostDao;
import ua.terminal.dao.ReactionDao;
import ua.terminal.dao.UserDao;
import ua.terminal.dao.jdbc.PostDaoJdbc;
import ua.terminal.dao.jdbc.ReactionDaoJdbc;
import ua.terminal.dao.jdbc.UserDaoJdbc;
import ua.terminal.service.ModerationService;
import ua.terminal.service.PostService;
import ua.terminal.service.ReactionService;
import ua.terminal.service.StatsService;
import ua.terminal.service.UserService;

import javax.sql.DataSource;

/**
 * Composition root that wires DAO, service, handler, router, and Telegram bot instances.
 * Uses a lazy {@link DelegatingMessageSender} to break the circular dependency between
 * {@link TerminalBot} and {@link UpdateRouter} without exposing mutable setters.
 */
public final class AppContext {

    private final TerminalBot bot;

    /**
     * Builds the full application dependency graph using configuration from {@link AppConfig}
     * and the shared {@link DataSource} from {@link DatabaseConfig}.
     */
    public AppContext() {
        DataSource dataSource = DatabaseConfig.getDataSource();

        UserDao userDao = new UserDaoJdbc(dataSource);
        PostDao postDao = new PostDaoJdbc(dataSource);
        ReactionDao reactionDao = new ReactionDaoJdbc(dataSource);

        Long adminId = AppConfig.getAdminTelegramId();
        String channelUsername = AppConfig.getChannelUsername();

        UserService userService = new UserService(userDao, adminId);
        PostService postService = new PostService(postDao, userDao);
        ModerationService moderationService = new ModerationService(postDao);
        ReactionService reactionService = new ReactionService(reactionDao);
        StatsService statsService = new StatsService(postDao, userDao, reactionDao);

        DelegatingMessageSender senderDelegate = new DelegatingMessageSender();
        SessionManager sessionManager = new SessionManager();

        UserCommandHandler userCommandHandler = new UserCommandHandler(senderDelegate, sessionManager, userService, postService, channelUsername);
        PostWizardHandler postWizardHandler = new PostWizardHandler(senderDelegate, sessionManager, postService, adminId);
        StatsHandler statsHandler = new StatsHandler(senderDelegate, statsService);
        ReactionCallbackHandler reactionHandler = new ReactionCallbackHandler(senderDelegate, reactionService, channelUsername);
        AdminCallbackHandler adminHandler = new AdminCallbackHandler(senderDelegate, moderationService, postService, userService, reactionService, channelUsername);

        UpdateRouter router = new UpdateRouter(
                senderDelegate,
                sessionManager,
                userService,
                userCommandHandler,
                postWizardHandler,
                statsHandler,
                reactionHandler,
                adminHandler
        );

        this.bot = new TerminalBot(AppConfig.getBotToken(), AppConfig.getBotUsername(), router);
        senderDelegate.setTarget(this.bot);
    }

    /**
     * Returns the wired {@link TerminalBot} ready for registration with Telegram long polling.
     *
     * @return the configured {@link TerminalBot} instance
     */
    public TerminalBot getBot() {
        return bot;
    }

    private static final class DelegatingMessageSender implements MessageSender {
        private MessageSender target;

        void setTarget(MessageSender target) {
            this.target = target;
        }

        @Override public Long sendHtmlMessage(Long chatId, String htmlText) { return target.sendHtmlMessage(chatId, htmlText); }
        @Override public Long sendHtmlMessage(Long chatId, String htmlText, ReplyKeyboard keyboard) { return target.sendHtmlMessage(chatId, htmlText, keyboard); }
        @Override public Long sendHtmlMessage(String chatIdOrUsername, String htmlText, ReplyKeyboard keyboard) { return target.sendHtmlMessage(chatIdOrUsername, htmlText, keyboard); }
        @Override public void editHtmlMessage(Long chatId, Integer messageId, String htmlText, InlineKeyboardMarkup keyboard) { target.editHtmlMessage(chatId, messageId, htmlText, keyboard); }
        @Override public void editMessageReplyMarkup(String chatIdOrUsername, Integer messageId, InlineKeyboardMarkup keyboard) { target.editMessageReplyMarkup(chatIdOrUsername, messageId, keyboard); }
        @Override public void answerCallback(String callbackQueryId, String text, boolean showAlert) { target.answerCallback(callbackQueryId, text, showAlert); }
        @Override public void deleteMessage(Long chatId, Integer messageId) { target.deleteMessage(chatId, messageId); }
    }
}