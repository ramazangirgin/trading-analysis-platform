package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

import java.util.Set;
import org.jspecify.annotations.Nullable;

// A null field and an empty visibilities match everything.
public record AnalysisFilter(
        @Nullable AnalysisStatus status,
        @Nullable String ticker,
        @Nullable OwnerId owner,
        Set<Visibility> visibilities,
        @Nullable OwnerId notOwner) {}
