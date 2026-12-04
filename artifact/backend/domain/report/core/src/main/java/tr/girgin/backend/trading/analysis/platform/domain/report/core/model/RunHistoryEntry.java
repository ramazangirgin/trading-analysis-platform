package tr.girgin.backend.trading.analysis.platform.domain.report.core.model;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

// From <data-dir>/runs.json of a third-party UI. Fields the file leaves out are null (costUsd,
// researchDepth, the models...).
public record RunHistoryEntry(
        String id,
        ReportKey key,
        // upstream's analyst keys: market, social, news, fundamentals
        List<String> analysts,
        Status status,
        String error,
        String llmProvider,
        String deepThinkLlm,
        String quickThinkLlm,
        Integer researchDepth,
        String outputLanguage,
        long llmCalls,
        long toolCalls,
        long tokensIn,
        long tokensOut,
        BigDecimal costUsd,
        Duration elapsed,
        Instant startedAt,
        Instant endedAt) {

    public enum Status {
        COMPLETED,
        FAILED,
        STOPPED
    }
}
