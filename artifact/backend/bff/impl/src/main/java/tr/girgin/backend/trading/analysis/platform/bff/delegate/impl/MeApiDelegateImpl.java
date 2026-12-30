package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl;

import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.MeApiDelegate;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.AnalysisQuotaDto;
import tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.config.CurrentUser;
import tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.config.RequiresPermission;
import tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper.AnalysisQuotaToAnalysisQuotaDtoMapper;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Permission;
import tr.girgin.backend.trading.analysis.platform.orchestration.analysisquota.GetAnalysisQuotaUseCase;

@Service
class MeApiDelegateImpl implements MeApiDelegate {

    private final GetAnalysisQuotaUseCase getAnalysisQuotaUseCase;
    private final AnalysisQuotaToAnalysisQuotaDtoMapper analysisQuotaToAnalysisQuotaDtoMapper;
    private final CurrentUser currentUser;

    MeApiDelegateImpl(
            GetAnalysisQuotaUseCase getAnalysisQuotaUseCase,
            AnalysisQuotaToAnalysisQuotaDtoMapper analysisQuotaToAnalysisQuotaDtoMapper,
            CurrentUser currentUser) {
        this.getAnalysisQuotaUseCase = getAnalysisQuotaUseCase;
        this.analysisQuotaToAnalysisQuotaDtoMapper = analysisQuotaToAnalysisQuotaDtoMapper;
        this.currentUser = currentUser;
    }

    @Override
    @RequiresPermission(Permission.ANALYSIS_RUN)
    public AnalysisQuotaDto getAnalysisQuota() {
        return analysisQuotaToAnalysisQuotaDtoMapper.map(getAnalysisQuotaUseCase.usage(
                new OwnerId(currentUser.id().value()), currentUser.has(Permission.ANALYSIS_UNLIMITED)));
    }
}
