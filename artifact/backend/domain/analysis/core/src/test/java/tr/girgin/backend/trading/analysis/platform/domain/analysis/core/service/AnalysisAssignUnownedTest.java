package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;

class AnalysisAssignUnownedTest {

    private static final Instant NOW = Instant.parse("2026-10-01T05:06:07Z");

    private final Fakes.Repository repository = new Fakes.Repository();
    private final Fakes.EventStore eventStore = new Fakes.EventStore();
    private final AnalysisService analysisService = Fakes.analysisService(
            repository,
            new Fakes.Runner(),
            eventStore,
            Fakes.events(repository, eventStore),
            Clock.fixed(NOW, ZoneOffset.UTC),
            2);

    @Test
    void assignUnownedTouchesOnlyAnalysesWithoutAnOwner() {
        Analysis owned = analysisService.start(Fakes.spec("NVDA"), Fakes.OWNER, Optional.empty());
        Analysis first = Fakes.unownedPublicStopped(Fakes.spec("MU"), NOW);
        Analysis second = Fakes.queued(Fakes.spec("GOOG"), null, NOW);
        repository.insert(first);
        repository.insert(second);
        OwnerId admin = new OwnerId("admin");
        int updatesBefore = repository.updates;

        assertThat(analysisService.assignUnowned(admin)).isEqualTo(2);

        assertThat(repository.updates - updatesBefore).isEqualTo(2);
        assertThat(repository.rows.get(owned.id()).owner()).isEqualTo(Fakes.OWNER);
        assertThat(repository.rows.get(first.id()).owner()).isEqualTo(admin);
        assertThat(repository.rows.get(first.id()))
                .usingRecursiveComparison()
                .ignoringFields("owner")
                .isEqualTo(first);
        assertThat(repository.rows.get(second.id()).owner()).isEqualTo(admin);
        assertThat(analysisService.assignUnowned(admin)).isZero();
    }
}
