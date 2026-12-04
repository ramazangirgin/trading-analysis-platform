package tr.girgin.backend.trading.analysis.platform.bff.controller.api.model;

import java.time.Instant;

// version counts the saves; sent back on an update, it fails the update if someone else changed the preset
// meanwhile.
public record PresetDto(
        String id, String name, PresetValuesDto values, PresetOwnerDto owner, Instant updatedAt, Long version) {}
