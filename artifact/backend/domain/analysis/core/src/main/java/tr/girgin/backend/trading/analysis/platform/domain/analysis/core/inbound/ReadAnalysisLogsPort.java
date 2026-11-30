package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisAccess;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;

public interface ReadAnalysisLogsPort {

    // Secrets are masked. An analysis the caller may not manage, a public one of another user included, is NOT_FOUND.
    List<String> tailLogs(AnalysisId id, AnalysisAccess access, int maxLines);
}
