package tr.girgin.backend.trading.analysis.platform.bff.controller.api.model;

// The value itself is never returned: maskedValue holds only its last four characters.
public record SecretStatusDto(String name, String source, String maskedValue) {}
