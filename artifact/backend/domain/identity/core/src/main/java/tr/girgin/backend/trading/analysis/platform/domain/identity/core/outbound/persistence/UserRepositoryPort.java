package tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.User;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;

public interface UserRepositoryPort {

    Optional<User> findById(UserId id);

    // Ignores case.
    Optional<User> findByUsername(Username username);

    List<User> findAll();

    long count();

    long countEnabledWithRole(RoleId role);

    long countWithRole(RoleId role);

    // A role without users is missing.
    Map<RoleId, Long> countUsersByRole();

    // A username taken by another user, in any case, fails with DuplicateKeyException. Persistence
    // sets createdAt and updatedAt on the returned user.
    User save(User user);
}
