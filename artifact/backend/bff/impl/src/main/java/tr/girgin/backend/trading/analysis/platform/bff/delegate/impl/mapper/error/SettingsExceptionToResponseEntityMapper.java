package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper.error;

import java.util.Locale;
import org.mapstruct.Mapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.ApiErrorDto;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.exception.SettingsException;
import tr.girgin.backend.trading.analysis.platform.library.mapper.SharedMapperConfig;

@Mapper(config = SharedMapperConfig.class)
public interface SettingsExceptionToResponseEntityMapper {

    default ResponseEntity<ApiErrorDto> map(SettingsException source) {
        HttpStatus status = switch (source.error()) {
            case INVALID_SECRET_NAME, INVALID_SECRET_VALUE, INVALID_PRESET, INVALID_ANALYSIS_DEFAULTS ->
                HttpStatus.BAD_REQUEST;
            case SECRET_NOT_MANAGED, CONCURRENT_UPDATE -> HttpStatus.CONFLICT;
            case PRESET_NOT_FOUND -> HttpStatus.NOT_FOUND;
        };
        return ResponseEntity.status(status)
                .body(new ApiErrorDto(
                        source.error().name().toLowerCase(Locale.ROOT), source.getMessage(), source.params()));
    }
}
