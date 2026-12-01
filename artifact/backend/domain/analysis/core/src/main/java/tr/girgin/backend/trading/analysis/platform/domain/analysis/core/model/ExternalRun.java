package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

import java.time.Instant;

// From a third-party UI's runs.json: the models, usage and timing that report files do not hold.
public record ExternalRun(
        String id,
        AnalysisStatus status,
        String errorMessage,
        String llmProvider,
        String deepThinkLlm,
        String quickThinkLlm,
        int debateRounds,
        String outputLanguage,
        RunStats stats,
        Instant startedAt,
        Instant endedAt) {}
