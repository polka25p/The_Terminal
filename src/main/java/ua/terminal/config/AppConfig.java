package ua.terminal.config;

import io.github.cdimascio.dotenv.Dotenv;

public final class AppConfig {

    private static final Dotenv DOTENV = Dotenv.configure()
            .ignoreIfMissing()
            .load();

    private AppConfig() {
    }

    public static String getDbUrl() {
        return getEnvOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/the_terminal_db");
    }

    public static String getDbUser() {
        return getEnvOrDefault("DB_USER", "postgres");
    }

    public static String getDbPassword() {
        return getEnvOrDefault("DB_PASSWORD", "postgres");
    }

    public static String getBotToken() {
        return getEnvOrDefault("BOT_TOKEN", "");
    }

    public static String getBotUsername() {
        return getEnvOrDefault("BOT_USERNAME", "TheTerminalBot");
    }

    public static Long getAdminTelegramId() {
        return Long.parseLong(getEnvOrDefault("ADMIN_TELEGRAM_ID", "0"));
    }

    public static String getChannelUsername() {
        return getEnvOrDefault("CHANNEL_USERNAME", "@the_terminal_feed");
    }

    private static String getEnvOrDefault(String key, String defaultValue) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            value = DOTENV.get(key);
        }
        return (value != null && !value.isBlank()) ? value : defaultValue;
    }
}