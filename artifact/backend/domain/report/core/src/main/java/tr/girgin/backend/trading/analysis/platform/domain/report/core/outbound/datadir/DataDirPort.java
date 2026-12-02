package tr.girgin.backend.trading.analysis.platform.domain.report.core.outbound.datadir;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.ReportContent;
import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.ReportKey;

// Read-only: the files belong to upstream TradingAgents and a third-party UI.
public interface DataDirPort {

    // Unreadable files are skipped.
    List<ReportContent> readAll();

    List<ReportContent> read(ReportKey key);
}
