package tr.girgin.backend.trading.analysis.platform.domain.settings.core.model;

public record SecretStatus(String name, SecretSource source, String maskedValue) {}
