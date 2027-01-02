package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

// From a third-party UI's runs.json: the models, usage and timing that report files do not hold.
public record ExternalRun(
        String id,
        AnalysisStatus status,
        @Nullable String errorMessage,
        @Nullable String llmProvider,
        @Nullable String deepThinkLlm,
        @Nullable String quickThinkLlm,
        int debateRounds,
        @Nullable String outputLanguage,
        RunStats stats,
        @Nullable Instant startedAt,
        Instant endedAt) {}
