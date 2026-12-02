package tr.girgin.backend.trading.analysis.platform.domain.settings.core.outbound.persistence;

import java.util.List;
import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.Preset;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.PresetId;

/** Stores presets. */
public interface PresetRepositoryPort {

    // A null owner returns every preset, also those without an owner.
    List<Preset> findAll(OwnerId owner);

    Optional<Preset> findById(PresetId id);

    Preset save(Preset preset);

    boolean delete(PresetId id);

    // Raises the version of each preset it assigns, so an editor holding the old version conflicts.
    int assignOwnerWhereMissing(OwnerId owner);
}
