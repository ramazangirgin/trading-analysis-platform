package tr.girgin.backend.trading.analysis.platform.library.mapper;

import java.util.Locale;
import org.mapstruct.Mapper;
import org.mapstruct.Named;

@Mapper(config = SharedMapperConfig.class)
public interface EnumToLowerCaseNameMapper {

    // Qualified, so that no other enum to String mapping changes.
    @Named("lowerCaseName")
    default <E extends Enum<E>> String map(E source) {
        return source.name().toLowerCase(Locale.ROOT);
    }
}
