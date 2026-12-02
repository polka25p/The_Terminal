package ua.terminal.config;

import io.github.cdimascio.dotenv.Dotenv;

/**
 * Utility class providing centralized read-only access to application configuration.
 * Resolves settings with priority: system environment variables, local {@code .env} file, and default fallbacks.
 */
public final class AppConfig {

    private static final Dotenv DOTENV = Dotenv.configure()
            .ignoreIfMissing()
            .load();

    private AppConfig() {
    }

    /**
     * Retrieves the JDBC connection URL for the PostgreSQL database.
     *
     * @return database URL from {@code DB_URL}, or {@code jdbc:postgresql://localhost:5432/the_terminal_db} by default
     */
    public static String getDbUrl() {
        return getEnvOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/the_terminal_db");
    }

    /**
     * Retrieves the database authentication username.
     *
     * @return database username from {@code DB_USER}, or {@code postgres} by default
     */
    public static String getDbUser() {
        return getEnvOrDefault("DB_USER", "postgres");
    }

    /**
     * Retrieves the database authentication password.
     *
     * @return database password from {@code DB_PASSWORD}, or {@code postgres} by default
     */
    public static String getDbPassword() {
        return getEnvOrDefault("DB_PASSWORD", "postgres");
    }

    /**
     * Retrieves the Telegram Bot API authentication token.
     *
     * @return bot token from {@code BOT_TOKEN}, or an empty string if unset
     */
    public static String getBotToken() {
        return getEnvOrDefault("BOT_TOKEN", "");
    }

    /**
     * Retrieves the registered Telegram bot username.
     *
     * @return bot username from {@code BOT_USERNAME}, or {@code TheTerminalBot} by default
     */
    public static String getBotUsername() {
        return getEnvOrDefault("BOT_USERNAME", "TheTerminalBot");
    }

    /**
     * Retrieves the Telegram user ID of the system administrator for RBAC verification.
     *
     * @return numeric admin Telegram ID from {@code ADMIN_TELEGRAM_ID}, or {@code 0L} if unset
     * @throws NumberFormatException if the configured {@code ADMIN_TELEGRAM_ID} value is not a valid {@code Long}
     */
    public static Long getAdminTelegramId() {
        return Long.parseLong(getEnvOrDefault("ADMIN_TELEGRAM_ID", "0"));
    }

    /**
     * Retrieves the target public Telegram channel username for publishing approved posts.
     *
     * @return channel handle from {@code CHANNEL_USERNAME}, or {@code @the_terminal_feed} by default
     */
    public static String getChannelUsername() {
        return getEnvOrDefault("CHANNEL_USERNAME", "@the_terminal_feed");
    }

    /**
     * Resolves a configuration property using a prioritized lookup chain.
     *
     * @param key          the environment variable or {@code .env} property key
     * @param defaultValue the fallback value returned if the key is missing or blank
     * @return the resolved non-blank value, or {@code defaultValue} if unavailable
     */
    private static String getEnvOrDefault(String key, String defaultValue) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            value = DOTENV.get(key);
        }
        return (value != null && !value.isBlank()) ? value : defaultValue;
    }
}