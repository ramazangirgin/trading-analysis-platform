package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.eventstore;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunEvent;

public interface EventStorePort {

    // Events with seq > afterSeq, in order.
    List<RunEvent> read(AnalysisId id, long afterSeq);

    // For an event the platform produced itself, e.g. the end of a run that died.
    void append(AnalysisId id, RunEvent event);
}
