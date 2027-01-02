package tr.girgin.backend.trading.analysis.platform.domain.settings.core.inbound;

import java.util.List;
import org.jspecify.annotations.Nullable;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.Preset;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.PresetAccess;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.PresetId;

// A preset the caller may not see fails with PRESET_NOT_FOUND, as a missing one does.
public interface ManagePresetsPort {

    // allUsers without the permission (access.allUsers()) is ignored.
    List<Preset> listPresets(PresetAccess access, boolean allUsers);

    Preset createPreset(String name, String payload, OwnerId owner);

    // A null expectedVersion updates what is stored; a different stored version fails with CONCURRENT_UPDATE.
    Preset updatePreset(PresetId id, String name, String payload, @Nullable Long expectedVersion, PresetAccess access);

    void deletePreset(PresetId id, PresetAccess access);
}
