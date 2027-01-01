package tr.girgin.backend.trading.analysis.platform.domain.identity.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityError;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityException;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.PasswordHash;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.User;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence.UserRepositoryPort;

class UserLockServiceTest {

    private final FakeUserRepository fakeUserRepository = new FakeUserRepository();
    private final UserLockService userLockService =
            new UserLockService(fakeUserRepository, new LoginLockoutService(5, Duration.ofMinutes(15)));

    @Test
    void unlockClearsTheLockAndTheCount() {
        User locked = user(3, Optional.of(Instant.parse("2026-10-01T10:15:00Z")));
        fakeUserRepository.user = locked;

        userLockService.unlock(locked.id());

        assertThat(fakeUserRepository.user.failedLoginCount()).isZero();
        assertThat(fakeUserRepository.user.lockedUntil()).isEmpty();
        assertThat(fakeUserRepository.saved).hasSize(1);
    }

    @Test
    void anUnlockedUserWithNoFailuresIsNotWritten() {
        User free = user(0, Optional.empty());
        fakeUserRepository.user = free;

        userLockService.unlock(free.id());

        assertThat(fakeUserRepository.saved).isEmpty();
    }

    @Test
    void anUnknownIdIsUserNotFound() {
        UserId id = new UserId(UUID.randomUUID().toString());

        assertThatThrownBy(() -> userLockService.unlock(id)).isInstanceOfSatisfying(IdentityException.class, e -> {
            assertThat(e.error()).isEqualTo(IdentityError.USER_NOT_FOUND);
            assertThat(e.params()).containsEntry("id", id.value());
        });
    }

    @Test
    void aConflictIsRetried() {
        User locked = user(0, Optional.of(Instant.parse("2026-10-01T10:15:00Z")));
        fakeUserRepository.user = locked;
        fakeUserRepository.failSaves = 2;

        userLockService.unlock(locked.id());

        assertThat(fakeUserRepository.user.lockedUntil()).isEmpty();
    }

    @Test
    void threeConflictsFail() {
        User locked = user(2, Optional.empty());
        fakeUserRepository.user = locked;
        fakeUserRepository.failSaves = 3;

        assertThatThrownBy(() -> userLockService.unlock(locked.id()))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    private static User user(int failedLoginCount, Optional<Instant> lockedUntil) {
        return new User(
                new UserId(UUID.randomUUID().toString()),
                new Username("alice"),
                new PasswordHash("{noop}x"),
                true,
                false,
                failedLoginCount,
                lockedUntil,
                Optional.empty(),
                Instant.parse("2026-10-01T10:00:00Z"),
                Instant.parse("2026-10-01T10:00:00Z"),
                Set.of(),
                new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty()),
                1L);
    }

    private static final class FakeUserRepository implements UserRepositoryPort {

        private @Nullable User user;
        private final List<User> saved = new ArrayList<>();
        private int failSaves;

        @Override
        public Optional<User> findById(UserId id) {
            return Optional.ofNullable(user).filter(u -> u.id().equals(id));
        }

        @Override
        public Optional<User> findByUsername(Username username) {
            return Optional.ofNullable(user);
        }

        @Override
        public List<User> findAll() {
            return user == null ? List.of() : List.of(user);
        }

        @Override
        public long count() {
            return user == null ? 0 : 1;
        }

        @Override
        public long countEnabledWithRole(RoleId role) {
            return user != null && user.enabled() && user.roleIds().contains(role) ? 1 : 0;
        }

        @Override
        public long countWithRole(RoleId role) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<RoleId, Long> countUsersByRole() {
            throw new UnsupportedOperationException();
        }

        @Override
        public User save(User toSave) {
            if (failSaves > 0) {
                failSaves--;
                throw new OptimisticLockingFailureException("stale");
            }
            saved.add(toSave);
            user = toSave;
            return toSave;
        }
    }
}
