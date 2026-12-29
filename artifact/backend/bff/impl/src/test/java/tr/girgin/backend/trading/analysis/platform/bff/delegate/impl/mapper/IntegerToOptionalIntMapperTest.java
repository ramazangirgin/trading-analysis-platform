package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class IntegerToOptionalIntMapperTest {

    private final IntegerToOptionalIntMapper integerToOptionalIntMapper = new IntegerToOptionalIntMapperImpl();

    @Test
    void nullMapsToAnEmptyOptional() {
        assertThat(integerToOptionalIntMapper.map(null)).isEmpty();
    }

    @Test
    void aValueMapsToAPresentOptional() {
        assertThat(integerToOptionalIntMapper.map(0)).isEqualTo(OptionalInt.of(0));
    }
}
