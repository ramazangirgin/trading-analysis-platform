package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisAccess;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;

public interface SubscribeAnalysisEventsPort {

    // Replays the stored events with seq > afterSeq, then delivers live ones in order and without duplicates.
    // An analysis the caller may not see is NOT_FOUND, before any event is delivered.
    EventSubscription subscribe(AnalysisId id, long afterSeq, AnalysisAccess access, RunEventListener listener);
}
