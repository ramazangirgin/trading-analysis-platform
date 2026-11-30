package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.runner;

import java.util.Map;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSpec;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunHandle;

public interface RunnerPort {

    // Returns immediately; events and the exit arrive on the sink from a runner-owned thread.
    RunHandle start(AnalysisId id, AnalysisSpec spec, Map<String, String> environment, RunEventSink sink);

    void stop(RunHandle handle);

    // Follows a run that an earlier platform process started; returns false when the run is gone.
    // Events after afterSeq, then onExit, as for start; stop works on the handle again.
    boolean reattach(AnalysisId id, RunHandle handle, long afterSeq, RunEventSink sink);
}
