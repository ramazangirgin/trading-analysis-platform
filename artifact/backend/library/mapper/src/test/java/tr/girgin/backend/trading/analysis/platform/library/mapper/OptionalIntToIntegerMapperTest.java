package tr.girgin.backend.trading.analysis.platform.library.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class OptionalIntToIntegerMapperTest {

    private final OptionalIntToIntegerMapper optionalIntToIntegerMapper = new OptionalIntToIntegerMapperImpl();

    @Test
    void anEmptyOptionalMapsToNull() {
        assertThat(optionalIntToIntegerMapper.map(OptionalInt.empty())).isNull();
    }

    @Test
    void aPresentOptionalMapsToItsValue() {
        assertThat(optionalIntToIntegerMapper.map(OptionalInt.of(0))).isZero();
    }
}
