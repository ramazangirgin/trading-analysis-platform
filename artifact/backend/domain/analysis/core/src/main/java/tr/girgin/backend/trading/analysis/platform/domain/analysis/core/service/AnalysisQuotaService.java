package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.chrono.ChronoZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.config.QuotaZoneProperties;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisError;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisException;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.GetAnalysisQuotaPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisErrorCode;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSource;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.QuotaWindow;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.QuotaWindowUsage;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.persistence.AnalysisRepositoryPort;

// A run counts from the moment it is created, whatever its end, except a failure of the platform itself.
@Service
@EnableConfigurationProperties(QuotaZoneProperties.class)
class AnalysisQuotaService implements GetAnalysisQuotaPort {

    private static final Set<AnalysisErrorCode> FREE_ERROR_CODES = Set.of(
            AnalysisErrorCode.RUNNER_DIED, AnalysisErrorCode.RUNNER_START_FAILED, AnalysisErrorCode.PLATFORM_RESTARTED);

    private final AnalysisRepositoryPort analysisRepositoryPort;
    private final Clock clock;
    private final ZoneId zone;

    AnalysisQuotaService(
            AnalysisRepositoryPort analysisRepositoryPort, Clock clock, QuotaZoneProperties quotaZoneProperties) {
        this.analysisRepositoryPort = analysisRepositoryPort;
        this.clock = clock;
        this.zone = quotaZoneProperties.zone();
    }

    @Override
    public List<QuotaWindowUsage> usage(OwnerId owner, RunQuota quota) {
        return usageAt(owner, quota, clock.instant());
    }

    void check(OwnerId owner, RunQuota quota, Instant now) {
        List<QuotaWindowUsage> full = usageAt(owner, quota, now).stream()
                .filter(window -> window.used() >= window.limit())
                .toList();
        if (full.isEmpty()) {
            return;
        }
        QuotaWindowUsage blocking = full.stream()
                .filter(window -> window.limit() == 0)
                .findFirst()
                .orElseGet(() -> full.stream()
                        .max(Comparator.comparing(QuotaWindowUsage::resetsAt))
                        .orElseThrow());
        throw new AnalysisException(
                AnalysisError.QUOTA_EXCEEDED,
                "The " + blocking.window().name().toLowerCase(Locale.ROOT) + " limit of " + blocking.limit()
                        + " analyses is used up",
                Map.of(
                        "window", blocking.window().name(),
                        "limit", blocking.limit(),
                        "used", blocking.used(),
                        "resetsAt", blocking.resetsAt().toString()));
    }

    private List<QuotaWindowUsage> usageAt(OwnerId owner, RunQuota quota, Instant now) {
        LocalDate today = LocalDate.ofInstant(now, zone);
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate monthStart = today.withDayOfMonth(1);
        Instant dayFrom = start(today);
        Instant weekFrom = start(weekStart);
        Instant monthFrom = start(monthStart);
        List<Instant> created = analysisRepositoryPort.findCreationTimes(
                owner, AnalysisSource.PLATFORM, FREE_ERROR_CODES, weekFrom.isBefore(monthFrom) ? weekFrom : monthFrom);
        return List.of(
                new QuotaWindowUsage(QuotaWindow.DAY, count(created, dayFrom), quota.day(), start(today.plusDays(1))),
                new QuotaWindowUsage(
                        QuotaWindow.WEEK, count(created, weekFrom), quota.week(), start(weekStart.plusWeeks(1))),
                new QuotaWindowUsage(
                        QuotaWindow.MONTH, count(created, monthFrom), quota.month(), start(monthStart.plusMonths(1))));
    }

    // Typed as the interface: PersistenceArchitectureTest rules ZonedDateTime out of production code.
    private Instant start(LocalDate date) {
        ChronoZonedDateTime<?> midnight = date.atStartOfDay(zone);
        return midnight.toInstant();
    }

    private long count(List<Instant> created, Instant from) {
        return created.stream().filter(at -> !at.isBefore(from)).count();
    }
}
