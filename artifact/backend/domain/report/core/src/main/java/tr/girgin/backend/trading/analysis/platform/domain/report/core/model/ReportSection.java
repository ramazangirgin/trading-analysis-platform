package tr.girgin.backend.trading.analysis.platform.domain.report.core.model;

// In pipeline order: sections come out in declaration order, and the preview takes its excerpt
// from the first allowed one. Named as upstream's state keys, except DEEP_ANALYSIS: a
// deep-analysis skill's write-up of a whole run, found beside the data dir.
public enum ReportSection {
    MARKET_REPORT,
    SENTIMENT_REPORT,
    NEWS_REPORT,
    FUNDAMENTALS_REPORT,
    INVESTMENT_PLAN,
    TRADER_INVESTMENT_PLAN,
    FINAL_TRADE_DECISION,
    DEEP_ANALYSIS
}
