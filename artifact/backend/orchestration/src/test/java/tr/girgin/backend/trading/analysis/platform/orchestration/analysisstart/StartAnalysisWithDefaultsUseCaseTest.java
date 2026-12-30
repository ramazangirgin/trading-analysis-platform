package tr.girgin.backend.trading.analysis.platform.orchestration.analysisstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisError;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisException;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSpec;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analyst;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AssetType;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.TestAnalyses;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.inbound.GetCatalogPort;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.model.Catalog;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.model.ModelDefaults;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.model.ModelOption;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.model.Provider;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.EffectiveAnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.AnalysisDefaults;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.outbound.persistence.AnalysisDefaultsRepositoryPort;
import tr.girgin.backend.trading.analysis.platform.orchestration.analysisdefaults.ManageAnalysisDefaultsUseCase;
import tr.girgin.backend.trading.analysis.platform.orchestration.analysisquota.GetAnalysisQuotaUseCase;
import tr.girgin.backend.trading.analysis.platform.orchestration.analysisstart.model.RequestedAnalysis;

class StartAnalysisWithDefaultsUseCaseTest {

    private static final OwnerId OWNER = new OwnerId("u1");
    private static final AnalysisDefaults PLATFORM = new AnalysisDefaults("openai", "gpt-deep", "gpt-quick", 3, 2, 1L);
    private static final Catalog CATALOG = new Catalog(
            "1.0",
            new ModelDefaults("openai", "gpt-deep", "gpt-quick"),
            List.of(
                    new Provider(
                            "openai",
                            "OPENAI_API_KEY",
                            false,
                            List.of(new ModelOption("gpt-quick", "Quick"), new ModelOption("gpt-fast", "Fast")),
                            List.of(new ModelOption("gpt-deep", "Deep"), new ModelOption("gpt-big", "Big"))),
                    new Provider(
                            "ollama",
                            null,
                            true,
                            List.of(new ModelOption("llama", "Llama")),
                            List.of(new ModelOption("llama", "Llama")))),
            List.of(),
            List.of());

    private final List<AnalysisSpec> started = new ArrayList<>();
    private int catalogCalls;
    private final GetCatalogPort getCatalogPort = () -> {
        catalogCalls++;
        return CATALOG;
    };
    private final List<Optional<RunQuota>> quotas = new ArrayList<>();
    private final List<UserId> limitLookups = new ArrayList<>();
    private final StartAnalysisWithDefaultsUseCase startAnalysisWithDefaultsUseCase =
            new StartAnalysisWithDefaultsUseCase(
                    new ManageAnalysisDefaultsUseCase(new StoredDefaults(), getCatalogPort),
                    getCatalogPort,
                    (spec, owner, quota) -> {
                        started.add(spec);
                        quotas.add(quota);
                        return TestAnalyses.queued(new AnalysisId("r_1"), spec, owner, Instant.EPOCH);
                    },
                    new GetAnalysisQuotaUseCase(
                            id -> {
                                limitLookups.add(id);
                                return new EffectiveAnalysisLimits(1, 3, 10);
                            },
                            (_, _) -> List.of()));

    @Test
    void passesTheEffectiveLimitsOfTheOwnerToThePort() {
        startAnalysisWithDefaultsUseCase.start(requested(null, null, null, null, null), OWNER, false, false);

        assertThat(quotas).containsExactly(Optional.of(new RunQuota(1, 3, 10)));
        assertThat(limitLookups).containsExactly(new UserId("u1"));
    }

    @Test
    void readsNoLimitsForAnUnlimitedUser() {
        startAnalysisWithDefaultsUseCase.start(requested(null, null, null, null, null), OWNER, false, true);

        assertThat(quotas).containsExactly(Optional.empty());
        assertThat(limitLookups).isEmpty();
    }

    @Test
    void usesThePlatformValuesWhenNothingIsSent() {
        startAnalysisWithDefaultsUseCase.start(requested(null, null, null, null, null), OWNER, false, false);

        assertThat(started).singleElement().satisfies(spec -> {
            assertThat(spec.llmProvider()).isEqualTo("openai");
            assertThat(spec.deepThinkLlm()).isEqualTo("gpt-deep");
            assertThat(spec.quickThinkLlm()).isEqualTo("gpt-quick");
            assertThat(spec.maxDebateRounds()).isEqualTo(3);
            assertThat(spec.maxRiskDiscussRounds()).isEqualTo(2);
            assertThat(spec.assetType()).isEqualTo(AssetType.STOCK);
            assertThat(spec.outputLanguage()).isEqualTo("English");
            assertThat(spec.checkpointEnabled()).isFalse();
        });
        assertThat(catalogCalls).isZero();
    }

