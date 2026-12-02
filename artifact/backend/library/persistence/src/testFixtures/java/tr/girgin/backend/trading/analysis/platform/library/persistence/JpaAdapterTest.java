package tr.girgin.backend.trading.analysis.platform.library.persistence;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnectionAutoConfiguration;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

// No test-managed transaction, so that every port call runs in its own, as in production: @DataJpaTest's
// per-test transaction would hide what the database sees.
//
// A plain @SpringJUnitConfig context does not apply the initializers of spring.factories as SpringApplication
// does, hence TestcontainersLifecycleContextCustomizerFactory. A @ContextConfiguration(initializers) here would
// clash with the test's own @SpringJUnitConfig and drop its classes.
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@ImportAutoConfiguration({
    DataSourceAutoConfiguration.class,
    ServiceConnectionAutoConfiguration.class,
    FlywayAutoConfiguration.class,
    HibernateJpaAutoConfiguration.class,
    DataJpaRepositoriesAutoConfiguration.class,
    TransactionAutoConfiguration.class
})
@Import({JpaAuditingConfiguration.class, TestClockConfiguration.class, TestDatabaseConfiguration.class})
@TestPropertySource(locations = "classpath:jpa-test.properties")
public @interface JpaAdapterTest {}
