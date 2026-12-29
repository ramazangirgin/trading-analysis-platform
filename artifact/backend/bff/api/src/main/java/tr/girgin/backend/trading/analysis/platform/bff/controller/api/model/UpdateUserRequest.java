package tr.girgin.backend.trading.analysis.platform.bff.controller.api.model;

import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Optional;

public record UpdateUserRequest(
        Optional<List<@NotBlank String>> roleIds,
        Optional<Boolean> enabled,
        Optional<AnalysisLimitsDto> analysisLimits,
        Long version) {}
