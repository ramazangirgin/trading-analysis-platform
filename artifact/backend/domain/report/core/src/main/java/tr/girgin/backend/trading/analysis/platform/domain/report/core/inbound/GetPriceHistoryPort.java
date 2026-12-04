package tr.girgin.backend.trading.analysis.platform.domain.report.core.inbound;

import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.PriceHistory;
import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.ReportKey;

public interface GetPriceHistoryPort {

    Optional<PriceHistory> get(ReportKey key);
}
