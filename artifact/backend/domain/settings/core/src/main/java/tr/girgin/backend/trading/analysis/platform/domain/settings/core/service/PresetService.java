package tr.girgin.backend.trading.analysis.platform.domain.settings.core.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.exception.SettingsError;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.exception.SettingsException;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.inbound.AssignUnownedPresetsPort;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.inbound.ManagePresetsPort;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.Preset;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.PresetAccess;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.PresetId;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.outbound.persistence.PresetRepositoryPort;

@Service
class PresetService implements ManagePresetsPort, AssignUnownedPresetsPort {

    private static final int MAX_NAME = 80;
    private static final int MAX_PAYLOAD = 20_000;

    private final PresetRepositoryPort presetRepositoryPort;

    PresetService(PresetRepositoryPort presetRepositoryPort) {
        this.presetRepositoryPort = presetRepositoryPort;
    }

    @Override
    public List<Preset> listPresets(PresetAccess access, boolean allUsers) {
        @Nullable OwnerId owner = allUsers && access.allUsers() ? null : access.user();
        return presetRepositoryPort.findAll(owner).stream()
                .sorted(Comparator.comparing(p -> p.name().toLowerCase()))
                .toList();
    }

    @Override
    public Preset createPreset(String name, String payload, OwnerId owner) {
        return presetRepositoryPort.save(
                new Preset(newId(), validName(name), validPayload(payload), owner, null, null));
    }

    @Override
    public Preset updatePreset(
            PresetId id, String name, String payload, @Nullable Long expectedVersion, PresetAccess access) {
        Preset stored = visible(id, access);
        @Nullable Long version = expectedVersion == null ? stored.version() : expectedVersion;
        try {
            return presetRepositoryPort.save(
                    new Preset(id, validName(name), validPayload(payload), stored.owner(), null, version));
        } catch (OptimisticLockingFailureException _) {
            throw new SettingsException(
                    SettingsError.CONCURRENT_UPDATE,
                    "Preset was changed concurrently: " + id.value(),
                    Map.of("id", id.value()));
        }
    }

    @Override
    public void deletePreset(PresetId id, PresetAccess access) {
        visible(id, access);
        if (!presetRepositoryPort.delete(id)) {
            throw notFound(id);
        }
    }

    @Override
    public int assignUnowned(OwnerId owner) {
        List<Preset> unowned = presetRepositoryPort.findWithoutOwner();
        unowned.forEach(preset -> presetRepositoryPort.save(
                new Preset(preset.id(), preset.name(), preset.payload(), owner, null, preset.version())));
        return unowned.size();
    }

    private Preset visible(PresetId id, PresetAccess access) {
        return presetRepositoryPort
                .findById(id)
                .filter(preset -> canSee(access, preset))
                .orElseThrow(() -> notFound(id));
    }

    // A preset without an owner is seen by allUsers only.
    private boolean canSee(PresetAccess access, Preset preset) {
        return access.allUsers() || access.user().equals(preset.owner());
    }

    private PresetId newId() {
        return new PresetId(UUID.randomUUID().toString());
    }

    private String validName(String name) {
        String trimmed = name == null ? "" : name.strip();
        if (trimmed.isEmpty() || trimmed.length() > MAX_NAME) {
            throw new SettingsException(SettingsError.INVALID_PRESET, "Invalid preset name", Map.of("field", "name"));
        }
        return trimmed;
    }

    private String validPayload(String payload) {
        if (payload == null || payload.isBlank() || payload.length() > MAX_PAYLOAD) {
            throw new SettingsException(
                    SettingsError.INVALID_PRESET, "Invalid preset payload", Map.of("field", "payload"));
        }
        return payload;
    }

    private SettingsException notFound(PresetId id) {
        return new SettingsException(
                SettingsError.PRESET_NOT_FOUND, "Preset not found: " + id.value(), Map.of("id", id.value()));
    }
}
