package tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.entity.AnalysisLimitsEmbeddable;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;

class AnalysisLimitsEmbeddableToAnalysisLimitsMapperTest {

    private final AnalysisLimitsEmbeddableToAnalysisLimitsMapper analysisLimitsEmbeddableToAnalysisLimitsMapper =
            new AnalysisLimitsEmbeddableToAnalysisLimitsMapperImpl();

    @Test
    void aNullEmbeddableGivesThreeNulls() {
        assertThat(analysisLimitsEmbeddableToAnalysisLimitsMapper.map(null))
                .isEqualTo(new AnalysisLimits(null, null, null));
    }

    @Test
    void setValuesAreKept() {
        AnalysisLimitsEmbeddable source = new AnalysisLimitsEmbeddable();
        source.setDay(5);
        source.setMonth(50);

        assertThat(analysisLimitsEmbeddableToAnalysisLimitsMapper.map(source))
                .isEqualTo(new AnalysisLimits(5, null, 50));
    }
}
