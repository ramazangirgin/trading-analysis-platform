package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.service;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisError;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisException;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.RegisterExternalAnalysisPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisFilter;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSource;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.ExternalAnalysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.ExternalRegistration;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.ExternalRegistration.Outcome;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.persistence.AnalysisRepositoryPort;

// A ticker and date the platform ran itself is left alone: its report files are that run's output, not a new run.
@Service
class ExternalAnalysisService implements RegisterExternalAnalysisPort {

    private final AnalysisRepositoryPort analysisRepositoryPort;

    private final AnalysisTransitionService analysisTransitionService;
    private final AnalysisIdService analysisIdService;

    ExternalAnalysisService(
            AnalysisRepositoryPort analysisRepositoryPort,
            AnalysisTransitionService analysisTransitionService,
            AnalysisIdService analysisIdService) {
        this.analysisRepositoryPort = analysisRepositoryPort;
        this.analysisTransitionService = analysisTransitionService;
        this.analysisIdService = analysisIdService;
    }

    @Override
    public synchronized ExternalRegistration register(ExternalAnalysis external, @Nullable OwnerId owner) {
        if (external.origin() == ExternalAnalysis.Origin.REPORT_FILES) {
            Optional<Analysis> platformRun = platformRun(external);
            if (platformRun.isPresent()) {
                return new ExternalRegistration(platformRun.get(), Outcome.UNCHANGED);
            }
        }
        String ref = ref(external);
        Optional<Analysis> existing = analysisRepositoryPort.findByExternalRef(ref);
        if (existing.isEmpty()) {
            Analysis created =
                    analysisTransitionService.imported(analysisIdService.newId(), null, owner, external, ref);
            analysisRepositoryPort.insert(created);
            return new ExternalRegistration(created, Outcome.CREATED);
        }
        Analysis current = existing.get();
        OwnerId refreshedOwner = current.owner() != null ? current.owner() : owner;
        Analysis refreshed = analysisTransitionService.withVisibilityOf(
                analysisTransitionService.imported(current.id(), current.version(), refreshedOwner, external, ref),
                current);
        if (refreshed.equals(current)) {
            return new ExternalRegistration(current, Outcome.UNCHANGED);
        }
        try {
            return new ExternalRegistration(analysisRepositoryPort.update(refreshed), Outcome.UPDATED);
        } catch (OptimisticLockingFailureException _) {
            throw new AnalysisException(
                    AnalysisError.CONCURRENT_UPDATE,
                    "Analysis was changed concurrently: " + current.id().value(),
                    Map.of("id", current.id().value()));
        }
    }

    // Stable identity in the data dir, so a rescan finds the same record.
    private String ref(ExternalAnalysis external) {
        return switch (external.origin()) {
            case REPORT_FILES -> "report:" + external.ticker() + "/" + external.tradeDate();
            case RUN_HISTORY ->
                "run:"
                        + Objects.requireNonNull(external.run(), "A run history record has a run")
                                .id();
        };
    }

    private Optional<Analysis> platformRun(ExternalAnalysis external) {
        return analysisRepositoryPort
                .findAll(new AnalysisFilter(null, external.ticker(), null, Set.of(), null))
                .stream()
                .filter(a -> a.source() == AnalysisSource.PLATFORM)
                .filter(a -> a.spec().tradeDate().equals(external.tradeDate()))
                .findFirst();
    }
}
