package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.PartialAnalysisPage;

public interface ListPartialAnalysesPort {

    // Newest first; page counts from 0.
    PartialAnalysisPage list(int page, int size);
}
