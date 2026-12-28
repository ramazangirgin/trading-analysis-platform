package tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.EffectiveAnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;

public interface GetAnalysisLimitsPort {

    // The user's own limits with the platform defaults filled in; whether the user is unlimited is not
    // considered. Fails with USER_NOT_FOUND.
    EffectiveAnalysisLimits effective(UserId id);
}
