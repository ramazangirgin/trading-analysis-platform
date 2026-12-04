package tr.girgin.backend.trading.analysis.platform.bff.controller.api.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// sections is keyed like the report's ("market_report"); lockedSections holds the keys of the report sections
// and debate speakers that are not sent.
public record AnalysisPreviewDto(
        String id,
        String ticker,
        LocalDate analysisDate,
        RatingEnumDto rating,
        Map<String, String> sections,
        List<String> lockedSections) {}
