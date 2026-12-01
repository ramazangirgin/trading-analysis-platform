package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

import java.util.Set;

// A null field and an empty visibilities match everything.
public record AnalysisFilter(
        AnalysisStatus status, String ticker, OwnerId owner, Set<Visibility> visibilities, OwnerId notOwner) {}
