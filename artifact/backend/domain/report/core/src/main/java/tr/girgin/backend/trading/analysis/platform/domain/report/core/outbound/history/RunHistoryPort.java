package tr.girgin.backend.trading.analysis.platform.domain.report.core.outbound.history;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.RunHistoryEntry;

// Read-only: the file belongs to upstream TradingAgents and a third-party UI.
public interface RunHistoryPort {

    // Runs still in progress, or without a valid ticker and date, are left out.
    List<RunHistoryEntry> readAll();
}
