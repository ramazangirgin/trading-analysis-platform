package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

// Why a run failed. The API and the events use the lower-case names, which the frontend translates.
public enum AnalysisErrorCode {
    RUNNER_ERROR,
    RUNNER_DIED,
    RUNNER_START_FAILED,
    PLATFORM_RESTARTED,
    INCOMPLETE_REPORT
}
