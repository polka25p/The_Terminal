package ua.terminal.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Manages the application's PostgreSQL connection pool using HikariCP.
 */
public final class DatabaseConfig {

    private static final HikariDataSource DATA_SOURCE;

    static {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(AppConfig.getDbUrl());
        config.setUsername(AppConfig.getDbUser());
        config.setPassword(AppConfig.getDbPassword());
        config.setDriverClassName("org.postgresql.Driver");

        config.setMaximumPoolSize(15);
        config.setMinimumIdle(2);
        config.setIdleTimeout(30000);
        config.setConnectionTimeout(2000);
        config.setMaxLifetime(600000);

        DATA_SOURCE = new HikariDataSource(config);
    }

    private DatabaseConfig() {
    }

    /**
     * Acquires an active database connection from the pool.
     *
     * @return a pooled JDBC {@link Connection}
     * @throws SQLException if a database access error occurs or the connection timeout is exceeded
     */
    public static Connection getConnection() throws SQLException {
        return DATA_SOURCE.getConnection();
    }

    public static void closePool() {
        if (DATA_SOURCE != null && !DATA_SOURCE.isClosed()) {
            DATA_SOURCE.close();
        }
    }
}