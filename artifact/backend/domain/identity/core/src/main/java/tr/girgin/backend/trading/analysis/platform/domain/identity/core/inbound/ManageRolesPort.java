package tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Permission;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleSummary;

// Built-in roles cannot be renamed or deleted and ADMIN keeps its permissions, so the platform always
// has a role with every permission.
public interface ManageRolesPort {

    List<RoleSummary> list();

    RoleSummary get(RoleId id);

    RoleSummary create(String name, @Nullable String description, Set<Permission> permissions);

    // An empty argument leaves its part unchanged; sending the current value is not a change. A null
    // expectedVersion applies the change to what is stored.
    RoleSummary update(
            RoleId id,
            Optional<String> name,
            Optional<String> description,
            Optional<Set<Permission>> permissions,
            @Nullable Long expectedVersion);

    // A role held by a disabled user is still in use.
    void delete(RoleId id);
}
