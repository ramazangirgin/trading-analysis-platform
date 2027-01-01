package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.config.QuotaZoneProperties;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisError;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisException;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisErrorCode;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSource;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisStatus;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.QuotaWindow;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.QuotaWindowUsage;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;

class AnalysisQuotaServiceTest {

    // A Wednesday; its week began on Monday 2026-12-28.
    private static final Instant WEDNESDAY = Instant.parse("2026-12-30T12:00:00Z");
    private static final RunQuota DEFAULTS = new RunQuota(1, 3, 10);

    private final Fakes.Repository repository = new Fakes.Repository();

    private AnalysisQuotaService service(String zone) {
        return new AnalysisQuotaService(
                repository, Clock.fixed(WEDNESDAY, ZoneOffset.UTC), new QuotaZoneProperties(ZoneId.of(zone)));
    }

    private AnalysisQuotaService service() {
        return service("UTC");
    }

    private void run(String createdAt) {
        run(Fakes.OWNER, createdAt, null, null);
    }

    private void run(
            OwnerId owner, String createdAt, @Nullable AnalysisStatus status, @Nullable AnalysisErrorCode errorCode) {
        Instant at = Instant.parse(createdAt);
        Analysis queued = Fakes.queued(Fakes.spec("NVDA"), owner, at);
        repository.insert(
                status == null
                        ? queued
                        : Fakes.TRANSITIONS.finished(queued, status, at.plusSeconds(60), errorCode, null));
    }

    private AnalysisException refusal(AnalysisQuotaService analysisQuotaService, RunQuota quota, Instant now) {
        return (AnalysisException) catchThrowable(() -> analysisQuotaService.check(Fakes.OWNER, quota, now));
    }

    @Test
    void secondRunOfADayIsRefusedUntilMidnight() {
        run("2026-12-30T01:00:00Z");

        AnalysisException refused = refusal(service(), DEFAULTS, WEDNESDAY);

        assertThat(refused.error()).isEqualTo(AnalysisError.QUOTA_EXCEEDED);
        assertThat(refused.params())
                .containsEntry("window", "DAY")
                .containsEntry("limit", 1)
                .containsEntry("used", 1L)
                .containsEntry("resetsAt", "2026-12-31T00:00:00Z");
        assertThatCode(() -> service().check(Fakes.OWNER, DEFAULTS, Instant.parse("2026-12-31T00:00:00Z")))
                .doesNotThrowAnyException();
    }

    @Test
    void fourthRunOfAWeekIsRefusedUntilMonday() {
        run("2026-12-28T09:00:00Z");
        run("2026-12-29T09:00:00Z");
        run("2026-12-29T10:00:00Z");

        AnalysisException refused = refusal(service(), DEFAULTS, WEDNESDAY);

        assertThat(refused.params())
                .containsEntry("window", "WEEK")
                .containsEntry("used", 3L)
                .containsEntry("resetsAt", "2027-01-04T00:00:00Z");
        assertThatCode(() -> service().check(Fakes.OWNER, DEFAULTS, Instant.parse("2027-01-04T00:00:00Z")))
                .doesNotThrowAnyException();
    }

    @Test
    void eleventhRunOfAMonthIsRefusedUntilTheFirst() {
        for (int day = 1; day <= 10; day++) {
            run("2026-12-%02dT09:00:00Z".formatted(day));
        }

        AnalysisException refused = refusal(service(), DEFAULTS, WEDNESDAY);

        assertThat(refused.params())
                .containsEntry("window", "MONTH")
                .containsEntry("used", 10L)
                .containsEntry("resetsAt", "2027-01-01T00:00:00Z");
        assertThatCode(() -> service().check(Fakes.OWNER, DEFAULTS, Instant.parse("2027-01-01T00:00:00Z")))
                .doesNotThrowAnyException();
    }

    @Test
    void weekThatBeganInThePreviousMonthCountsItsRunsThere() {
        Instant wednesday = Instant.parse("2026-09-02T12:00:00Z");
        run("2026-08-31T09:00:00Z");
        run("2026-08-31T10:00:00Z");
        run("2026-09-01T09:00:00Z");

        List<QuotaWindowUsage> usage = new AnalysisQuotaService(
                        repository, Clock.fixed(wednesday, ZoneOffset.UTC), new QuotaZoneProperties(ZoneOffset.UTC))
                .usage(Fakes.OWNER, DEFAULTS);

        assertThat(usage)
                .extracting(QuotaWindowUsage::window, QuotaWindowUsage::used)
                .containsExactly(tuple(QuotaWindow.DAY, 0L), tuple(QuotaWindow.WEEK, 3L), tuple(QuotaWindow.MONTH, 1L));
        assertThat(usage.get(1).resetsAt()).isEqualTo(Instant.parse("2026-09-07T00:00:00Z"));
        assertThat(usage.get(2).resetsAt()).isEqualTo(Instant.parse("2026-10-01T00:00:00Z"));
    }

    @Test
    void windowsFollowTheConfiguredZone() {
        run("2026-12-30T20:30:00Z");
        Instant afterLocalMidnight = Instant.parse("2026-12-30T21:30:00Z");

        assertThat(refusal(service("UTC"), DEFAULTS, afterLocalMidnight)).isNotNull();
        assertThat(refusal(service("Europe/Istanbul"), DEFAULTS, afterLocalMidnight))
                .isNull();
        assertThat(refusal(service("Europe/Istanbul"), DEFAULTS, Instant.parse("2026-12-30T20:45:00Z"))
                        .params())
                .containsEntry("resetsAt", "2026-12-30T21:00:00Z");
    }

