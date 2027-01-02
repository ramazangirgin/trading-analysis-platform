package tr.girgin.backend.trading.analysis.platform.domain.identity.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityError;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityException;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;

class PasswordPolicyServiceTest {

    private static final Username ALICE = new Username("alice");
    private static final String LIST = "# a comment\n\nPassword1234567\nqwertyuiop12\n";

    private final PasswordPolicyService passwordPolicyService = new PasswordPolicyService(12, LIST);

    @Test
    void anUncommonPasswordOfTheMinimumLengthPasses() {
        assertThatCode(() -> passwordPolicyService.check("x7Kq-m2Rz9aB", ALICE)).doesNotThrowAnyException();
        assertThatCode(() -> passwordPolicyService.check("a b c d e f ", ALICE)).doesNotThrowAnyException();
    }

    @Test
    void elevenCharactersAreTooShortAtTheDefaultMinimum() {
        assertThat(reasons("x7Kq-m2Rz9a")).containsExactly("too_short");
    }

    @Test
    void theLengthIsCountedInCodePoints() {
        assertThatCode(() -> passwordPolicyService.check("😀".repeat(12), ALICE))
                .doesNotThrowAnyException();
        assertThat(reasons("😀".repeat(11))).containsExactly("too_short");
        assertThatCode(() -> passwordPolicyService.check("ğüşiöçıĞÜŞİÖÇ", ALICE))
                .doesNotThrowAnyException();
    }

    @Test
    void theMaximumIsOneHundredTwentyEightCodePoints() {
        assertThatCode(() -> passwordPolicyService.check("😀".repeat(128), ALICE))
                .doesNotThrowAnyException();
        assertThat(reasons("😀".repeat(129))).containsExactly("too_long");
    }

    @Test
    void aCommonPasswordIsRejectedInAnyCase() {
        assertThat(reasons("password1234567")).containsExactly("common");
        assertThat(reasons("PASSWORD1234567")).containsExactly("common");
        assertThat(reasons("QwertyUiop12")).containsExactly("common");
    }

    @Test
    void theUsernameIsRejectedInAnyCase() {
        Username name = new Username("Alice.Smith-2026");

        assertThatThrownBy(() -> passwordPolicyService.check("alice.smith-2026", name))
                .isInstanceOfSatisfying(
                        IdentityException.class,
                        e -> assertThat(e.params().get("reasons")).isEqualTo(List.of("same_as_username")));
    }

    @Test
    void severalBrokenRulesComeInTheFixedOrderWithTheLengths() {
        Username name = new Username("password");
        PasswordPolicyService shortCommonPasswordPolicyService = new PasswordPolicyService(12, "password\n");

        assertThatThrownBy(() -> shortCommonPasswordPolicyService.check("Password", name))
                .isInstanceOfSatisfying(IdentityException.class, e -> {
                    assertThat(e.error()).isEqualTo(IdentityError.WEAK_PASSWORD);
                    assertThat(e.params())
                            .containsEntry("reasons", List.of("too_short", "common", "same_as_username"))
                            .containsEntry("minLength", 12)
                            .containsEntry("maxLength", 128);
                    assertThat(e.getMessage())
                            .isEqualTo("The password breaks the password policy: too_short, common, same_as_username");
                });
    }

    @Test
    void theMessageNeverContainsThePassword() {
        assertThatThrownBy(() -> passwordPolicyService.check("Xy7-weak", ALICE))
                .isInstanceOfSatisfying(
                        IdentityException.class, e -> assertThat(e.getMessage()).doesNotContain("Xy7-weak"));
    }

    @Test
    void theConfiguredMinimumMustBeBetweenEightAndSixtyFour() {
        assertThatThrownBy(() -> new PasswordPolicyService(7, LIST))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("platform.password.min-length")
                .hasMessageContaining("8")
                .hasMessageContaining("64");
        assertThatThrownBy(() -> new PasswordPolicyService(65, LIST)).isInstanceOf(IllegalArgumentException.class);
        assertThat(new PasswordPolicyService(8, LIST).minLength()).isEqualTo(8);
        assertThat(new PasswordPolicyService(64, LIST).minLength()).isEqualTo(64);
    }

    @Test
    void aLoweredMinimumLetsAnEightCharacterPasswordThrough() {
        PasswordPolicyService loweredPasswordPolicyService = new PasswordPolicyService(8, LIST);

        assertThatCode(() -> loweredPasswordPolicyService.check("x7Kq-m2R", ALICE))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> loweredPasswordPolicyService.check("x7Kq-m2", ALICE))
                .isInstanceOf(IdentityException.class);
    }

    @Test
    void theBundledListLoadsAndHoldsTheUsualSuspects() {
        PasswordPolicyService bundledPasswordPolicyService = new PasswordPolicyService(8);

        assertThat(bundledPasswordPolicyService.minLength()).isEqualTo(8);
        assertThatThrownBy(() -> bundledPasswordPolicyService.check("password", ALICE))
                .isInstanceOfSatisfying(
                        IdentityException.class,
                        e -> assertThat(e.params().get("reasons")).asList().contains("common"));
        assertThatThrownBy(() -> bundledPasswordPolicyService.check("123456", ALICE))
                .isInstanceOfSatisfying(
                        IdentityException.class,
                        e -> assertThat(e.params().get("reasons")).asList().contains("common"));
    }

    @Test
    void anEmptyListFailsTheStartup() {
        assertThatThrownBy(() -> new PasswordPolicyService(12, "# only a header\n\n"))
                .isInstanceOf(IllegalStateException.class);
    }

    private List<String> reasons(String password) {
        try {
            passwordPolicyService.check(password, ALICE);
        } catch (IdentityException e) {
            @SuppressWarnings("unchecked")
            List<String> reasons =
                    (List<String>) Objects.requireNonNull(e.params().get("reasons"));
            return reasons;
        }
        throw new AssertionError("The password " + password.length() + " characters long was accepted");
    }
}
