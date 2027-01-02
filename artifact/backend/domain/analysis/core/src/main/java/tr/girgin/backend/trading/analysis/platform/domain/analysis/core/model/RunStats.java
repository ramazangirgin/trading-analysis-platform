package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

import java.math.BigDecimal;
import java.time.Duration;
import org.jspecify.annotations.Nullable;

// costUsd is null until pricing is known.
public record RunStats(
        long llmCalls,
        long toolCalls,
        long tokensIn,
        long tokensOut,
        @Nullable BigDecimal costUsd,
        Duration elapsed) {}
