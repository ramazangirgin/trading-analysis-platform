package tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.NullValueMappingStrategy;
import tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.entity.AnalysisLimitsEmbeddable;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.library.mapper.SharedMapperConfig;

@Mapper(config = SharedMapperConfig.class, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
public interface AnalysisLimitsEmbeddableToAnalysisLimitsMapper {

    AnalysisLimits map(AnalysisLimitsEmbeddable source);
}
