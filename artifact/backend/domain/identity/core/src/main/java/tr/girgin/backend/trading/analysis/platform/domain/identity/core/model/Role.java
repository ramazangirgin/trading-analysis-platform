package tr.girgin.backend.trading.analysis.platform.domain.identity.core.model;

import java.util.Set;
import org.jspecify.annotations.Nullable;

// version is null on a role the core builds before its first save; the core carries it along unchanged.
public record Role(
        RoleId id,
        String name,
        boolean builtIn,
        String description,
        Set<Permission> permissions,
        @Nullable Long version) {}
