package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.runner;

import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunEvent;

public interface RunEventSink {

    void onEvent(RunEvent event);

    // Called exactly once, after the last event.
    void onExit(int exitCode);
}
