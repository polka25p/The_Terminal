package ua.terminal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;
import ua.terminal.config.AppContext;
import ua.terminal.config.DatabaseConfig;

/**
 * Application entry point for The Terminal Telegram bot backend.
 * Registers a shutdown hook for the database pool, initializes {@link AppContext},
 * and starts Telegram long polling.
 */
public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    /**
     * Bootstraps and launches The Terminal bot application.
     *
     * @param args command-line arguments (unused)
     */
    public static void main(String[] args) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down The Terminal...");
            DatabaseConfig.closePool();
        }));

        try {
            AppContext context = new AppContext();
            TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
            botsApi.registerBot(context.getBot());
            log.info("The Terminal bot started successfully!");
        } catch (Exception e) {
            log.error("Fatal error during application startup", e);
            DatabaseConfig.closePool();
            System.exit(1);
        }
    }
}