package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.config.QuotaZoneProperties;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.RunEventListener;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisAccess;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisErrorCode;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisFilter;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSource;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSpec;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisStatus;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analyst;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AssetType;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.PartialAnalysisPage;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Rating;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunEvent;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunEventType;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunHandle;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunOutcome;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunStats;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.TestAnalyses;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Visibility;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.credentials.CredentialsPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.eventstore.EventStorePort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.persistence.AnalysisRepositoryPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.runner.RunEventSink;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.runner.RunnerPort;

// ClassFanOutComplexity: the doubles and builders of every service's tests live here.
@SuppressWarnings("checkstyle:ClassFanOutComplexity")
final class Fakes {

    static final OwnerId OWNER = new OwnerId("user-a");
    static final OwnerId OTHER = new OwnerId("user-b");
    static final AnalysisAccess OWN = new AnalysisAccess(OWNER, false, false);
    static final AnalysisAccess OWN_SHARER = new AnalysisAccess(OWNER, false, true);
    static final AnalysisAccess OTHERS = new AnalysisAccess(OTHER, false, false);
    static final AnalysisAccess EVERYONE = new AnalysisAccess(OTHER, true, false);
    static final AnalysisAccess EVERYONE_SHARER = new AnalysisAccess(OTHER, true, true);

    static final AnalysisFilter ALL = new AnalysisFilter(null, null, null, Set.of(), null);
    static final AnalysisTransitionService TRANSITIONS = new AnalysisTransitionService(new AnalysisSpecService());

    private Fakes() {}

    static AnalysisFilter filter(@Nullable AnalysisStatus status, @Nullable String ticker, @Nullable OwnerId owner) {
        return new AnalysisFilter(status, ticker, owner, Set.of(), null);
    }

    static AnalysisId newId() {
        return new AnalysisIdService().newId();
    }

    static Analysis queued(AnalysisSpec spec, @Nullable OwnerId owner, Instant now) {
        return TestAnalyses.queued(newId(), spec, owner, now);
    }

    static Analysis unownedPublicStopped(AnalysisSpec spec, Instant now) {
        Analysis analysis = TRANSITIONS.withVisibility(queued(spec, null, now), Visibility.PUBLIC, now);
        return TRANSITIONS.finished(analysis, AnalysisStatus.STOPPED, now, null, null);
    }

    static Analysis running(Analysis analysis, Instant now, String runnerRef) {
        return TRANSITIONS.running(analysis, now, runnerRef);
    }

    static Analysis ended(Analysis analysis, AnalysisStatus status, Instant now) {
        return TRANSITIONS.finished(analysis, status, now, null, null);
    }

    static Analysis withVisibility(Analysis analysis, Visibility visibility, Instant now) {
        return TRANSITIONS.withVisibility(analysis, visibility, now);
    }

    static <T> T untouched(Class<T> port) {
        return port.cast(java.lang.reflect.Proxy.newProxyInstance(
                port.getClassLoader(), new Class<?>[] {port}, (_, method, _) -> {
                    throw new AssertionError("Unexpected call of " + port.getSimpleName() + "." + method.getName());
                }));
    }

    static AnalysisEventService events(AnalysisRepositoryPort analysisRepositoryPort, EventStorePort eventStorePort) {
        AnalysisTransitionService analysisTransitionService = new AnalysisTransitionService(new AnalysisSpecService());
        return new AnalysisEventService(
                analysisRepositoryPort,
                eventStorePort,
                new AnalysisAccessService(),
                new AnalysisIdService(),
                analysisTransitionService);
    }

