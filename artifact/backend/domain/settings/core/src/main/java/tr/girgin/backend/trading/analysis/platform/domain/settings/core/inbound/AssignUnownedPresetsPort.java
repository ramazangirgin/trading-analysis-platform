package tr.girgin.backend.trading.analysis.platform.domain.settings.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.OwnerId;

public interface AssignUnownedPresetsPort {

    // Presets that already have an owner stay as they are.
    int assignUnowned(OwnerId owner);
}
