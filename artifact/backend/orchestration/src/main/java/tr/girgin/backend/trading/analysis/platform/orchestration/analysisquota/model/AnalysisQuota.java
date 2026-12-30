package tr.girgin.backend.trading.analysis.platform.orchestration.analysisquota.model;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.QuotaWindowUsage;

public record AnalysisQuota(boolean unlimited, List<QuotaWindowUsage> windows) {}
