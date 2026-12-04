package tr.girgin.backend.trading.analysis.platform.domain.report.core.model;

import java.time.LocalDate;

public record PriceBar(LocalDate date, double open, double high, double low, double close, long volume) {}
