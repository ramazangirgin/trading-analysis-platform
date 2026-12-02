package tr.girgin.backend.trading.analysis.platform.domain.report.core.model;

import java.time.LocalDate;

public record ReportKey(String ticker, LocalDate tradeDate) {}
