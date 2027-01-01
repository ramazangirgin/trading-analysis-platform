package tr.girgin.backend.trading.analysis.platform.orchestration.analysisstart;

import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.RerunAnalysisPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisAccess;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.orchestration.analysisquota.GetAnalysisQuotaUseCase;

@Service
public class RerunAnalysisUseCase {

    private final RerunAnalysisPort rerunAnalysisPort;
    private final GetAnalysisQuotaUseCase getAnalysisQuotaUseCase;

    RerunAnalysisUseCase(RerunAnalysisPort rerunAnalysisPort, GetAnalysisQuotaUseCase getAnalysisQuotaUseCase) {
        this.rerunAnalysisPort = rerunAnalysisPort;
        this.getAnalysisQuotaUseCase = getAnalysisQuotaUseCase;
    }

    public Analysis rerun(AnalysisId id, AnalysisAccess access, boolean unlimited) {
        return rerunAnalysisPort.rerun(id, access, getAnalysisQuotaUseCase.quota(access.user(), unlimited));
    }
}
