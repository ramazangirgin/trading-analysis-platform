package tr.girgin.backend.trading.analysis.platform.domain.report.core.model;

import java.util.List;

public record PriceHistory(ReportKey key, List<PricePoint> points) {}
