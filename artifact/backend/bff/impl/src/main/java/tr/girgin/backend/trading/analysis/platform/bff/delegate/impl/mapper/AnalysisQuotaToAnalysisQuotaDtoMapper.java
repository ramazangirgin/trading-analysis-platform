package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper;

import org.mapstruct.Mapper;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.AnalysisQuotaDto;
import tr.girgin.backend.trading.analysis.platform.library.mapper.SharedMapperConfig;
import tr.girgin.backend.trading.analysis.platform.orchestration.analysisquota.model.AnalysisQuota;

@Mapper(config = SharedMapperConfig.class)
public interface AnalysisQuotaToAnalysisQuotaDtoMapper {

    AnalysisQuotaDto map(AnalysisQuota source);
}
