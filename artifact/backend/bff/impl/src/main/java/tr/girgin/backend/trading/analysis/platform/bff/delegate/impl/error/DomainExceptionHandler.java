package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.error;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.ApiErrorDto;
import tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper.error.AnalysisExceptionToResponseEntityMapper;
import tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper.error.CatalogUnavailableExceptionToResponseEntityMapper;
import tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper.error.IdentityExceptionToResponseEntityMapper;
import tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper.error.SettingsExceptionToResponseEntityMapper;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisException;
import tr.girgin.backend.trading.analysis.platform.domain.catalog.core.exception.CatalogUnavailableException;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityException;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.exception.SettingsException;

// The bff api module cannot see the domain, so the domain's exceptions are answered here.
@RestControllerAdvice
public class DomainExceptionHandler {

    private final AnalysisExceptionToResponseEntityMapper analysisExceptionToResponseEntityMapper;
    private final CatalogUnavailableExceptionToResponseEntityMapper catalogUnavailableExceptionToResponseEntityMapper;
    private final IdentityExceptionToResponseEntityMapper identityExceptionToResponseEntityMapper;
    private final SettingsExceptionToResponseEntityMapper settingsExceptionToResponseEntityMapper;

    DomainExceptionHandler(
            AnalysisExceptionToResponseEntityMapper analysisExceptionToResponseEntityMapper,
            CatalogUnavailableExceptionToResponseEntityMapper catalogUnavailableExceptionToResponseEntityMapper,
            IdentityExceptionToResponseEntityMapper identityExceptionToResponseEntityMapper,
            SettingsExceptionToResponseEntityMapper settingsExceptionToResponseEntityMapper) {
        this.analysisExceptionToResponseEntityMapper = analysisExceptionToResponseEntityMapper;
        this.catalogUnavailableExceptionToResponseEntityMapper = catalogUnavailableExceptionToResponseEntityMapper;
        this.identityExceptionToResponseEntityMapper = identityExceptionToResponseEntityMapper;
        this.settingsExceptionToResponseEntityMapper = settingsExceptionToResponseEntityMapper;
    }

    @ExceptionHandler(AnalysisException.class)
    public ResponseEntity<ApiErrorDto> handleAnalysisException(AnalysisException ex) {
        return analysisExceptionToResponseEntityMapper.map(ex);
    }

    @ExceptionHandler(CatalogUnavailableException.class)
    public ResponseEntity<ApiErrorDto> handleCatalogUnavailable(CatalogUnavailableException ex) {
        return catalogUnavailableExceptionToResponseEntityMapper.map(ex);
    }

    @ExceptionHandler(IdentityException.class)
    public ResponseEntity<ApiErrorDto> handleIdentityException(IdentityException ex) {
        return identityExceptionToResponseEntityMapper.map(ex);
    }

    @ExceptionHandler(SettingsException.class)
    public ResponseEntity<ApiErrorDto> handleSettingsException(SettingsException ex) {
        return settingsExceptionToResponseEntityMapper.map(ex);
    }
}
