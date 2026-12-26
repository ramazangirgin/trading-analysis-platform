package tr.girgin.backend.trading.analysis.platform.library.persistence;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

final class PostgresTestContainer {

    // The one literal that Renovate's manager reads; TestDatabaseConfiguration uses it too.
    static final String IMAGE = "postgres:18.6";

    private static final int STARTUP_ATTEMPTS = 3;

    private static final AtomicInteger COUNTER = new AtomicInteger();

    private PostgresTestContainer() {}

    static PostgreSQLContainer newContainer() {
        return new PostgreSQLContainer(IMAGE).withStartupAttempts(STARTUP_ATTEMPTS);
    }

    static DataSource newDataSource() {
        PostgreSQLContainer postgres = Container.INSTANCE;
        String name = "test_" + COUNTER.incrementAndGet();
        try (Connection connection = DriverManager.getConnection(
                        postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
                var statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot create the test database " + name, e);
        }
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl("jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + name);
        dataSource.setUser(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());
        return dataSource;
    }

    private static final class Container {

        static final PostgreSQLContainer INSTANCE = newContainer();

        static {
            INSTANCE.start();
        }
    }
}
