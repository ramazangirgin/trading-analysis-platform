package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisError;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisException;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound.GetAnalysisPort;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Visibility;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.runlog.RunLogPort;

class AnalysisLogServiceTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "Incorrect API key provided: sk-proj-abcdEFGH12345678xyz|Incorrect API key provided: sk-proj-abcd****",
                "key=sk-1234567890abcdef|key=sk-1234****",
                "google AIzaSyA1234567890123456|google AIzaSyA1****",
                "nothing secret here, sk- alone|nothing secret here, sk- alone"
            })
    void masksApiKeys(String line, String expected) {
        AnalysisLogService analysisLogService = new AnalysisLogService(
                Fakes.untouched(GetAnalysisPort.class), Fakes.untouched(RunLogPort.class), new AnalysisAccessService());
        assertThat(analysisLogService.mask(line)).isEqualTo(expected);
    }

    @Test
    void anotherUsersLogIsNotFoundUnlessTheCallerSeesAllUsers() {
        Fakes.Repository repository = new Fakes.Repository();
        Fakes.EventStore eventStore = new Fakes.EventStore();
        AnalysisService analysisService = Fakes.analysisService(
                repository,
                new Fakes.Runner(),
                eventStore,
                Fakes.events(repository, eventStore),
                Clock.fixed(Instant.parse("2026-10-01T05:06:07Z"), ZoneOffset.UTC),
                2);
        AnalysisLogService analysisLogService = new AnalysisLogService(
                analysisService, (_, _) -> List.of("key=sk-1234567890abcdef"), new AnalysisAccessService());
        Analysis analysis = analysisService.start(Fakes.spec("NVDA"), Fakes.OWNER, Optional.empty());
        AnalysisId id = analysis.id();

        assertThatThrownBy(() -> analysisLogService.tailLogs(id, Fakes.OTHERS, 10))
                .isInstanceOfSatisfying(
                        AnalysisException.class, e -> assertThat(e.error()).isEqualTo(AnalysisError.NOT_FOUND));
        assertThat(analysisLogService.tailLogs(id, Fakes.OWN, 10)).containsExactly("key=sk-1234****");
        assertThat(analysisLogService.tailLogs(id, Fakes.EVERYONE, 10)).containsExactly("key=sk-1234****");
    }

    @ParameterizedTest
    @EnumSource(
            value = Visibility.class,
            names = {"PUBLIC", "PARTIAL"})
    void anotherUsersSharedAnalysisHasNoLogForTheCaller(Visibility visibility) {
        Fakes.Repository repository = new Fakes.Repository();
        Fakes.EventStore eventStore = new Fakes.EventStore();
        AnalysisService analysisService = Fakes.analysisService(
                repository,
                new Fakes.Runner(),
                eventStore,
                Fakes.events(repository, eventStore),
                Clock.fixed(Instant.parse("2026-10-01T05:06:07Z"), ZoneOffset.UTC),
                2);
        AnalysisLogService analysisLogService =
                new AnalysisLogService(analysisService, (_, _) -> List.of("line"), new AnalysisAccessService());
        AnalysisId id = analysisService
                .start(Fakes.spec("NVDA"), Fakes.OWNER, Optional.empty())
                .id();
        repository.rows.put(id, Fakes.withVisibility(repository.row(id), visibility, Instant.now()));

        assertThatThrownBy(() -> analysisLogService.tailLogs(id, Fakes.OTHERS, 10))
                .isInstanceOfSatisfying(
                        AnalysisException.class, e -> assertThat(e.error()).isEqualTo(AnalysisError.NOT_FOUND));
        assertThat(analysisLogService.tailLogs(id, Fakes.OWN, 10)).containsExactly("line");
        assertThat(analysisLogService.tailLogs(id, Fakes.EVERYONE, 10)).containsExactly("line");
    }
}
