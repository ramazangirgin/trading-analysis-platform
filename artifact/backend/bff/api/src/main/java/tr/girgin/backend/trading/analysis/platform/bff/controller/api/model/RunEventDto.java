package tr.girgin.backend.trading.analysis.platform.bff.controller.api.model;

import java.time.Instant;
import java.util.Map;

// type is the wire name of docs/event-protocol.md; payload holds the fields as the runner sent them.
public record RunEventDto(long seq, Instant timestamp, String type, Map<String, Object> payload) {}
