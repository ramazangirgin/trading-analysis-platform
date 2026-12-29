package tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.entity.AnalysisLimitsEmbeddable;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.library.mapper.OptionalIntToIntegerMapper;
import tr.girgin.backend.trading.analysis.platform.library.mapper.SharedMapperConfig;

@Mapper(config = SharedMapperConfig.class, uses = OptionalIntToIntegerMapper.class)
public interface AnalysisLimitsToAnalysisLimitsEmbeddableMapper {

    AnalysisLimitsEmbeddable map(AnalysisLimits source);
}
