package tr.girgin.backend.trading.analysis.platform.domain.identity.core.model;

import java.util.Set;

public record AuthenticatedUser(
        UserId id, Username username, Set<String> roleNames, Set<Permission> permissions, boolean mustChangePassword) {}
