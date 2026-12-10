package ua.terminal.config;

import javax.sql.DataSource;

/**
 * Application dependency context holding shared runtime resources and managing their shutdown lifecycle.
 */
public class AppContext implements AutoCloseable {
    private final DataSource dataSource;

    /**
     * Initializes the application context using the shared {@link DataSource} from {@link DatabaseConfig}.
     */
    public AppContext() {
        this.dataSource = DatabaseConfig.getDataSource();
    }

    /**
     * Returns the application's pooled {@link DataSource} for injecting into persistence components.
     *
     * @return the shared {@link DataSource}
     */
    public DataSource getDataSource() {
        return dataSource;
    }

    /**
     * Releases application resources by closing the database connection pool via {@link DatabaseConfig#closePool()}.
     */
    @Override
    public void close() {
        DatabaseConfig.closePool();
    }
}
