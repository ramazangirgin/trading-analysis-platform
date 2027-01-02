package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import org.jspecify.annotations.Nullable;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.ExternalAnalysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.ExternalRegistration;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;

public interface RegisterExternalAnalysisPort {

    // Idempotent per data dir source; runs the platform started are never overwritten.
    // A new record belongs to owner; a refreshed one keeps its stored owner.
    ExternalRegistration register(ExternalAnalysis external, @Nullable OwnerId owner);
}
