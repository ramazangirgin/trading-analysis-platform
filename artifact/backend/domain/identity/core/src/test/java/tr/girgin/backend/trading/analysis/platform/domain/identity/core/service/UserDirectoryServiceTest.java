package tr.girgin.backend.trading.analysis.platform.domain.identity.core.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.PasswordHash;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.User;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence.UserRepositoryPort;

class UserDirectoryServiceTest {

    @Test
    void theFirstAdminIsTheEarliestEnabledAdmin() {
        User later = user("later", "2026-10-03T10:00:00Z", true, RoleId.ADMIN);
        User earliest = user("earliest", "2026-10-02T10:00:00Z", true, RoleId.ADMIN);
        User analyst = user("analyst", "2026-10-01T10:00:00Z", true, RoleId.ANALYST);
        User disabled = user("disabled", "2026-10-01T09:00:00Z", false, RoleId.ADMIN);

        UserDirectoryService userDirectoryService = service(later, earliest, analyst, disabled);

        assertThat(userDirectoryService.firstAdmin()).contains(earliest.id());
    }

    @Test
    void theFirstAdminIsEmptyWithoutAnEnabledAdmin() {
        UserDirectoryService userDirectoryService = service(
                user("analyst", "2026-10-01T10:00:00Z", true, RoleId.ANALYST),
                user("disabled", "2026-10-01T10:00:00Z", false, RoleId.ADMIN));

        assertThat(userDirectoryService.firstAdmin()).isEmpty();
        assertThat(service().firstAdmin()).isEmpty();
    }

    @Test
    void usernamesLeaveOutUnknownIds() {
        User alice = user("alice", "2026-10-01T10:00:00Z", true, RoleId.ANALYST);
        User bob = user("bob", "2026-10-01T10:00:00Z", true, RoleId.ANALYST);
        UserDirectoryService userDirectoryService = service(alice, bob);

        assertThat(userDirectoryService.usernames(
                        List.of(alice.id(), new UserId(UUID.randomUUID().toString()))))
                .containsExactly(Map.entry(alice.id(), new Username("alice")));
        assertThat(userDirectoryService.usernames(List.of())).isEmpty();
    }

    private static UserDirectoryService service(User... users) {
        return new UserDirectoryService(new FakeUsers(List.of(users)));
    }

    private static User user(String name, String createdAt, boolean enabled, RoleId... roleIds) {
        return new User(
                new UserId(UUID.randomUUID().toString()),
                new Username(name),
                new PasswordHash("hash"),
                enabled,
                false,
                0,
                Optional.empty(),
                Optional.empty(),
                Instant.parse(createdAt),
                Instant.parse(createdAt),
                Set.of(roleIds),
                new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty()),
                1L);
    }

    private record FakeUsers(List<User> users) implements UserRepositoryPort {

        @Override
        public Optional<User> findById(UserId id) {
            return users.stream().filter(u -> u.id().equals(id)).findFirst();
        }

        @Override
        public Optional<User> findByUsername(Username username) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<User> findAll() {
            return users;
        }

        @Override
        public long count() {
            return users.size();
        }

        @Override
        public long countEnabledWithRole(RoleId role) {
            throw new UnsupportedOperationException();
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
        public User save(User user) {
            throw new UnsupportedOperationException();
        }
    }
}
