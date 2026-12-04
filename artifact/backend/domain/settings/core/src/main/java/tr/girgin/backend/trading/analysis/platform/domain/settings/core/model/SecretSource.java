package tr.girgin.backend.trading.analysis.platform.domain.settings.core.model;

public enum SecretSource {
    // The only file the platform writes.
    PLATFORM,
    // Read-only, e.g. TradingAgents' own .env.
    EXTERNAL_FILE
}
