package tr.girgin.backend.trading.analysis.platform.domain.settings.core.outbound.persistence;

import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.Preset;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.PresetId;

public interface PresetRepositoryPort {

    // A null owner returns every preset, also those without an owner.
    List<Preset> findAll(@Nullable OwnerId owner);

    Optional<Preset> findById(PresetId id);

    Preset save(Preset preset);

    boolean delete(PresetId id);

    List<Preset> findWithoutOwner();
}
