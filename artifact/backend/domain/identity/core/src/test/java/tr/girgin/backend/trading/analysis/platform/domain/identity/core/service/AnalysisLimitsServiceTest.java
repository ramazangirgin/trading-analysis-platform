package tr.girgin.backend.trading.analysis.platform.domain.identity.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.config.AnalysisQuotaProperties;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityError;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityException;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.EffectiveAnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.PasswordHash;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.User;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;

class AnalysisLimitsServiceTest {

    private final InMemoryUserRepository inMemoryUserRepository = new InMemoryUserRepository(Instant.now());
    private final AnalysisLimitsService analysisLimitsService =
            new AnalysisLimitsService(inMemoryUserRepository, new AnalysisQuotaProperties(1, 3, 10));

    @Test
    void fillsInTheDefaultForEveryMissingValue() {
        assertThat(analysisLimitsService.effective(
                        new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty())))
                .isEqualTo(new EffectiveAnalysisLimits(1, 3, 10));
        assertThat(analysisLimitsService.effective(
                        new AnalysisLimits(OptionalInt.of(2), OptionalInt.empty(), OptionalInt.empty())))
                .isEqualTo(new EffectiveAnalysisLimits(2, 3, 10));
        assertThat(analysisLimitsService.effective(
                        new AnalysisLimits(OptionalInt.empty(), OptionalInt.of(5), OptionalInt.empty())))
                .isEqualTo(new EffectiveAnalysisLimits(1, 5, 10));
        assertThat(analysisLimitsService.effective(
                        new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.of(20))))
                .isEqualTo(new EffectiveAnalysisLimits(1, 3, 20));
    }

    @Test
    void effectiveLimitsOfAStoredUser() {
        UserId id = store(new AnalysisLimits(OptionalInt.of(5), OptionalInt.empty(), OptionalInt.of(50)));

        assertThat(analysisLimitsService.effective(id)).isEqualTo(new EffectiveAnalysisLimits(5, 3, 50));
    }

    @Test
    void anUnknownUserIsNotFound() {
        UserId unknown = new UserId(UUID.randomUUID().toString());

        assertThatThrownBy(() -> analysisLimitsService.effective(unknown))
                .isInstanceOfSatisfying(
                        IdentityException.class, e -> assertThat(e.error()).isEqualTo(IdentityError.USER_NOT_FOUND));
    }

    @Test
    void acceptsOrderedLimitsAndZero() {
        assertThatCode(() -> analysisLimitsService.validate(
                        new AnalysisLimits(OptionalInt.of(5), OptionalInt.of(20), OptionalInt.of(50))))
                .doesNotThrowAnyException();
        assertThatCode(() -> analysisLimitsService.validate(
                        new AnalysisLimits(OptionalInt.of(0), OptionalInt.of(0), OptionalInt.of(0))))
                .doesNotThrowAnyException();
        assertThatCode(() -> analysisLimitsService.validate(
                        new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty())))
                .doesNotThrowAnyException();
    }

    @Test
    void refusesNegativeValues() {
        assertInvalid(new AnalysisLimits(OptionalInt.of(-1), OptionalInt.of(3), OptionalInt.of(10)));
        assertInvalid(new AnalysisLimits(OptionalInt.of(1), OptionalInt.of(-3), OptionalInt.of(10)));
        assertInvalid(new AnalysisLimits(OptionalInt.of(1), OptionalInt.of(3), OptionalInt.of(-10)));
    }

    @Test
    void refusesDayAboveWeekAndWeekAboveMonth() {
        assertInvalid(new AnalysisLimits(OptionalInt.of(4), OptionalInt.of(3), OptionalInt.of(10)));
        assertInvalid(new AnalysisLimits(OptionalInt.of(1), OptionalInt.of(11), OptionalInt.of(10)));
    }

    @Test
    void checksAgainstTheDefaultsWhereAValueIsMissing() {
        assertInvalid(new AnalysisLimits(OptionalInt.of(4), OptionalInt.empty(), OptionalInt.empty()));
        assertInvalid(new AnalysisLimits(OptionalInt.empty(), OptionalInt.of(0), OptionalInt.empty()));
        assertInvalid(new AnalysisLimits(OptionalInt.empty(), OptionalInt.of(11), OptionalInt.empty()));
        assertInvalid(new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.of(2)));
    }

    @Test
    void theErrorCarriesTheEffectiveValues() {
        assertThatThrownBy(() -> analysisLimitsService.validate(
                        new AnalysisLimits(OptionalInt.of(4), OptionalInt.empty(), OptionalInt.empty())))
                .isInstanceOfSatisfying(
                        IdentityException.class,
                        e -> assertThat(e.params())
                                .containsEntry("day", 4)
                                .containsEntry("week", 3)
                                .containsEntry("month", 10));
    }

    @Test
    void invalidDefaultsFailTheConstructor() {
        assertThatThrownBy(
                        () -> new AnalysisLimitsService(inMemoryUserRepository, new AnalysisQuotaProperties(-1, 3, 10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () -> new AnalysisLimitsService(inMemoryUserRepository, new AnalysisQuotaProperties(4, 3, 10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () -> new AnalysisLimitsService(inMemoryUserRepository, new AnalysisQuotaProperties(1, 11, 10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatCode(() -> new AnalysisLimitsService(inMemoryUserRepository, new AnalysisQuotaProperties(0, 0, 0)))
                .doesNotThrowAnyException();
    }

    private void assertInvalid(AnalysisLimits limits) {
        assertThatThrownBy(() -> analysisLimitsService.validate(limits))
                .isInstanceOfSatisfying(
                        IdentityException.class, e -> assertThat(e.error()).isEqualTo(IdentityError.INVALID_LIMITS));
    }

    private UserId store(AnalysisLimits limits) {
        UserId id = new UserId(UUID.randomUUID().toString());
        inMemoryUserRepository
                .users()
                .add(new User(
                        id,
                        new Username("limited"),
                        new PasswordHash("hash"),
                        true,
                        false,
                        0,
                        Optional.empty(),
                        Optional.empty(),
                        Instant.now(),
                        Instant.now(),
                        Set.of(RoleId.ANALYST),
                        limits,
                        1L));
        return id;
    }
}
