package tr.girgin.backend.trading.analysis.platform.bff.controller.api.model;

import java.util.Map;

public record ApiErrorDto(String errorCode, String message, Map<String, Object> params) {}
