package tr.girgin.backend.trading.analysis.platform.domain.report.core.model;

import java.time.LocalDate;

// The moving averages are computed the way upstream's market analyst reads them
// (close_10_ema, close_50_sma, close_200_sma).
public record PricePoint(LocalDate date, double close, long volume, double ema10, double sma50, double sma200) {}
