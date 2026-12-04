package tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence;

import java.util.List;
import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Role;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;

public interface RoleRepositoryPort {

    Optional<Role> findById(RoleId id);

    // Ignores case.
    Optional<Role> findByName(String name);

    List<Role> findAll();

    // A name taken by another role, in any case, fails with DuplicateKeyException.
    Role save(Role role);

    // A role that a user still holds fails with DataIntegrityViolationException.
    void deleteById(RoleId id);
}
