package tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.entity.AnalysisLimitsEmbeddable;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;

class AnalysisLimitsEmbeddableToAnalysisLimitsMapperTest {

    private final AnalysisLimitsEmbeddableToAnalysisLimitsMapper analysisLimitsEmbeddableToAnalysisLimitsMapper =
            new AnalysisLimitsEmbeddableToAnalysisLimitsMapperImpl();

    @Test
    void aMissingEmbeddableGivesThreeEmptyValues() {
        assertThat(analysisLimitsEmbeddableToAnalysisLimitsMapper.map(null))
                .isEqualTo(new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty()));
    }

    @Test
    void setValuesAreKept() {
        AnalysisLimitsEmbeddable embeddable = new AnalysisLimitsEmbeddable();
        embeddable.setDay(5);
        embeddable.setMonth(50);

        assertThat(analysisLimitsEmbeddableToAnalysisLimitsMapper.map(embeddable))
                .isEqualTo(new AnalysisLimits(OptionalInt.of(5), OptionalInt.empty(), OptionalInt.of(50)));
    }
}
