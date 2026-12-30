package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

import java.time.Instant;

public record QuotaWindowUsage(QuotaWindow window, long used, int limit, Instant resetsAt) {}
