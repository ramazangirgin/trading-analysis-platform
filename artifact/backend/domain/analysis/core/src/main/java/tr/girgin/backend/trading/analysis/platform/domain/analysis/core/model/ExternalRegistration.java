package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

public record ExternalRegistration(Analysis analysis, Outcome outcome) {

    public enum Outcome {
        CREATED,
        UPDATED,
        // Also when the platform itself ran this ticker and date.
        UNCHANGED
    }
}
