package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper;

import org.mapstruct.Mapper;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.AnalysisLimitsDto;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.library.mapper.OptionalIntToIntegerMapper;
import tr.girgin.backend.trading.analysis.platform.library.mapper.SharedMapperConfig;

@Mapper(config = SharedMapperConfig.class, uses = OptionalIntToIntegerMapper.class)
public interface AnalysisLimitsToAnalysisLimitsDtoMapper {

    AnalysisLimitsDto map(AnalysisLimits source);
}
