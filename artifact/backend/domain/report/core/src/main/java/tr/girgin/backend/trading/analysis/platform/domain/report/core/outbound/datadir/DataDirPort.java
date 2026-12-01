package tr.girgin.backend.trading.analysis.platform.domain.report.core.outbound.datadir;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.ReportContent;
import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.ReportKey;

public interface DataDirPort {

    // Unreadable files are skipped.
    List<ReportContent> readAll();

    List<ReportContent> read(ReportKey key);
}
