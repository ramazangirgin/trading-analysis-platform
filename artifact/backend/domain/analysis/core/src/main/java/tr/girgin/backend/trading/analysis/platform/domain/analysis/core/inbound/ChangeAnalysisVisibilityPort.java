package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import org.jspecify.annotations.Nullable;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisAccess;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Visibility;

public interface ChangeAnalysisVisibilityPort {

    // Asking for the visibility the analysis has returns it unchanged.
    Analysis change(AnalysisId id, Visibility visibility, AnalysisAccess access, @Nullable Long version);
}
