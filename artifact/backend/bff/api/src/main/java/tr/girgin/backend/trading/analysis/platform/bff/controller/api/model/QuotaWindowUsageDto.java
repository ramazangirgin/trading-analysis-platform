package tr.girgin.backend.trading.analysis.platform.bff.controller.api.model;

import java.time.Instant;

public record QuotaWindowUsageDto(QuotaWindowEnumDto window, long used, int limit, Instant resetsAt) {}
