package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

import java.time.Instant;
import java.util.Map;

public record RunEvent(
        long seq,
        Instant timestamp,
        RunEventType type,
        // rating on DECISION, outcome and error on RUN_FINISHED, stats on STATS; null elsewhere.
        Rating rating,
        RunOutcome outcome,
        RunStats stats,
        String error,
        // Every protocol field as sent, for the UI.
        Map<String, Object> payload) {}
