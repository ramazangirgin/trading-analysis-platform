package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.ApiErrorDto;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.exception.SettingsError;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.exception.SettingsException;

class SettingsExceptionToResponseEntityMapperTest {

    private final SettingsExceptionToResponseEntityMapper settingsExceptionToResponseEntityMapper =
            new SettingsExceptionToResponseEntityMapperImpl();

    @Test
    void mapsAConcurrentUpdateToConflict() {
        ResponseEntity<ApiErrorDto> mapped = settingsExceptionToResponseEntityMapper.map(
                new SettingsException(SettingsError.CONCURRENT_UPDATE, "changed", Map.of("id", "p1")));

        assertThat(mapped.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(mapped.getBody().errorCode()).isEqualTo("concurrent_update");
        assertThat(mapped.getBody().params()).containsEntry("id", "p1");
    }
}
