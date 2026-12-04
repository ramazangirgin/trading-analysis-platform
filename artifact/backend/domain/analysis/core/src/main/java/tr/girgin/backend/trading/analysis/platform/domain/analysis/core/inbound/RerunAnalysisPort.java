package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisAccess;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;

public interface RerunAnalysisPort {

    // The new run is owned by the caller and private. An analysis the caller may not manage, a public one of
    // another user included, is NOT_FOUND.
    Analysis rerun(AnalysisId id, AnalysisAccess access);
}
