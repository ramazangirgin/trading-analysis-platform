package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisError;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisException;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSpec;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisStatus;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunOutcome;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;

class AnalysisServiceQuotaTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-01T05:06:07Z"), ZoneOffset.UTC);
    private static final RunQuota ONE_PER_DAY = new RunQuota(1, 3, 10);

    private Fakes.Repository repository;
    private Fakes.Runner runner;
    private AnalysisService analysisService;

    @BeforeEach
    void setUp() {
        repository = new Fakes.Repository();
        runner = new Fakes.Runner();
        Fakes.EventStore eventStore = new Fakes.EventStore();
        analysisService =
                Fakes.analysisService(repository, runner, eventStore, Fakes.events(repository, eventStore), CLOCK, 2);
    }

    @Test
    void aRefusedStartInsertsAndQueuesNothing() {
        startWithin(Fakes.spec("NVDA"));

        assertQuotaExceeded(() -> startWithin(Fakes.spec("MU")));

        assertThat(repository.rows).hasSize(1);
        assertThat(runner.sinks).hasSize(1);
    }

    @Test
    void aRerunCountsLikeAStart() {
        Analysis first = startWithin(Fakes.spec("NVDA"));
        runner.sink(first.id()).onEvent(Fakes.finished(1, RunOutcome.COMPLETED, null));
        runner.sink(first.id()).onExit(0);

        assertQuotaExceeded(() -> analysisService.rerun(first.id(), Fakes.OWN, Optional.of(ONE_PER_DAY)));

        assertThat(repository.rows).hasSize(1);
    }

    @Test
    void anEmptyQuotaNeverRefuses() {
        for (String ticker : List.of("NVDA", "MU", "GOOG", "AMD")) {
            analysisService.start(Fakes.spec(ticker), Fakes.OWNER, Optional.empty());
        }

        assertThat(repository.rows).hasSize(4);
    }

    @Test
    void twoParallelStartsWithOneCreditLeftGiveOneRun() throws Exception {
        ExecutorService executorService = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Boolean>> results = Stream.of("NVDA", "MU")
                    .map(ticker -> executorService.submit(() -> {
                        go.await();
                        try {
                            startWithin(Fakes.spec(ticker));
                            return true;
                        } catch (AnalysisException _) {
                            return false;
                        }
                    }))
                    .toList();
            go.countDown();
            long started = 0;
            for (Future<Boolean> result : results) {
                started += result.get() ? 1 : 0;
            }

            assertThat(started).isEqualTo(1);
            assertThat(repository.rows).hasSize(1);
        } finally {
            executorService.shutdownNow();
        }
    }

    @Test
    void aRunThatFailedToStartGivesItsCreditBack() {
        runner.failOnStart = new IllegalStateException("python not found");
        assertThat(startWithin(Fakes.spec("NVDA")).status()).isEqualTo(AnalysisStatus.FAILED);
        runner.failOnStart = null;

        assertThat(startWithin(Fakes.spec("MU")).status()).isEqualTo(AnalysisStatus.RUNNING);
    }

    @Test
    void aStoppedRunWhoseRunnerExitsWithoutAReportIsStoppedAndCounts() {
        AnalysisId id = startWithin(Fakes.spec("NVDA")).id();
        analysisService.stop(id, Fakes.OWN);

        runner.sink(id).onExit(137);

        Analysis stopped = analysisService.get(id, Fakes.OWN);
        assertThat(stopped.status()).isEqualTo(AnalysisStatus.STOPPED);
        assertThat(stopped.errorCode()).isNull();
        assertQuotaExceeded(() -> startWithin(Fakes.spec("MU")));
    }

    @Test
    void aRunThatDiesWithoutAStopRequestStaysFree() {
        AnalysisId id = startWithin(Fakes.spec("NVDA")).id();

        runner.sink(id).onExit(137);

        assertThat(startWithin(Fakes.spec("MU")).status()).isEqualTo(AnalysisStatus.RUNNING);
    }

    private Analysis startWithin(AnalysisSpec spec) {
        return analysisService.start(spec, Fakes.OWNER, Optional.of(ONE_PER_DAY));
    }

    private void assertQuotaExceeded(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(
                        AnalysisException.class, e -> assertThat(e.error()).isEqualTo(AnalysisError.QUOTA_EXCEEDED));
    }
}
