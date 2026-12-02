package tr.girgin.backend.trading.analysis.platform.domain.settings.core.outbound.persistence;

import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.AnalysisDefaults;

/** Stores the platform's analysis defaults, a single record. */
public interface AnalysisDefaultsRepositoryPort {

    Optional<AnalysisDefaults> find();

    AnalysisDefaults save(AnalysisDefaults defaults);
}
