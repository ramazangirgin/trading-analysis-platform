package tr.girgin.backend.trading.analysis.platform.domain.settings.core.outbound.persistence;

import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.AnalysisDefaults;

public interface AnalysisDefaultsRepositoryPort {

    Optional<AnalysisDefaults> find();

    AnalysisDefaults save(AnalysisDefaults defaults);
}
