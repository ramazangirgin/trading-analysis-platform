package tr.girgin.backend.trading.analysis.platform.orchestration.analysisstart;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisAccess;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSpec;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analyst;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AssetType;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.TestAnalyses;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.EffectiveAnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.orchestration.analysisquota.GetAnalysisQuotaUseCase;

class RerunAnalysisUseCaseTest {

    private static final OwnerId OWNER = new OwnerId("u1");
    private static final AnalysisAccess ACCESS = new AnalysisAccess(OWNER, false, false);
    private static final AnalysisSpec SPEC = new AnalysisSpec(
            "AAPL",
            LocalDate.of(2026, 1, 2),
            AssetType.STOCK,
            List.of(Analyst.MARKET),
            "openai",
            "deep",
            "quick",
            1,
            1,
            "English",
            false);

    private final List<Optional<RunQuota>> quotas = new ArrayList<>();
    private final List<UserId> limitLookups = new ArrayList<>();
    private final RerunAnalysisUseCase rerunAnalysisUseCase = new RerunAnalysisUseCase(
            (_, access, quota) -> {
                quotas.add(quota);
                return TestAnalyses.queued(new AnalysisId("r_2"), SPEC, access.user(), Instant.EPOCH);
            },
            new GetAnalysisQuotaUseCase(
                    id -> {
                        limitLookups.add(id);
                        return new EffectiveAnalysisLimits(1, 3, 10);
                    },
                    (_, _) -> List.of()));

    @Test
    void passesTheEffectiveLimitsOfTheUserToThePort() {
        rerunAnalysisUseCase.rerun(new AnalysisId("r_1"), ACCESS, false);

        assertThat(quotas).containsExactly(Optional.of(new RunQuota(1, 3, 10)));
        assertThat(limitLookups).containsExactly(new UserId("u1"));
    }

    @Test
    void readsNoLimitsForAnUnlimitedUser() {
        rerunAnalysisUseCase.rerun(new AnalysisId("r_1"), ACCESS, true);

        assertThat(quotas).containsExactly(Optional.empty());
        assertThat(limitLookups).isEmpty();
    }
}
