package tr.girgin.backend.trading.analysis.platform.orchestration.health.model;

import java.util.Map;

// name and code are stable: the UI translates them.
public record HealthCheck(String name, HealthStatus status, String code, Map<String, Object> params) {}
