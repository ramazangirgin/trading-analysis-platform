package tr.girgin.backend.trading.analysis.platform.library.persistence;

import org.springframework.context.annotation.Bean;

// Not annotated @Configuration, only imported by @JpaAdapterTest: the application's component scan covers this
// package and the application tests have the test fixtures on their classpath, so a scanned configuration
// would clash with the application's Clock.
public class TestClockConfiguration {

    @Bean
    MutableTestClock clock() {
        return new MutableTestClock();
    }
}