    @SuppressWarnings("checkstyle:ParameterNumber") // one argument per collaborator the tests vary
    static AnalysisService analysisService(
            AnalysisRepositoryPort analysisRepositoryPort,
            RunnerPort runnerPort,
            EventStorePort eventStorePort,
            AnalysisEventService analysisEventService,
            Clock clock,
            int maxConcurrentRuns) {
        AnalysisSpecService analysisSpecService = new AnalysisSpecService();
        return new AnalysisService(
                analysisRepositoryPort,
                runnerPort,
                new Credentials(),
                eventStorePort,
                analysisEventService,
                analysisSpecService,
                new AnalysisTransitionService(analysisSpecService),
                new AnalysisIdService(),
                new AnalysisAccessService(),
                new AnalysisQuotaService(analysisRepositoryPort, clock, new QuotaZoneProperties(ZoneOffset.UTC)),
                clock,
                maxConcurrentRuns);
    }

    static AnalysisSpec spec(String ticker) {
        return spec(ticker, LocalDate.of(2026, 9, 25));
    }

    static AnalysisSpec spec(String ticker, LocalDate tradeDate) {
        return new AnalysisSpec(
                ticker,
                tradeDate,
                AssetType.STOCK,
                List.of(Analyst.MARKET),
                "deepseek",
                "deepseek-v4-flash",
                "deepseek-v4-flash",
                1,
                1,
                "English",
                false);
    }

    static RunEvent event(long seq, RunEventType type) {
        return new RunEvent(seq, Instant.now(), type, null, null, null, null, Map.of());
    }

    static RunEvent stats(long seq, long llmCalls) {
        return new RunEvent(
                seq,
                Instant.now(),
                RunEventType.STATS,
                null,
                null,
                new RunStats(llmCalls, 1, 100, 50, null, Duration.ofSeconds(3)),
                null,
                Map.of());
    }

    static RunEvent decision(long seq, Rating rating) {
        return new RunEvent(
                seq,
                Instant.now(),
                RunEventType.DECISION,
                rating,
                null,
                null,
                null,
                Map.of("rating", rating.name(), "raw", "Rating: " + rating));
    }

    static RunEvent finished(long seq, RunOutcome outcome, @Nullable String error) {
        Map<String, Object> payload = new LinkedHashMap<>();
        if (error != null) {
            payload.put("error_type", "RuntimeError");
        }
        return new RunEvent(seq, Instant.now(), RunEventType.RUN_FINISHED, null, outcome, null, error, payload);
    }

    @SuppressWarnings("checkstyle:VisibilityModifier") // test double: tests read its state directly
    static final class Repository implements AnalysisRepositoryPort {

        final Map<AnalysisId, Analysis> rows = new ConcurrentHashMap<>();
        // Thrown by every write except insert when set, as a stale write would.
        @Nullable
        RuntimeException failOnWrite;

        int updates;

        Analysis row(AnalysisId id) {
            return Objects.requireNonNull(rows.get(id));
        }

        @Override
        public void insert(Analysis analysis) {
            rows.put(analysis.id(), analysis);
        }

        @Override
        public Analysis update(Analysis analysis) {
            if (failOnWrite != null) {
                throw failOnWrite;
            }
            updates++;
            rows.put(analysis.id(), analysis);
            return analysis;
        }

        @Override
        public Optional<Analysis> findByExternalRef(String externalRef) {
            return rows.values().stream()
                    .filter(a -> externalRef.equals(a.externalRef()))
                    .findFirst();
        }

