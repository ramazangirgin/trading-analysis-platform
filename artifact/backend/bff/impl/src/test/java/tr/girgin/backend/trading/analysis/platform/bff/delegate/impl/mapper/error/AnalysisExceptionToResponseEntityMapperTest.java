package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.ApiErrorDto;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisError;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisException;

class AnalysisExceptionToResponseEntityMapperTest {

    private final AnalysisExceptionToResponseEntityMapper analysisExceptionToResponseEntityMapper =
            new AnalysisExceptionToResponseEntityMapperImpl();

    @Test
    void mapsAConcurrentUpdateToConflict() {
        ResponseEntity<ApiErrorDto> mapped = analysisExceptionToResponseEntityMapper.map(
                new AnalysisException(AnalysisError.CONCURRENT_UPDATE, "changed", Map.of("id", "a1")));

        assertThat(mapped.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(mapped.getBody().errorCode()).isEqualTo("concurrent_update");
        assertThat(mapped.getBody().params()).containsEntry("id", "a1");
    }

    @Test
    void mapsAMissingSharePermissionToForbiddenWithAnAnalysisPrefix() {
        ResponseEntity<ApiErrorDto> mapped = analysisExceptionToResponseEntityMapper.map(
                new AnalysisException(AnalysisError.SHARE_FORBIDDEN, "no", Map.of()));

        assertThat(mapped.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(mapped.getBody().errorCode()).isEqualTo("analysis_share_forbidden");
    }

    @Test
    void mapsAnAnalysisThatCannotBeSharedToConflictWithItsStatus() {
        ResponseEntity<ApiErrorDto> mapped = analysisExceptionToResponseEntityMapper.map(
                new AnalysisException(AnalysisError.NOT_SHAREABLE, "running", Map.of("status", "RUNNING")));

        assertThat(mapped.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(mapped.getBody().errorCode()).isEqualTo("analysis_not_shareable");
        assertThat(mapped.getBody().params()).containsEntry("status", "RUNNING");
    }
}
