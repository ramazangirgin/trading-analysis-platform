package tr.girgin.backend.trading.analysis.platform.orchestration.analysisquota;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.GetAnalysisQuotaPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound.GetAnalysisLimitsPort;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.EffectiveAnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.orchestration.analysisquota.model.AnalysisQuota;

@Service
public class GetAnalysisQuotaUseCase {

    private final GetAnalysisLimitsPort getAnalysisLimitsPort;
    private final GetAnalysisQuotaPort getAnalysisQuotaPort;

    public GetAnalysisQuotaUseCase(
            GetAnalysisLimitsPort getAnalysisLimitsPort, GetAnalysisQuotaPort getAnalysisQuotaPort) {
        this.getAnalysisLimitsPort = getAnalysisLimitsPort;
        this.getAnalysisQuotaPort = getAnalysisQuotaPort;
    }

    public Optional<RunQuota> quota(OwnerId owner, boolean unlimited) {
        if (unlimited) {
            return Optional.empty();
        }
        EffectiveAnalysisLimits limits = getAnalysisLimitsPort.effective(new UserId(owner.value()));
        return Optional.of(new RunQuota(limits.day(), limits.week(), limits.month()));
    }

    public AnalysisQuota usage(OwnerId owner, boolean unlimited) {
        return quota(owner, unlimited)
                .map(quota -> new AnalysisQuota(false, getAnalysisQuotaPort.usage(owner, quota)))
                .orElseGet(() -> new AnalysisQuota(true, List.of()));
    }
}