        @Override
        public Optional<Analysis> findById(AnalysisId id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public List<Analysis> findAll(AnalysisFilter filter) {
            return rows.values().stream()
                    .filter(a -> filter.status() == null || a.status() == filter.status())
                    .filter(a -> filter.ticker() == null || a.spec().ticker().equals(filter.ticker()))
                    .filter(a -> filter.owner() == null || filter.owner().equals(a.owner()))
                    .filter(a -> filter.visibilities().isEmpty()
                            || filter.visibilities().contains(a.visibility()))
                    .filter(a -> filter.notOwner() == null || !filter.notOwner().equals(a.owner()))
                    .sorted(Comparator.comparing(Analysis::createdAt).reversed())
                    .toList();
        }

        @Override
        public PartialAnalysisPage findPage(AnalysisFilter filter, int page, int size) {
            List<Analysis> rest =
                    findAll(filter).stream().skip((long) page * size).toList();
            return new PartialAnalysisPage(rest.stream().limit(size).toList(), rest.size() > size);
        }

        @Override
        public List<Analysis> findWithoutOwner() {
            return rows.values().stream().filter(a -> a.owner() == null).toList();
        }

        @Override
        public List<Instant> findCreationTimes(
                OwnerId owner, AnalysisSource source, Set<AnalysisErrorCode> excludedErrorCodes, Instant from) {
            return rows.values().stream()
                    .filter(a -> owner.equals(a.owner()))
                    .filter(a -> a.source() == source)
                    .filter(a -> a.errorCode() == null || !excludedErrorCodes.contains(a.errorCode()))
                    .map(Analysis::createdAt)
                    .filter(createdAt -> !createdAt.isBefore(from))
                    .toList();
        }

        @Override
        public List<Analysis> findByStatusIn(Collection<AnalysisStatus> statuses) {
            return rows.values().stream()
                    .filter(a -> statuses.contains(a.status()))
                    .toList();
        }
    }

    @SuppressWarnings("checkstyle:VisibilityModifier") // test double: tests read and set its state directly
    static final class Runner implements RunnerPort {

        final Map<AnalysisId, RunEventSink> sinks = new LinkedHashMap<>();
        final List<RunHandle> stopped = new ArrayList<>();
        // Runner refs whose runs are still going; reattach() finds only these.
        final Set<String> alive = new HashSet<>();
        final Map<AnalysisId, Long> reattachedAfter = new LinkedHashMap<>();

        @Nullable
        Map<String, String> lastEnvironment;

        @Nullable
        RuntimeException failOnStart;

        @Override
        public RunHandle start(AnalysisId id, AnalysisSpec spec, Map<String, String> environment, RunEventSink sink) {
            if (failOnStart != null) {
                throw failOnStart;
            }
            sinks.put(id, sink);
            lastEnvironment = environment;
            return new RunHandle("pid-" + id.value());
        }

        @Override
        public void stop(RunHandle handle) {
            stopped.add(handle);
        }

        @Override
        public boolean reattach(AnalysisId id, RunHandle handle, long afterSeq, RunEventSink sink) {
            if (!alive.contains(handle.ref())) {
                return false;
            }
            sinks.put(id, sink);
            reattachedAfter.put(id, afterSeq);
            return true;
        }

        RunEventSink sink(AnalysisId id) {
            return Objects.requireNonNull(sinks.get(id));
        }
    }

    @SuppressWarnings("checkstyle:VisibilityModifier") // test double: tests read its state directly
    static final class EventStore implements EventStorePort {

        final Map<AnalysisId, List<RunEvent>> events = new ConcurrentHashMap<>();

        @Override
        public List<RunEvent> read(AnalysisId id, long afterSeq) {
            return events.getOrDefault(id, List.of()).stream()
                    .filter(e -> e.seq() > afterSeq)
                    .toList();
        }

        @Override
        public void append(AnalysisId id, RunEvent event) {
            events.computeIfAbsent(id, _ -> new ArrayList<>()).add(event);
        }
    }

    static final class Credentials implements CredentialsPort {

        @Override
        public Map<String, String> environment() {
            return Map.of("DEEPSEEK_API_KEY", "sk-test");
        }
    }

    @SuppressWarnings("checkstyle:VisibilityModifier") // test double: tests read its state directly
    static class RecordingListener implements RunEventListener {

        final List<Long> seqs = new ArrayList<>();
        boolean completed;

        @Override
        public void onEvent(RunEvent event) {
            seqs.add(event.seq());
        }

        @Override
        public void onComplete() {
            completed = true;
        }
    }
}
