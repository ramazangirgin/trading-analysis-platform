package tr.girgin.backend.trading.analysis.platform.bff.controller.api.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum AnalysisErrorCodeEnumDto {
    RUNNER_ERROR("runner_error"),
    RUNNER_DIED("runner_died"),
    RUNNER_START_FAILED("runner_start_failed"),
    PLATFORM_RESTARTED("platform_restarted"),
    INCOMPLETE_REPORT("incomplete_report");

    private final String key;

    AnalysisErrorCodeEnumDto(String key) {
        this.key = key;
    }

    @JsonValue
    public String key() {
        return key;
    }
}