    @Test
    void aDayWithAClockChangeIsTwentyThreeHoursLong() {
        run("2026-03-28T22:30:00Z");
        run("2026-03-28T23:30:00Z");
        Instant sunday = Instant.parse("2026-03-29T10:00:00Z");

        List<QuotaWindowUsage> usage = new AnalysisQuotaService(
                        repository,
                        Clock.fixed(sunday, ZoneOffset.UTC),
                        new QuotaZoneProperties(ZoneId.of("Europe/Berlin")))
                .usage(Fakes.OWNER, DEFAULTS);

        assertThat(usage.get(0).used()).isEqualTo(1);
        assertThat(usage.get(0).resetsAt()).isEqualTo(Instant.parse("2026-03-29T22:00:00Z"));
        assertThat(usage.get(1).used()).isEqualTo(2);
        assertThat(usage.get(1).resetsAt()).isEqualTo(Instant.parse("2026-03-29T22:00:00Z"));
    }

    @ParameterizedTest
    @EnumSource(
            value = AnalysisErrorCode.class,
            names = {"RUNNER_ERROR", "INCOMPLETE_REPORT"})
    void failedRunsThatTheUserMayHaveCausedCount(AnalysisErrorCode errorCode) {
        run(Fakes.OWNER, "2026-12-30T01:00:00Z", AnalysisStatus.FAILED, errorCode);

        assertThat(service().usage(Fakes.OWNER, DEFAULTS).get(0).used()).isEqualTo(1);
    }

    @Test
    void stoppedRunCounts() {
        run(Fakes.OWNER, "2026-12-30T01:00:00Z", AnalysisStatus.STOPPED, null);

        assertThat(service().usage(Fakes.OWNER, DEFAULTS).get(0).used()).isEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource(
            value = AnalysisErrorCode.class,
            names = {"RUNNER_DIED", "RUNNER_START_FAILED", "PLATFORM_RESTARTED"})
    void platformFailuresAreFree(AnalysisErrorCode errorCode) {
        run(Fakes.OWNER, "2026-12-30T01:00:00Z", AnalysisStatus.FAILED, errorCode);

        assertThatCode(() -> service().check(Fakes.OWNER, DEFAULTS, WEDNESDAY)).doesNotThrowAnyException();
    }

    @Test
    void importsAndOtherUsersRunsDoNotCount() {
        Analysis queued = Fakes.queued(Fakes.spec("NVDA"), Fakes.OWNER, Instant.parse("2026-12-30T01:00:00Z"));
        repository.insert(new Analysis(
                queued.id(),
                queued.spec(),
                AnalysisStatus.COMPLETED,
                AnalysisSource.EXTERNAL,
                null,
                null,
                queued.stats(),
                queued.createdAt(),
                null,
                null,
                null,
                null,
                "ref",
                null,
                Fakes.OWNER,
                queued.visibility(),
                null,
                null));
        run(Fakes.OTHER, "2026-12-30T02:00:00Z", null, null);

        assertThatCode(() -> service().check(Fakes.OWNER, DEFAULTS, WEDNESDAY)).doesNotThrowAnyException();
    }

    @Test
    void whenSeveralWindowsAreFullTheOneThatResetsLastIsNamed() {
        run("2026-12-30T01:00:00Z");

        assertThat(refusal(service(), new RunQuota(1, 1, 10), WEDNESDAY).params())
                .containsEntry("window", "WEEK")
                .containsEntry("resetsAt", "2027-01-04T00:00:00Z");
        assertThat(refusal(service(), new RunQuota(1, 1, 1), WEDNESDAY).params())
                .containsEntry("window", "WEEK");

        Instant midMonth = Instant.parse("2026-12-16T12:00:00Z");
        run("2026-12-16T01:00:00Z");
        assertThat(refusal(service(), new RunQuota(1, 1, 1), midMonth).params())
                .containsEntry("window", "MONTH")
                .containsEntry("resetsAt", "2027-01-01T00:00:00Z");
    }

    @Test
    void aLimitOfZeroRefusesWithoutRunsAndIsNamedBeforeOtherFullWindows() {
        assertThat(refusal(service(), new RunQuota(0, 5, 10), WEDNESDAY).params())
                .containsEntry("window", "DAY")
                .containsEntry("limit", 0)
                .containsEntry("used", 0L);

        run("2026-12-30T01:00:00Z");

        assertThat(refusal(service(), new RunQuota(1, 1, 0), WEDNESDAY).params())
                .containsEntry("window", "MONTH")
                .containsEntry("limit", 0);
    }

    @Test
    void usageIsReportedForTheThreeWindowsInOrder() {
        assertThat(service().usage(Fakes.OWNER, DEFAULTS))
                .extracting(QuotaWindowUsage::window, QuotaWindowUsage::limit)
                .containsExactly(tuple(QuotaWindow.DAY, 1), tuple(QuotaWindow.WEEK, 3), tuple(QuotaWindow.MONTH, 10));
    }
}
