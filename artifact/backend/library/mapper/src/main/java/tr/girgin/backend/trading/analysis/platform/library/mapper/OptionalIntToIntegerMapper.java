package tr.girgin.backend.trading.analysis.platform.library.mapper;

import java.util.OptionalInt;
import org.mapstruct.Mapper;

@Mapper(config = SharedMapperConfig.class)
public interface OptionalIntToIntegerMapper {

    default Integer map(OptionalInt source) {
        return source.isPresent() ? source.getAsInt() : null;
    }
}
