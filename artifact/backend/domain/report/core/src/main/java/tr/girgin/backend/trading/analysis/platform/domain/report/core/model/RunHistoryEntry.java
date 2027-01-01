package tr.girgin.backend.trading.analysis.platform.domain.report.core.model;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

// From <data-dir>/runs.json of a third-party UI, which may leave out the fields marked @Nullable.
public record RunHistoryEntry(
        String id,
        ReportKey key,
        // upstream's analyst keys: market, social, news, fundamentals
        List<String> analysts,
        Status status,
        @Nullable String error,
        @Nullable String llmProvider,
        @Nullable String deepThinkLlm,
        @Nullable String quickThinkLlm,
        @Nullable Integer researchDepth,
        @Nullable String outputLanguage,
        long llmCalls,
        long toolCalls,
        long tokensIn,
        long tokensOut,
        @Nullable BigDecimal costUsd,
        Duration elapsed,
        @Nullable Instant startedAt,
        Instant endedAt) {

    public enum Status {
        COMPLETED,
        FAILED,
        STOPPED
    }
}
