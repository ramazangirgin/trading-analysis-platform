package tr.girgin.backend.trading.analysis.platform.domain.settings.core.model;

import java.time.Instant;

// The payload is the frontend's JSON, stored as is: the settings domain does not interpret analysis specs.
// owner is null only on a preset from before ownership, until the startup assignment has run.
// updatedAt and version belong to persistence: null on a preset the core builds before its first save.
public record Preset(PresetId id, String name, String payload, OwnerId owner, Instant updatedAt, Long version) {}
