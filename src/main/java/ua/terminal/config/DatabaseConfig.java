package ua.terminal.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Manages the application's PostgreSQL connection pool using HikariCP.
 */
public final class DatabaseConfig {

    private static final HikariDataSource DATA_SOURCE;

    private static final String POSTGRES_DRIVER = "org.postgresql.Driver";
    private static final int MAX_POOL_SIZE = 15;
    private static final int MIN_IDLE_CONNECTIONS = 2;
    private static final long IDLE_TIMEOUT_MS = 30_000L;
    private static final long CONNECTION_TIMEOUT_MS = 2_000L;
    private static final long MAX_LIFETIME_MS = 600_000L;

    static {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(AppConfig.getDbUrl());
        config.setUsername(AppConfig.getDbUser());
        config.setPassword(AppConfig.getDbPassword());
        config.setDriverClassName(POSTGRES_DRIVER);

        config.setMaximumPoolSize(MAX_POOL_SIZE);
        config.setMinimumIdle(MIN_IDLE_CONNECTIONS);
        config.setIdleTimeout(IDLE_TIMEOUT_MS);
        config.setConnectionTimeout(CONNECTION_TIMEOUT_MS);
        config.setMaxLifetime(MAX_LIFETIME_MS);

        DATA_SOURCE = new HikariDataSource(config);
    }

    private DatabaseConfig() {
    }

    /**
     * Returns the shared HikariCP {@link DataSource} for dependency injection into DAO components.
     *
     * @return the configured pooled {@link DataSource}
     */
    public static DataSource getDataSource() {
        return DATA_SOURCE;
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

    /**
     * Gracefully shuts down the HikariCP connection pool if it is still open.
     */
    public static void closePool() {
        if (DATA_SOURCE != null && !DATA_SOURCE.isClosed()) {
            DATA_SOURCE.close();
        }
    }
}