package tr.girgin.backend.trading.analysis.platform.library.mapper;

import java.util.OptionalInt;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;

@Mapper(config = SharedMapperConfig.class)
public interface OptionalIntToIntegerMapper {

    default @Nullable Integer map(OptionalInt source) {
        return source.isPresent() ? source.getAsInt() : null;
    }
}
