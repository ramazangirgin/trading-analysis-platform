package tr.girgin.backend.trading.analysis.platform.domain.settings.core.model;

import org.jspecify.annotations.Nullable;

// version belongs to persistence: null while nothing is stored.
public record AnalysisDefaults(
        String llmProvider,
        String deepThinkLlm,
        String quickThinkLlm,
        int maxDebateRounds,
        int maxRiskDiscussRounds,
        @Nullable Long version) {}
