package tr.girgin.backend.trading.analysis.platform.orchestration.analysisquota;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.QuotaWindow;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.QuotaWindowUsage;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunQuota;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.EffectiveAnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.orchestration.analysisquota.model.AnalysisQuota;

class GetAnalysisQuotaUseCaseTest {

    private static final OwnerId OWNER = new OwnerId("u1");
    private static final QuotaWindowUsage DAY_USAGE =
            new QuotaWindowUsage(QuotaWindow.DAY, 1, 2, Instant.parse("2026-01-02T00:00:00Z"));

    private final List<UserId> limitLookups = new ArrayList<>();
    private final List<RunQuota> usageQuotas = new ArrayList<>();
    private final GetAnalysisQuotaUseCase getAnalysisQuotaUseCase = new GetAnalysisQuotaUseCase(
            id -> {
                limitLookups.add(id);
                return new EffectiveAnalysisLimits(2, 5, 9);
            },
            (_, quota) -> {
                usageQuotas.add(quota);
                return List.of(DAY_USAGE);
            });

    @Test
    void givesTheEffectiveLimitsOfTheUserAndTheirUsage() {
        AnalysisQuota quota = getAnalysisQuotaUseCase.usage(OWNER, false);

        assertThat(quota).isEqualTo(new AnalysisQuota(false, List.of(DAY_USAGE)));
        assertThat(limitLookups).containsExactly(new UserId("u1"));
        assertThat(usageQuotas).containsExactly(new RunQuota(2, 5, 9));
    }

    @Test
    void readsNoLimitsAndHasNoWindowsWhenUnlimited() {
        assertThat(getAnalysisQuotaUseCase.usage(OWNER, true)).isEqualTo(new AnalysisQuota(true, List.of()));
        assertThat(getAnalysisQuotaUseCase.quota(OWNER, true)).isEmpty();

        assertThat(limitLookups).isEmpty();
        assertThat(usageQuotas).isEmpty();
    }

    @Test
    void turnsTheEffectiveLimitsIntoAQuota() {
        assertThat(getAnalysisQuotaUseCase.quota(OWNER, false)).isEqualTo(Optional.of(new RunQuota(2, 5, 9)));
    }
}
