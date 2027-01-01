package tr.girgin.backend.trading.analysis.platform.domain.identity.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.config.AnalysisQuotaProperties;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityError;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityException;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.EffectiveAnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.PasswordHash;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Permission;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Role;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.User;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserAccount;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.password.PasswordHasherPort;

class UserManagementLimitsTest {

    private static final Instant NOW = Instant.parse("2026-10-01T10:00:00Z");

    private final InMemoryUserRepository inMemoryUserRepository = new InMemoryUserRepository(NOW);
    private final InMemoryRoleRepository inMemoryRoleRepository = new InMemoryRoleRepository();
    private final UserManagementService userManagementService = new UserManagementService(
            inMemoryUserRepository,
            inMemoryRoleRepository,
            new UnusedHasher(),
            new PasswordPolicyService(12, "password1234567\n"),
            new OneTimePasswordService(),
            Clock.fixed(NOW, ZoneOffset.UTC),
            new UserChangeService(),
            new UsernameService(),
            new LoginLockoutService(5, Duration.ofMinutes(15)),
            new AnalysisLimitsService(inMemoryUserRepository, new AnalysisQuotaProperties(1, 3, 10)));

    UserManagementLimitsTest() {
        inMemoryRoleRepository.add(role(RoleId.VIEWER));
        inMemoryRoleRepository.add(role(RoleId.ANALYST));
    }

    @Test
    void updateSetsTheLimitsAndShowsTheEffectiveOnes() {
        User target = inMemoryUserRepository.add(
                user(new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty())));

        UserAccount updated = updateLimits(
                target, new AnalysisLimits(OptionalInt.of(2), OptionalInt.empty(), OptionalInt.of(50)), null);

        assertThat(updated.analysisLimits())
                .isEqualTo(new AnalysisLimits(OptionalInt.of(2), OptionalInt.empty(), OptionalInt.of(50)));
        assertThat(updated.effectiveAnalysisLimits()).isEqualTo(new EffectiveAnalysisLimits(2, 3, 50));
        assertThat(inMemoryUserRepository.findById(target.id()).orElseThrow().analysisLimits())
                .isEqualTo(new AnalysisLimits(OptionalInt.of(2), OptionalInt.empty(), OptionalInt.of(50)));
    }

    @Test
    void limitsResetToTheDefault() {
        User target = inMemoryUserRepository.add(
                user(new AnalysisLimits(OptionalInt.of(5), OptionalInt.of(20), OptionalInt.of(50))));

        UserAccount reset = updateLimits(
                target, new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty()), null);

        assertThat(reset.analysisLimits())
                .isEqualTo(new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty()));
        assertThat(reset.effectiveAnalysisLimits()).isEqualTo(new EffectiveAnalysisLimits(1, 3, 10));
    }

    @Test
    void limitsStayWhenNoneAreGiven() {
        User target = inMemoryUserRepository.add(
                user(new AnalysisLimits(OptionalInt.of(5), OptionalInt.of(20), OptionalInt.of(50))));

        UserAccount updated = updateRoles(target, null);

        assertThat(updated.analysisLimits())
                .isEqualTo(new AnalysisLimits(OptionalInt.of(5), OptionalInt.of(20), OptionalInt.of(50)));
    }

    @Test
    void invalidLimitsAreRefusedAndNothingIsWritten() {
        User target = inMemoryUserRepository.add(
                user(new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty())));

        assertThatThrownBy(() -> updateLimits(
                        target, new AnalysisLimits(OptionalInt.of(5), OptionalInt.of(3), OptionalInt.of(10)), null))
                .isInstanceOfSatisfying(IdentityException.class, e -> {
                    assertThat(e.error()).isEqualTo(IdentityError.INVALID_LIMITS);
                    assertThat(e.params()).containsEntry("day", 5).containsEntry("week", 3);
                });
        assertThatThrownBy(() -> updateLimits(
                        target, new AnalysisLimits(OptionalInt.empty(), OptionalInt.of(0), OptionalInt.empty()), null))
                .isInstanceOfSatisfying(
                        IdentityException.class, e -> assertThat(e.error()).isEqualTo(IdentityError.INVALID_LIMITS));
        assertThat(inMemoryUserRepository.saved()).isEmpty();
    }

    @Test
    void aStaleVersionIsAConcurrentUpdate() {
        User target = inMemoryUserRepository.add(
                user(new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty())));

        assertThatThrownBy(() -> updateLimits(
                        target,
                        new AnalysisLimits(OptionalInt.of(2), OptionalInt.of(3), OptionalInt.of(4)),
                        Objects.requireNonNull(target.version()) + 1))
                .isInstanceOfSatisfying(
                        IdentityException.class, e -> assertThat(e.error()).isEqualTo(IdentityError.CONCURRENT_UPDATE));
        assertThat(inMemoryUserRepository.saved()).isEmpty();
    }

    @Test
    void aRoleChangeSucceedsWhenTheStoredLimitsNoLongerFitTheDefaults() {
        User target = inMemoryUserRepository.add(
                user(new AnalysisLimits(OptionalInt.of(5), OptionalInt.empty(), OptionalInt.empty())));

        UserAccount updated = updateRoles(target, null);

        assertThat(updated.roles()).extracting(Role::name).containsExactly("ANALYST");
        assertThat(updated.analysisLimits())
                .isEqualTo(new AnalysisLimits(OptionalInt.of(5), OptionalInt.empty(), OptionalInt.empty()));
    }

    private UserAccount updateLimits(User target, AnalysisLimits limits, @Nullable Long expectedVersion) {
        return userManagementService.update(
                newId(), target.id(), Optional.empty(), Optional.empty(), Optional.of(limits), expectedVersion);
    }

    private UserAccount updateRoles(User target, @Nullable Long expectedVersion) {
        return userManagementService.update(
                newId(),
                target.id(),
                Optional.of(Set.of(RoleId.ANALYST)),
                Optional.empty(),
                Optional.empty(),
                expectedVersion);
    }

    private static UserId newId() {
        return new UserId(UUID.randomUUID().toString());
    }

    private static Role role(RoleId id) {
        return new Role(id, id.value(), true, id.value(), Set.of(Permission.ANALYSIS_READ), 1L);
    }

    private static User user(AnalysisLimits limits) {
        return new User(
                newId(),
                new Username("bob"),
                new PasswordHash("hash:old"),
                true,
                false,
                0,
                Optional.empty(),
                Optional.empty(),
                NOW,
                NOW,
                Set.of(RoleId.VIEWER),
                limits,
                1L);
    }

    private static final class UnusedHasher implements PasswordHasherPort {

        @Override
        public PasswordHash hash(CharSequence rawPassword) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean matches(CharSequence rawPassword, PasswordHash hash) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean needsRehash(PasswordHash hash) {
            throw new UnsupportedOperationException();
        }
    }
}
