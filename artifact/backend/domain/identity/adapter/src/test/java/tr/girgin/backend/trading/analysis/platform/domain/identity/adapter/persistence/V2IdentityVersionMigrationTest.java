package tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.PasswordHash;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Permission;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Role;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.User;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence.RoleRepositoryPort;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence.UserRepositoryPort;
import tr.girgin.backend.trading.analysis.platform.library.mapper.OptionalInstantToInstantMapper;
import tr.girgin.backend.trading.analysis.platform.library.persistence.JpaAdapterTest;

@JpaAdapterTest
@SpringJUnitConfig(V2IdentityVersionMigrationTest.Config.class)
class V2IdentityVersionMigrationTest {

    private static final String PACKAGE_PATH = "classpath:"
            + IdentityPersistenceConfiguration.class.getPackageName().replace('.', '/');
    private static final RoleId ROLE = new RoleId("role_seed");
    private static final UserId USER = new UserId("u_seed");

    @Autowired
    private UserRepositoryPort userRepositoryPort;

    @Autowired
    private RoleRepositoryPort roleRepositoryPort;

    @Test
    void anExistingRoleKeepsEveryValueAndStartsAtVersionZero() {
        assertThat(roleRepositoryPort.findById(ROLE))
                .contains(new Role(
                        ROLE,
                        "Seed role",
                        false,
                        "Stored before V2",
                        Set.of(Permission.PRESET_READ, Permission.USER_MANAGE),
                        0L));
    }

    @Test
    void anExistingUserKeepsEveryValueAndItsRoleAndStartsAtVersionZero() {
        assertThat(userRepositoryPort.findById(USER))
                .contains(new User(
                        USER,
                        new Username("seed.user"),
                        new PasswordHash("{bcrypt}$2a$10$seed"),
                        true,
                        false,
                        2,
                        Optional.of(Instant.parse("2026-10-03T12:00:00Z")),
                        Optional.empty(),
                        Instant.parse("2026-10-01T09:00:00.25Z"),
                        Instant.parse("2026-10-02T09:30:00Z"),
                        Set.of(ROLE),
                        new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty()),
                        0L));
    }

    @Test
    void aMigratedUserCanBeSavedAtItsVersion() {
        User seeded = userRepositoryPort.findById(USER).orElseThrow();

        User saved = userRepositoryPort.save(new User(
                seeded.id(),
                seeded.username(),
                seeded.passwordHash(),
                seeded.enabled(),
                seeded.mustChangePassword(),
                seeded.failedLoginCount(),
                seeded.lockedUntil(),
                seeded.lastLoginAt(),
                seeded.createdAt(),
                seeded.updatedAt(),
                Set.of(),
                seeded.analysisLimits(),
                seeded.version()));

        assertThat(saved.version()).isEqualTo(1);
        assertThat(saved.roleIds()).isEmpty();
    }

    // Not a @Configuration, and the scan leaves every @Configuration out: the domain's own Flyway bean in
    // IdentityPersistenceConfiguration and the other tests' configurations. This test's Flyway runs the real
    // migrations with the seed between V1 and V2.
    @AutoConfigurationPackage
    @ComponentScan(
            basePackageClasses = {JpaUserRepositoryAdapter.class, OptionalInstantToInstantMapper.class},
            excludeFilters = @ComponentScan.Filter(Configuration.class))
    static class Config {

        @Bean(initMethod = "migrate")
        Flyway identityFlyway(DataSource dataSource) {
            return Flyway.configure()
                    .dataSource(dataSource)
                    .schemas(IdentityPersistenceConfiguration.SCHEMA)
                    .createSchemas(true)
                    .table("FLYWAY_SCHEMA_HISTORY")
                    .locations(PACKAGE_PATH + "/migration", PACKAGE_PATH + "/seed")
                    .load();
        }
    }
}
