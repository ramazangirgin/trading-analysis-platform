package tr.girgin.backend.trading.analysis.platform.library.persistence;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAccessor;
import java.util.Optional;
import org.springframework.data.auditing.DateTimeProvider;

public final class ClockDateTimeProvider implements DateTimeProvider {

    private final Clock clock;

    public ClockDateTimeProvider(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Optional<TemporalAccessor> getNow() {
        // PostgreSQL's TIMESTAMPTZ keeps microseconds: the value a save returns then equals the one read back.
        return Optional.of(clock.instant().truncatedTo(ChronoUnit.MICROS));
    }
}
