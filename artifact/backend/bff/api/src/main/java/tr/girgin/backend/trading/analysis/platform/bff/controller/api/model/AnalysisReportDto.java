package tr.girgin.backend.trading.analysis.platform.bff.controller.api.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;

// sections is keyed like the runner's report_section events ("market_report"); debates by speaker ("bull",
// "research_judge", "risk_judge").
public record AnalysisReportDto(
        Map<String, String> sections,
        Map<String, String> debates,
        RatingEnumDto rating,
        List<String> sources,
        Instant modifiedAt) {}
