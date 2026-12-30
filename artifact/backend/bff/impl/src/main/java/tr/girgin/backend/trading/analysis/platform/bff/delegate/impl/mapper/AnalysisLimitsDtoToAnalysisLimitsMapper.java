package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper;

import org.mapstruct.Mapper;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.AnalysisLimitsDto;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.library.mapper.IntegerToOptionalIntMapper;
import tr.girgin.backend.trading.analysis.platform.library.mapper.SharedMapperConfig;

@Mapper(config = SharedMapperConfig.class, uses = IntegerToOptionalIntMapper.class)
public interface AnalysisLimitsDtoToAnalysisLimitsMapper {

    AnalysisLimits map(AnalysisLimitsDto source);
}
