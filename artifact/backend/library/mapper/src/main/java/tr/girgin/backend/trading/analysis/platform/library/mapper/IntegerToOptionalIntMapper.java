package tr.girgin.backend.trading.analysis.platform.library.mapper;

import java.util.Optional;
import java.util.OptionalInt;
import org.mapstruct.Mapper;

@Mapper(config = SharedMapperConfig.class)
public interface IntegerToOptionalIntMapper {

    default OptionalInt map(Integer source) {
        return Optional.ofNullable(source).map(OptionalInt::of).orElseGet(OptionalInt::empty);
    }
}