    @Test
    void acceptsExactlyThePlatformValuesWithoutThePermission() {
        startAnalysisWithDefaultsUseCase.start(requested("openai", "gpt-deep", "gpt-quick", 3, 2), OWNER, false, false);

        assertThat(started).hasSize(1);
        assertThat(catalogCalls).isZero();
    }

    @Test
    void refusesADifferingValueWithoutThePermissionAndStartsNothing() {
        assertThatThrownBy(() -> startAnalysisWithDefaultsUseCase.start(
                        requested(null, null, null, 4, null), OWNER, false, false))
                .isInstanceOfSatisfying(AnalysisException.class, e -> {
                    assertThat(e.error()).isEqualTo(AnalysisError.OVERRIDE_FORBIDDEN);
                    assertThat(e.params()).isEqualTo(Map.of("field", "maxDebateRounds"));
                });

        assertThat(started).isEmpty();
    }

    @Test
    void namesTheFirstDifferingField() {
        assertThatThrownBy(() -> startAnalysisWithDefaultsUseCase.start(
                        requested("ollama", "x", null, null, 5), OWNER, false, false))
                .isInstanceOfSatisfying(
                        AnalysisException.class, e -> assertThat(e.params()).containsEntry("field", "llmProvider"));
        assertThatThrownBy(() -> startAnalysisWithDefaultsUseCase.start(
                        requested(null, null, "gpt-fast", null, 5), OWNER, false, false))
                .isInstanceOfSatisfying(
                        AnalysisException.class, e -> assertThat(e.params()).containsEntry("field", "quickThinkLlm"));
    }

    @Test
    void mergesOverridesWithThePlatformValuesForTheRest() {
        startAnalysisWithDefaultsUseCase.start(requested(null, "gpt-big", null, 5, null), OWNER, true, false);

        assertThat(started).singleElement().satisfies(spec -> {
            assertThat(spec.llmProvider()).isEqualTo("openai");
            assertThat(spec.deepThinkLlm()).isEqualTo("gpt-big");
            assertThat(spec.quickThinkLlm()).isEqualTo("gpt-quick");
            assertThat(spec.maxDebateRounds()).isEqualTo(5);
            assertThat(spec.maxRiskDiscussRounds()).isEqualTo(2);
        });
    }

    @Test
    void refusesAnOverrideTheCatalogDoesNotOffer() {
        assertInvalid(requested("nope", "a", "b", null, null), "llmProvider");
        assertInvalid(requested(null, "llama", null, null, null), "deepThinkLlm");
        assertInvalid(requested(null, null, "llama", null, null), "quickThinkLlm");

        assertThat(started).isEmpty();
    }

    @Test
    void acceptsAnyModelIdForAProviderWithCustomModels() {
        startAnalysisWithDefaultsUseCase.start(
                requested("ollama", "my-deep", "my-quick", null, null), OWNER, true, false);

        assertThat(started).singleElement().satisfies(spec -> {
            assertThat(spec.llmProvider()).isEqualTo("ollama");
            assertThat(spec.deepThinkLlm()).isEqualTo("my-deep");
        });
    }

    @Test
    void doesNotAskTheCatalogForRoundsOnly() {
        startAnalysisWithDefaultsUseCase.start(requested(null, null, null, 4, null), OWNER, true, false);

        assertThat(catalogCalls).isZero();
    }

    private void assertInvalid(RequestedAnalysis requested, String field) {
        assertThatThrownBy(() -> startAnalysisWithDefaultsUseCase.start(requested, OWNER, true, false))
                .isInstanceOfSatisfying(AnalysisException.class, e -> {
                    assertThat(e.error()).isEqualTo(AnalysisError.INVALID_SPEC);
                    assertThat(e.params()).isEqualTo(Map.of("field", field));
                });
    }

    private static RequestedAnalysis requested(
            String provider, String deep, String quick, Integer debateRounds, Integer riskRounds) {
        return new RequestedAnalysis(
                "AAPL",
                LocalDate.of(2026, 1, 2),
                null,
                List.of(Analyst.MARKET),
                provider,
                deep,
                quick,
                debateRounds,
                riskRounds,
                null,
                null);
    }

    private static final class StoredDefaults implements AnalysisDefaultsRepositoryPort {

        @Override
        public Optional<AnalysisDefaults> find() {
            return Optional.of(PLATFORM);
        }

        @Override
        public AnalysisDefaults save(AnalysisDefaults defaults) {
            throw new UnsupportedOperationException();
        }
    }
}
