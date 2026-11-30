package tr.girgin.backend.trading.analysis.platform.orchestration.analysisdefaults.inbound;

import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.inbound.GetCatalogPort;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.model.Catalog;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.model.ModelDefaults;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.model.ModelOption;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.model.Provider;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.exception.SettingsError;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.exception.SettingsException;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.AnalysisDefaults;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.outbound.persistence.AnalysisDefaultsRepositoryPort;

@Service
public class ManageAnalysisDefaultsUseCase {

    private static final int MIN_ROUNDS = 1;
    private static final int MAX_ROUNDS = 10;

    private final AnalysisDefaultsRepositoryPort analysisDefaultsRepositoryPort;
    private final GetCatalogPort getCatalogPort;

    public ManageAnalysisDefaultsUseCase(
            AnalysisDefaultsRepositoryPort analysisDefaultsRepositoryPort, GetCatalogPort getCatalogPort) {
        this.analysisDefaultsRepositoryPort = analysisDefaultsRepositoryPort;
        this.getCatalogPort = getCatalogPort;
    }

    // Nothing stored: the catalog's defaults, one round each, null version.
    public AnalysisDefaults get() {
        return analysisDefaultsRepositoryPort.find().orElseGet(this::fromCatalog);
    }

    // A null expectedVersion means nothing was stored when the client read.
    public AnalysisDefaults update(AnalysisDefaults defaults, Long expectedVersion) {
        validate(defaults, getCatalogPort.getCatalog());
        try {
            return analysisDefaultsRepositoryPort.save(new AnalysisDefaults(
                    defaults.llmProvider(),
                    defaults.deepThinkLlm(),
                    defaults.quickThinkLlm(),
                    defaults.maxDebateRounds(),
                    defaults.maxRiskDiscussRounds(),
                    expectedVersion));
        } catch (OptimisticLockingFailureException | DataIntegrityViolationException _) {
            throw new SettingsException(
                    SettingsError.CONCURRENT_UPDATE,
                    "Analysis defaults were changed concurrently",
                    expectedVersion == null ? Map.of() : Map.of("version", expectedVersion.toString()));
        }
    }

    private AnalysisDefaults fromCatalog() {
        ModelDefaults defaults = getCatalogPort.getCatalog().defaults();
        return new AnalysisDefaults(
                defaults.llmProvider(), defaults.deepThinkLlm(), defaults.quickThinkLlm(), 1, 1, null);
    }

    private void validate(AnalysisDefaults defaults, Catalog offered) {
        Provider provider = offered.providers().stream()
                .filter(p -> p.id().equals(defaults.llmProvider()))
                .findFirst()
                .orElseThrow(() -> invalid("llmProvider", "Unknown provider: " + defaults.llmProvider()));
        requireListed(provider.deepModels(), defaults.deepThinkLlm(), "deepThinkLlm");
        requireListed(provider.quickModels(), defaults.quickThinkLlm(), "quickThinkLlm");
        requireRounds(defaults.maxDebateRounds(), "maxDebateRounds");
        requireRounds(defaults.maxRiskDiscussRounds(), "maxRiskDiscussRounds");
    }

    private void requireListed(List<ModelOption> models, String model, String field) {
        if (models.stream().noneMatch(m -> m.id().equals(model))) {
            throw invalid(field, "Model is not offered by the provider: " + model);
        }
    }

    private void requireRounds(int rounds, String field) {
        if (rounds < MIN_ROUNDS || rounds > MAX_ROUNDS) {
            throw invalid(field, "Rounds must be between " + MIN_ROUNDS + " and " + MAX_ROUNDS);
        }
    }

    private SettingsException invalid(String field, String message) {
        return new SettingsException(SettingsError.INVALID_ANALYSIS_DEFAULTS, message, Map.of("field", field));
    }
}
