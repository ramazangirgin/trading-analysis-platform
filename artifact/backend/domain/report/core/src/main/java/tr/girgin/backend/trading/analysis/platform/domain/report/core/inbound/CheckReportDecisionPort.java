package tr.girgin.backend.trading.analysis.platform.domain.report.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.report.core.model.Report;

public interface CheckReportDecisionPort {

    boolean hasDecision(Report report);
}
