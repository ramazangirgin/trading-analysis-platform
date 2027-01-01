package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.QuotaWindowUsage;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;

public interface GetAnalysisQuotaPort {

    // Day, week and month, in this order.
    List<QuotaWindowUsage> usage(OwnerId owner, RunQuota quota);
}
