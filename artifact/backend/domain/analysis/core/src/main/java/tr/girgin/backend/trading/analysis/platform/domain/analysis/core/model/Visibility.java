package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

public enum Visibility {
    PRIVATE,
    PUBLIC,
    // A visitor without a session sees only part of the analysis.
    PARTIAL
}
