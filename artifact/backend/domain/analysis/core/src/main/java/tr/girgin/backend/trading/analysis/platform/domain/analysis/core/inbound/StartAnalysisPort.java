package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSpec;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;

public interface StartAnalysisPort {

    // The run is queued and starts as soon as a runner slot is free.
    Analysis start(AnalysisSpec spec, OwnerId owner);
}
