package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisAccess;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;

public interface RerunAnalysisPort {

    // The new run is owned by the caller and private. An analysis the caller may not manage, a public one of
    // another user included, is NOT_FOUND. An empty quota means no limit.
    Analysis rerun(AnalysisId id, AnalysisAccess access, Optional<RunQuota> quota);
}
