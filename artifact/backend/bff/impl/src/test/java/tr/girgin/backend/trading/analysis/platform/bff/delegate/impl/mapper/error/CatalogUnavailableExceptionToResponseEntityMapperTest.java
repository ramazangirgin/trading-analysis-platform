package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.ApiErrorDto;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.exception.CatalogUnavailableException;

class CatalogUnavailableExceptionToResponseEntityMapperTest {

    private final CatalogUnavailableExceptionToResponseEntityMapper catalogUnavailableExceptionToResponseEntityMapper =
            new CatalogUnavailableExceptionToResponseEntityMapperImpl();

    @Test
    void mapsAnUnavailableCatalogToServiceUnavailable() {
        ResponseEntity<ApiErrorDto> mapped = catalogUnavailableExceptionToResponseEntityMapper.map(
                new CatalogUnavailableException("runner image missing", new IllegalStateException()));

        assertThat(mapped.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(mapped.getBody().errorCode()).isEqualTo("catalog_unavailable");
        assertThat(mapped.getBody().message()).isEqualTo("runner image missing");
    }
}
