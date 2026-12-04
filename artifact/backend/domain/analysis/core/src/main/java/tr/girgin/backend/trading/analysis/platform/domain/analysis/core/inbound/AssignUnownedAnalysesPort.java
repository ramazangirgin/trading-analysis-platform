package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;

public interface AssignUnownedAnalysesPort {

    int assignUnowned(OwnerId owner);
}
