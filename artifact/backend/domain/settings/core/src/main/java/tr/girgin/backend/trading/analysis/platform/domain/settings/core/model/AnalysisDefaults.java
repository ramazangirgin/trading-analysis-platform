package tr.girgin.backend.trading.analysis.platform.domain.settings.core.model;

// version belongs to persistence: null while nothing is stored.
public record AnalysisDefaults(
        String llmProvider,
        String deepThinkLlm,
        String quickThinkLlm,
        int maxDebateRounds,
        int maxRiskDiscussRounds,
        Long version) {}
