package tr.girgin.backend.trading.analysis.platform.domain.report.adapter.datadir.json;

// The shape upstream's _log_state writes.
public record FullStateLog(
        String marketReport,
        String sentimentReport,
        String newsReport,
        String fundamentalsReport,
        InvestmentDebate investmentDebateState,
        String traderInvestmentDecision,
        RiskDebate riskDebateState,
        String investmentPlan,
        String finalTradeDecision) {

    public record InvestmentDebate(String bullHistory, String bearHistory, String judgeDecision) {}

    public record RiskDebate(
            String aggressiveHistory, String conservativeHistory, String neutralHistory, String judgeDecision) {}
}
