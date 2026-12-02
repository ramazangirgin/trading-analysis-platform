package tr.girgin.backend.trading.analysis.platform.domain.report.core.inbound;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.RunHistoryEntry;

public interface ScanRunHistoryPort {

    List<RunHistoryEntry> scan();
}
