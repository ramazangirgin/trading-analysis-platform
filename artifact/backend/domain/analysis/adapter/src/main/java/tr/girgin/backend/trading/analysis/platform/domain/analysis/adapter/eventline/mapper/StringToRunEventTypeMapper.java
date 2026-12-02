package tr.girgin.backend.trading.analysis.platform.domain.analysis.adapter.eventline.mapper;

import java.util.Locale;
import org.mapstruct.Mapper;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.RunEventType;
import tr.girgin.backend.trading.analysis.platform.library.mapper.SharedMapperConfig;

@Mapper(config = SharedMapperConfig.class)
public interface StringToRunEventTypeMapper {

    default RunEventType map(String source) {
        if (source == null) {
            return RunEventType.LOG;
        }
        try {
            return RunEventType.valueOf(source.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException _) {
            // Unknown types become LOG, so a newer runner never breaks an older platform.
            return RunEventType.LOG;
        }
    }
}
