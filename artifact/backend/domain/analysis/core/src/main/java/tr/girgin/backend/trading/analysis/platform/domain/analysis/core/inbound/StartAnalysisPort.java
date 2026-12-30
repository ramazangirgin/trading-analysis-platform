package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSpec;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;

public interface StartAnalysisPort {

    // The run is queued and starts as soon as a runner slot is free. An empty quota means no limit.
    Analysis start(AnalysisSpec spec, OwnerId owner, Optional<RunQuota> quota);
}
