package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunEvent;

public interface RunEventListener {

    void onEvent(RunEvent event);

    void onComplete();
}
