package tr.girgin.backend.trading.analysis.platform.domain.report.core.outbound.prices;

import java.time.LocalDate;
import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.PriceBar;

// Read-only: the cache belongs to upstream TradingAgents and a third-party UI.
public interface PriceCachePort {

    // Reads the cache file that covers upTo best; empty when the cache has nothing for the ticker.
    List<PriceBar> read(String ticker, LocalDate upTo);
}
