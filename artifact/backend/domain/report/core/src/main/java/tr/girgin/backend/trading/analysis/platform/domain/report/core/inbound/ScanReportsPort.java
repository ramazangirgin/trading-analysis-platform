package tr.girgin.backend.trading.analysis.platform.domain.report.core.inbound;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.Report;

public interface ScanReportsPort {

    List<Report> scan();
}
