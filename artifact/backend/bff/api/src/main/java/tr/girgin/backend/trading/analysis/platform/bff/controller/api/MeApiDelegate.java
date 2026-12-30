package tr.girgin.backend.trading.analysis.platform.bff.controller.api;

import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.AnalysisQuotaDto;

public interface MeApiDelegate {

    AnalysisQuotaDto getAnalysisQuota();
}
