package ua.terminal.config;

import javax.sql.DataSource;

public class AppContext implements AutoCloseable {
    private final DataSource dataSource;

    public AppContext() {
        this.dataSource = DatabaseConfig.getDataSource();
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    @Override
    public void close() {
        DatabaseConfig.closePool();
    }
}
