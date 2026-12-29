package tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.mapper;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import org.mapstruct.Mapper;
import tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.entity.AnalysisLimitsEmbeddable;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.library.mapper.SharedMapperConfig;

@Mapper(config = SharedMapperConfig.class)
public interface AnalysisLimitsEmbeddableToAnalysisLimitsMapper {

    // Hand-written: Hibernate reads an embeddable whose columns are all NULL as null, and a generated mapper would
    // then build a record of null OptionalInts.
    default AnalysisLimits map(AnalysisLimitsEmbeddable source) {
        AnalysisLimitsEmbeddable stored = Objects.requireNonNullElseGet(source, AnalysisLimitsEmbeddable::new);
        return new AnalysisLimits(map(stored.getDay()), map(stored.getWeek()), map(stored.getMonth()));
    }

    private OptionalInt map(Integer value) {
        return Optional.ofNullable(value).map(OptionalInt::of).orElseGet(OptionalInt::empty);
    }
}
