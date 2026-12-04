package tr.girgin.backend.trading.analysis.platform.library.persistence;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

// A container per context, so test classes never see each other's rows and the migration tests' seeded Flyway
// histories cannot clash; the price is a container start per context.
//
// Not annotated @Configuration, only imported (by @JpaAdapterTest and the application tests): the application's
// component scan covers this package and the application tests have the test fixtures on their classpath.
public class TestDatabaseConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer(PostgresTestContainer.IMAGE);
    }
}
