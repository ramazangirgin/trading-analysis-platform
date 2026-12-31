package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

import java.time.Instant;

public record Analysis(
        AnalysisId id,
        AnalysisSpec spec,
        AnalysisStatus status,
        AnalysisSource source,
        Rating rating,
        String decision,
        RunStats stats,
        Instant createdAt,
        Instant startedAt,
        Instant endedAt,
        AnalysisErrorCode errorCode,
        String errorMessage,
        String externalRef,
        // Kept so a restarted platform can find the run again.
        String runnerRef,
        // Null only on a record from before owners existed, or an import made before the first admin,
        // until an owner is assigned.
        OwnerId owner,
        Visibility visibility,
        // Null until the first change.
        Instant visibilityChangedAt,
        // Optimistic lock, owned by persistence: null on a record the core builds before its first save,
        // carried along unchanged by every transition.
        Long version) {}
