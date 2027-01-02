package tr.girgin.backend.trading.analysis.platform.library.mapper;

import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;

@Mapper(config = SharedMapperConfig.class)
public interface OptionalInstantToInstantMapper {

    default @Nullable Instant map(Optional<Instant> source) {
        return source.orElse(null);
    }
}
