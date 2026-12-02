package tr.girgin.backend.trading.analysis.platform.domain.identity.core.model;

// userCount counts enabled and disabled users.
public record RoleSummary(Role role, long userCount) {}
