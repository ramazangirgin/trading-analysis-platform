package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

public enum RunEventType {
    RUN_STARTED,
    AGENT_STATUS,
    MESSAGE,
    TOOL_CALL,
    TOOL_RESULT,
    REPORT_SECTION,
    DEBATE,
    STATS,
    LOG,
    DECISION,
    RUN_FINISHED
}
