package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

public enum Rating {
    BUY,
    OVERWEIGHT,
    HOLD,
    UNDERWEIGHT,
    SELL,
    // Upstream could not parse a rating.
    REVIEW
}
