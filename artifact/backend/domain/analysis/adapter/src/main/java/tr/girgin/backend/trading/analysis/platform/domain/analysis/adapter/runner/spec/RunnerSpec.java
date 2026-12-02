package tr.girgin.backend.trading.analysis.platform.domain.analysis.adapter.runner.spec;

import java.util.List;

public record RunnerSpec(
        String runId,
        String ticker,
        String tradeDate,
        String assetType,
        List<String> analysts,
        String llmProvider,
        String deepThinkLlm,
        String quickThinkLlm,
        int maxDebateRounds,
        int maxRiskDiscussRounds,
        String outputLanguage,
        boolean checkpointEnabled) {}
