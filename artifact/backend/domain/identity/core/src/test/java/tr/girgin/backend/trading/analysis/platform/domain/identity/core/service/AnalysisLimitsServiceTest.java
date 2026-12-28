package tr.girgin.backend.trading.analysis.platform.domain.identity.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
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
            new AnalysisLimitsService(inMemoryUserRepository, 1, 3, 10);

    @Test
    void fillsInTheDefaultForEveryMissingValue() {
        assertThat(analysisLimitsService.effective(new AnalysisLimits(null, null, null)))
                .isEqualTo(new EffectiveAnalysisLimits(1, 3, 10));
        assertThat(analysisLimitsService.effective(new AnalysisLimits(2, null, null)))
                .isEqualTo(new EffectiveAnalysisLimits(2, 3, 10));
        assertThat(analysisLimitsService.effective(new AnalysisLimits(null, 5, null)))
                .isEqualTo(new EffectiveAnalysisLimits(1, 5, 10));
        assertThat(analysisLimitsService.effective(new AnalysisLimits(null, null, 20)))
                .isEqualTo(new EffectiveAnalysisLimits(1, 3, 20));
    }

    @Test
    void effectiveLimitsOfAStoredUser() {
        UserId id = store(new AnalysisLimits(5, null, 50));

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
        assertThatCode(() -> analysisLimitsService.validate(new AnalysisLimits(5, 20, 50)))
                .doesNotThrowAnyException();
        assertThatCode(() -> analysisLimitsService.validate(new AnalysisLimits(0, 0, 0)))
                .doesNotThrowAnyException();
        assertThatCode(() -> analysisLimitsService.validate(new AnalysisLimits(null, null, null)))
                .doesNotThrowAnyException();
    }

    @Test
    void refusesNegativeValues() {
        assertInvalid(new AnalysisLimits(-1, 3, 10));
        assertInvalid(new AnalysisLimits(1, -3, 10));
        assertInvalid(new AnalysisLimits(1, 3, -10));
    }

    @Test
    void refusesDayAboveWeekAndWeekAboveMonth() {
        assertInvalid(new AnalysisLimits(4, 3, 10));
        assertInvalid(new AnalysisLimits(1, 11, 10));
    }

    @Test
    void checksAgainstTheDefaultsWhereAValueIsMissing() {
        assertInvalid(new AnalysisLimits(4, null, null));
        assertInvalid(new AnalysisLimits(null, 0, null));
        assertInvalid(new AnalysisLimits(null, 11, null));
        assertInvalid(new AnalysisLimits(null, null, 2));
    }

    @Test
    void theErrorCarriesTheEffectiveValues() {
        assertThatThrownBy(() -> analysisLimitsService.validate(new AnalysisLimits(4, null, null)))
                .isInstanceOfSatisfying(
                        IdentityException.class,
                        e -> assertThat(e.params())
                                .containsEntry("day", 4)
                                .containsEntry("week", 3)
                                .containsEntry("month", 10));
    }

    @Test
    void invalidDefaultsFailTheConstructor() {
        assertThatThrownBy(() -> new AnalysisLimitsService(inMemoryUserRepository, -1, 3, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnalysisLimitsService(inMemoryUserRepository, 4, 3, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnalysisLimitsService(inMemoryUserRepository, 1, 11, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatCode(() -> new AnalysisLimitsService(inMemoryUserRepository, 0, 0, 0))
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
