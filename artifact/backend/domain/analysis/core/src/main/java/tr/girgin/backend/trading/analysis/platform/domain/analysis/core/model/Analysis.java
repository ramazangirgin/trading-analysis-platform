package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record Analysis(
        AnalysisId id,
        AnalysisSpec spec,
        AnalysisStatus status,
        AnalysisSource source,
        @Nullable Rating rating,
        @Nullable String decision,
        RunStats stats,
        Instant createdAt,
        @Nullable Instant startedAt,
        @Nullable Instant endedAt,
        @Nullable AnalysisErrorCode errorCode,
        @Nullable String errorMessage,
        @Nullable String externalRef,
        // Kept so a restarted platform can find the run again.
        @Nullable String runnerRef,
        // Null only on a record from before owners existed, or an import made before the first admin,
        // until an owner is assigned.
        @Nullable OwnerId owner,
        Visibility visibility,
        // Null until the first change.
        @Nullable Instant visibilityChangedAt,
        // Optimistic lock, owned by persistence: null on a record the core builds before its first save,
        // carried along unchanged by every transition.
        @Nullable Long version) {}
