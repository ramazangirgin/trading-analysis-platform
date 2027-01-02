package tr.girgin.backend.trading.analysis.platform.library.mapper;

import java.util.Optional;
import java.util.OptionalInt;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;

@Mapper(config = SharedMapperConfig.class)
public interface IntegerToOptionalIntMapper {

    default OptionalInt map(@Nullable Integer source) {
        return Optional.ofNullable(source).map(OptionalInt::of).orElseGet(OptionalInt::empty);
    }
}
