package ua.terminal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;
import ua.terminal.bot.TerminalBot;
import ua.terminal.bot.UpdateRouter;
import ua.terminal.bot.fsm.SessionManager;
import ua.terminal.bot.handler.AdminCallbackHandler;
import ua.terminal.bot.handler.UserCommandHandler;
import ua.terminal.config.AppConfig;
import ua.terminal.config.DatabaseConfig;
import ua.terminal.dao.PostDao;
import ua.terminal.dao.UserDao;
import ua.terminal.dao.jdbc.PostDaoJdbc;
import ua.terminal.dao.jdbc.UserDaoJdbc;
import ua.terminal.service.ModerationService;
import ua.terminal.service.PostService;
import ua.terminal.service.UserService;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Application entry point for The Terminal Telegram bot backend.
 * Validates runtime configuration and database connectivity, wires DAO, service, and presentation layers,
 * registers a JVM shutdown hook for the connection pool, and launches the long-polling Telegram bot.
 */
public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    /**
     * Bootstraps and starts The Terminal bot application.
     *
     * @param args command-line arguments (unused)
     */
    public static void main(String[] args) {
        log.info("Starting The Terminal backend...");

        validateConfig();
        verifyDatabaseConnection();

        // 1. Persistence Layer (DAO)
        UserDao userDao = new UserDaoJdbc();
        PostDao postDao = new PostDaoJdbc();

        // 2. Service Layer
        UserService userService = new UserService(userDao);
        PostService postService = new PostService(postDao, userDao);
        ModerationService moderationService = new ModerationService(postDao);

        // 3. Presentation Layer (Telegram Bot & Handlers)
        SessionManager sessionManager = new SessionManager();
        TerminalBot bot = new TerminalBot();

        UserCommandHandler userCommandHandler = new UserCommandHandler(
                bot, sessionManager, userService, postService
        );
        AdminCallbackHandler adminCallbackHandler = new AdminCallbackHandler(
                bot, moderationService, postService
        );

        UpdateRouter updateRouter = new UpdateRouter(
                userService, userCommandHandler, adminCallbackHandler
        );
        bot.setUpdateRouter(updateRouter);

        // 4. Graceful shutdown hook for HikariCP pool
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down The Terminal. Closing database connection pool...");
            DatabaseConfig.closePool();
        }));

        // 5. Register and launch Long Polling bot
        try {
            TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
            botsApi.registerBot(bot);
            log.info("Bot @{} successfully started and listening for updates!", AppConfig.getBotUsername());
        } catch (TelegramApiException e) {
            log.error("Failed to register Telegram bot", e);
            DatabaseConfig.closePool();
            System.exit(1);
        }
    }

    /**
     * Validates that required application configuration properties (such as {@code BOT_TOKEN}) are present.
     *
     * @throws IllegalStateException if {@code BOT_TOKEN} is missing or blank
     */
    private static void validateConfig() {
        if (AppConfig.getBotToken() == null || AppConfig.getBotToken().isBlank()) {
            throw new IllegalStateException("BOT_TOKEN is missing! Set it in .env or environment variables.");
        }
    }

    /**
     * Verifies that a connection to the PostgreSQL database can be obtained from {@link DatabaseConfig}.
     *
     * @throws IllegalStateException if establishing a database connection fails
     */
    private static void verifyDatabaseConnection() {
        try (Connection conn = DatabaseConfig.getConnection()) {
            log.info("Successfully connected to PostgreSQL database.");
        } catch (SQLException e) {
            throw new IllegalStateException("Could not connect to PostgreSQL. Check DB settings and ensure server is running.", e);
        }
    }
}
