package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper.error;

import java.util.Locale;
import org.mapstruct.Mapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.ApiErrorDto;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisError;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.exception.AnalysisException;
import tr.girgin.backend.trading.analysis.platform.library.mapper.SharedMapperConfig;

@Mapper(config = SharedMapperConfig.class)
public interface AnalysisExceptionToResponseEntityMapper {

    default ResponseEntity<ApiErrorDto> map(AnalysisException source) {
        HttpStatus status = switch (source.error()) {
            case INVALID_SPEC -> HttpStatus.BAD_REQUEST;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case ALREADY_RUNNING, NOT_RUNNING, CONCURRENT_UPDATE, NOT_SHAREABLE -> HttpStatus.CONFLICT;
            case OVERRIDE_FORBIDDEN, SHARE_FORBIDDEN -> HttpStatus.FORBIDDEN;
            case QUOTA_EXCEEDED -> HttpStatus.TOO_MANY_REQUESTS;
        };
        String code = source.error().name().toLowerCase(Locale.ROOT);
        if (source.error() == AnalysisError.OVERRIDE_FORBIDDEN
                || source.error() == AnalysisError.SHARE_FORBIDDEN
                || source.error() == AnalysisError.NOT_SHAREABLE
                || source.error() == AnalysisError.QUOTA_EXCEEDED) {
            // "forbidden" alone is the code of a missing endpoint permission; not_shareable is
            // prefixed to sit with the other sharing codes; quota_exceeded is prefixed to tell it
            // from the platform's other 429 codes
            code = "analysis_" + code;
        }
        return ResponseEntity.status(status).body(new ApiErrorDto(code, source.getMessage(), source.params()));
    }
}
