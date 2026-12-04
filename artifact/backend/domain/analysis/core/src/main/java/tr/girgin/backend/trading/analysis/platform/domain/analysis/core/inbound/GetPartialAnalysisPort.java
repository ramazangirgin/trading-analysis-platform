package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;

public interface GetPartialAnalysisPort {

    // Anything but a partial, completed analysis is NOT_FOUND, so a private or public one is not revealed.
    Analysis get(AnalysisId id);
}
