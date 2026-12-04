package tr.girgin.backend.trading.analysis.platform.domain.report.core.model;

public enum ReportSource {
    // logs/<T>/<D>/reports/**.md, written by the CLI and ta-runner
    REPORT_TREE,
    // logs/<T>/TradingAgentsStrategy_logs/full_states_log_<D>.json
    FULL_STATE,
    // logs/<T>/<D>/reports/run.json, written by third-party UIs
    GUI_RUN,
    // <data-dir>/reports/<T>_deep_<D>.md, a deep-analysis skill's write-up of a run
    DEEP_REPORT
}
