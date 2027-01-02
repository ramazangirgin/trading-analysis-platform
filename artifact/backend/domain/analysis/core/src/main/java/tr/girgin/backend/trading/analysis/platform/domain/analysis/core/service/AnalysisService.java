package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisError;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisException;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.AssignUnownedAnalysesPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.GetAnalysisPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.RerunAnalysisPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.StartAnalysisPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.StopAnalysisPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisAccess;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisErrorCode;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSpec;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisStatus;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunEvent;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunEventType;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunHandle;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunOutcome;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.credentials.CredentialsPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.eventstore.EventStorePort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.persistence.AnalysisRepositoryPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.runner.RunEventSink;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.runner.RunnerPort;

// At most one active run per ticker and trade date: they would write the same report and cache files.
// ClassFanOutComplexity: the lifecycle's collaborators are the services that hold the rules and the ports.
@SuppressWarnings("checkstyle:ClassFanOutComplexity")
@Service
class AnalysisService
        implements StartAnalysisPort,
                StopAnalysisPort,
                RerunAnalysisPort,
                GetAnalysisPort,
                AssignUnownedAnalysesPort,
                SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(AnalysisService.class);

    private final AnalysisRepositoryPort analysisRepositoryPort;
    private final RunnerPort runnerPort;
    private final CredentialsPort credentialsPort;
    private final EventStorePort eventStorePort;
    private final AnalysisEventService analysisEventService;
    private final AnalysisSpecService analysisSpecService;
    private final AnalysisTransitionService analysisTransitionService;
    private final AnalysisIdService analysisIdService;
    private final AnalysisAccessService analysisAccessService;
    private final AnalysisQuotaService analysisQuotaService;
    private final Clock clock;
    private final int maxConcurrentRuns;

    private final Object lock = new Object();
    // Guarded by lock. "active" = queued or running, keyed for the ticker/date check.
    private final Deque<AnalysisId> queue = new ArrayDeque<>();
    private final Map<AnalysisId, RunHandle> running = new HashMap<>();
    private final Map<AnalysisId, AnalysisSpec> active = new LinkedHashMap<>();
    // Guarded by lock. A killed runner reports no end, and a stopped run must still count against the quota.
    private final Set<AnalysisId> stopRequested = new HashSet<>();

    @SuppressWarnings("checkstyle:ParameterNumber") // constructor injection of the collaborators above
    AnalysisService(
            AnalysisRepositoryPort analysisRepositoryPort,
            RunnerPort runnerPort,
            CredentialsPort credentialsPort,
            EventStorePort eventStorePort,
            AnalysisEventService analysisEventService,
            AnalysisSpecService analysisSpecService,
            AnalysisTransitionService analysisTransitionService,
            AnalysisIdService analysisIdService,
            AnalysisAccessService analysisAccessService,
            AnalysisQuotaService analysisQuotaService,
            Clock clock,
            @Value("${platform.analysis.max-concurrent-runs:2}") int maxConcurrentRuns) {
        if (maxConcurrentRuns < 1) {
            throw new IllegalArgumentException("platform.analysis.max-concurrent-runs must be at least 1");
        }
        this.analysisRepositoryPort = analysisRepositoryPort;
        this.runnerPort = runnerPort;
        this.credentialsPort = credentialsPort;
        this.eventStorePort = eventStorePort;
        this.analysisEventService = analysisEventService;
        this.analysisSpecService = analysisSpecService;
        this.analysisTransitionService = analysisTransitionService;
        this.analysisIdService = analysisIdService;
        this.analysisAccessService = analysisAccessService;
        this.analysisQuotaService = analysisQuotaService;
        this.clock = clock;
        this.maxConcurrentRuns = maxConcurrentRuns;
    }

    // Picks up what a previous platform process left active: a run whose runner is still going is
    // followed again, one that ended meanwhile gets its real outcome from its events, and queued
    // runs go back in the queue, in the order they were asked for.
    @Override
    public void afterSingletonsInstantiated() {
        List<Analysis> orphans =
                analysisRepositoryPort.findByStatusIn(Set.of(AnalysisStatus.QUEUED, AnalysisStatus.RUNNING)).stream()
                        .sorted(Comparator.comparing(Analysis::createdAt))
                        .toList();
        synchronized (lock) {
            orphans.stream().filter(a -> a.status() == AnalysisStatus.RUNNING).forEach(this::reconcile);
            orphans.stream().filter(a -> a.status() == AnalysisStatus.QUEUED).forEach(queued -> {
                log.info(
                        "Queueing {} again after a platform restart",
                        queued.id().value());
                queue.addLast(queued.id());
                active.put(queued.id(), queued.spec());
            });
            dispatch();
        }
    }

    // Caller holds the lock.
    private void reconcile(Analysis orphan) {
        AnalysisId id = orphan.id();
        Sink sink = new Sink(id);
        // Catch up on what the runner wrote while no platform was reading it.
        List<RunEvent> missed = eventStorePort.read(id, 0);
        missed.forEach(sink::onEvent);
        if (sink.finishedReported) {
            log.info("{} ended while the platform was down: {}", id.value(), get(id).status());
            return;
        }
        long lastSeq = missed.stream().mapToLong(RunEvent::seq).max().orElse(0);
        RunHandle handle = orphan.runnerRef() == null ? null : new RunHandle(orphan.runnerRef());
        if (handle != null && runnerPort.reattach(id, handle, lastSeq, sink)) {
            running.put(id, handle);
            active.put(id, orphan.spec());
            log.info("Following {} again ({}) after a platform restart", id.value(), handle.ref());
            return;
        }
        log.warn("Marking {} as failed: its runner is gone after a platform restart", id.value());
        end(
                get(id),
                RunOutcome.FAILED,
                AnalysisErrorCode.PLATFORM_RESTARTED,
                "The platform restarted while this run was running, and the runner did not survive");
    }

    @Override
    public Analysis start(AnalysisSpec requested, OwnerId owner, Optional<RunQuota> quota) {
        AnalysisSpec spec = analysisSpecService.normalized(requested);
        analysisSpecService.validate(spec, LocalDate.now(clock));
        Analysis analysis = analysisTransitionService.queued(analysisIdService.newId(), spec, owner, clock.instant());
        synchronized (lock) {
            ensureNotActive(spec);
            quota.ifPresent(limits -> analysisQuotaService.check(owner, limits, analysis.createdAt()));
            analysisRepositoryPort.insert(analysis);
            queue.addLast(analysis.id());
            active.put(analysis.id(), spec);
            log.info("Queued {} for {} on {}", analysis.id().value(), spec.ticker(), spec.tradeDate());
            dispatch();
        }
        return get(analysis.id());
    }

    @Override
    public Analysis rerun(AnalysisId id, AnalysisAccess access, Optional<RunQuota> quota) {
        return start(getManaged(id, access).spec(), access.user(), quota);
    }

    @Override
    public Analysis stop(AnalysisId id, AnalysisAccess access) {
        Analysis analysis = getManaged(id, access);
        RunHandle handle;
        synchronized (lock) {
            if (queue.remove(id)) {
                active.remove(id);
                end(analysis, RunOutcome.STOPPED, null, null);
                return get(id);
            }
            handle = running.get(id);
            if (handle != null) {
                stopRequested.add(id);
            }
        }
        if (handle == null) {
            throw new AnalysisException(
                    AnalysisError.NOT_RUNNING,
                    "Analysis is not running: " + id.value(),
                    Map.of("id", id.value(), "status", analysis.status().name()));
        }
        log.info("Stopping {}", id.value());
        runnerPort.stop(handle);
        return get(id);
    }

    @Override
    public Analysis get(AnalysisId id, AnalysisAccess access) {
        analysisIdService.requireValid(id);
        Analysis analysis = get(id);
        if (!analysisAccessService.canSee(analysis, access)) {
            throw notFound(id);
        }
        return analysis;
    }

    private Analysis get(AnalysisId id) {
        return analysisRepositoryPort.findById(id).orElseThrow(() -> notFound(id));
    }

    private Analysis getManaged(AnalysisId id, AnalysisAccess access) {
        analysisIdService.requireValid(id);
        Analysis analysis = get(id);
        if (!analysisAccessService.canManage(analysis, access)) {
            throw notFound(id);
        }
        return analysis;
    }

    @Override
    public int assignUnowned(OwnerId owner) {
        List<Analysis> unowned = analysisRepositoryPort.findWithoutOwner();
        unowned.forEach(analysis -> update(analysisTransitionService.ownedBy(analysis, owner)));
        return unowned.size();
    }

    private AnalysisException notFound(AnalysisId id) {
        return new AnalysisException(
                AnalysisError.NOT_FOUND, "Analysis not found: " + id.value(), Map.of("id", id.value()));
    }

    private void ensureNotActive(AnalysisSpec spec) {
        active.entrySet().stream()
                .filter(e -> e.getValue().ticker().equals(spec.ticker())
                        && e.getValue().tradeDate().equals(spec.tradeDate()))
                .findFirst()
                .ifPresent(e -> {
                    throw new AnalysisException(
                            AnalysisError.ALREADY_RUNNING,
                            "An analysis for " + spec.ticker() + " on " + spec.tradeDate() + " is already active",
                            Map.of(
                                    "id",
                                    e.getKey().value(),
                                    "ticker",
                                    spec.ticker(),
                                    "tradeDate",
                                    spec.tradeDate().toString()));
                });
    }

    private void update(Analysis analysis) {
        try {
            analysisRepositoryPort.update(analysis);
        } catch (OptimisticLockingFailureException _) {
            throw new AnalysisException(
                    AnalysisError.CONCURRENT_UPDATE,
                    "Analysis was changed concurrently: " + analysis.id().value(),
                    Map.of("id", analysis.id().value()));
        }
    }

    // Caller holds the lock.
    @SuppressWarnings("checkstyle:IllegalCatch") // any start failure fails the run, not the queue
    private void dispatch() {
        while (running.size() < maxConcurrentRuns && !queue.isEmpty()) {
            AnalysisId id = queue.pollFirst();
            Analysis analysis = get(id);
            try {
                RunHandle handle = runnerPort.start(id, analysis.spec(), credentialsPort.environment(), new Sink(id));
                running.put(id, handle);
                update(analysisTransitionService.running(analysis, clock.instant(), handle.ref()));
                log.info("Started {} ({})", id.value(), handle.ref());
            } catch (RuntimeException e) {
                log.error("Could not start {}", id.value(), e);
                active.remove(id);
                end(analysis, RunOutcome.FAILED, AnalysisErrorCode.RUNNER_START_FAILED, e.getMessage());
            }
        }
    }

    // For a run the runner did not report on (stopped while queued, failed to start, died): the
    // RUN_FINISHED event is appended too, so replaying clients see the end.
    private void end(
            Analysis analysis, RunOutcome outcome, @Nullable AnalysisErrorCode errorCode, @Nullable String message) {
        update(analysisTransitionService.finished(
                analysis, analysisTransitionService.toStatus(outcome), clock.instant(), errorCode, message));
        long seq = eventStorePort.read(analysis.id(), 0).stream()
                        .mapToLong(RunEvent::seq)
                        .max()
                        .orElse(0)
                + 1;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put(
                "status",
                switch (outcome) {
                    case COMPLETED -> "completed";
                    case STOPPED -> "stopped";
                    case FAILED -> "error";
                });
        if (errorCode != null) {
            payload.put("error_code", errorCode.name().toLowerCase(Locale.ROOT));
            payload.put("error", message);
        }
        RunEvent event =
                new RunEvent(seq, clock.instant(), RunEventType.RUN_FINISHED, null, outcome, null, message, payload);
        eventStorePort.append(analysis.id(), event);
        analysisEventService.publish(analysis.id(), event);
    }

    // Called from the runner's thread.
    private final class Sink implements RunEventSink {

        private final AnalysisId id;
        private volatile boolean finishedReported;

        Sink(AnalysisId id) {
            this.id = id;
        }

        @Override
        public void onEvent(RunEvent event) {
            synchronized (lock) {
                Analysis analysis = get(id);
                Analysis updated = switch (event.type()) {
                    case STATS ->
                        event.stats() == null ? analysis : analysisTransitionService.withStats(analysis, event.stats());
                    case DECISION ->
                        analysisTransitionService.withDecision(analysis, event.rating(), (@Nullable String)
                                event.payload().get("raw"));
                    case RUN_FINISHED -> {
                        finishedReported = true;
                        RunOutcome outcome = event.outcome() == null ? RunOutcome.FAILED : event.outcome();
                        if (outcome != RunOutcome.FAILED) {
                            yield analysisTransitionService.finished(
                                    analysis,
                                    analysisTransitionService.toStatus(outcome),
                                    event.timestamp(),
                                    null,
                                    null);
                        }
                        Object type = event.payload().get("error_type");
                        String message = type == null ? event.error() : type + ": " + event.error();
                        yield analysisTransitionService.finished(
                                analysis,
                                AnalysisStatus.FAILED,
                                event.timestamp(),
                                AnalysisErrorCode.RUNNER_ERROR,
                                message);
                    }
                    default -> analysis;
                };
                if (updated != analysis) {
                    update(updated);
                }
            }
            analysisEventService.publish(id, event);
        }

        @Override
        public void onExit(int exitCode) {
            synchronized (lock) {
                running.remove(id);
                active.remove(id);
                boolean stopAsked = stopRequested.remove(id);
                if (!finishedReported && stopAsked) {
                    log.info("{} exited with code {} after it was asked to stop", id.value(), exitCode);
                    end(get(id), RunOutcome.STOPPED, null, null);
                } else if (!finishedReported) {
                    log.warn("{} exited with code {} without reporting an end", id.value(), exitCode);
                    end(
                            get(id),
                            RunOutcome.FAILED,
                            AnalysisErrorCode.RUNNER_DIED,
                            "Runner exited with code " + exitCode);
                } else {
                    log.info("{} exited with code {}", id.value(), exitCode);
                }
                dispatch();
            }
        }
    }
}
