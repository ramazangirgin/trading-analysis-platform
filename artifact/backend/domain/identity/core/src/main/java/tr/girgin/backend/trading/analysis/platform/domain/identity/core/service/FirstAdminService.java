package tr.girgin.backend.trading.analysis.platform.domain.identity.core.service;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityException;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound.CreateFirstAdminPort;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.User;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.password.PasswordHasherPort;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence.UserRepositoryPort;

// Synchronous: the admin exists before the start completes, and an invalid configuration fails the start.
@Service
class FirstAdminService implements CreateFirstAdminPort {

    private static final Logger log = LoggerFactory.getLogger(FirstAdminService.class);

    private final UserRepositoryPort userRepositoryPort;
    private final PasswordHasherPort passwordHasherPort;
    private final OneTimePasswordService oneTimePasswordService;
    private final PasswordPolicyService passwordPolicyService;
    private final UserChangeService userChangeService;
    private final UsernameService usernameService;
    private final String username;
    private final String password;

    @Autowired
    @SuppressWarnings("checkstyle:ParameterNumber")
    FirstAdminService(
            UserRepositoryPort userRepositoryPort,
            PasswordHasherPort passwordHasherPort,
            OneTimePasswordService oneTimePasswordService,
            PasswordPolicyService passwordPolicyService,
            UserChangeService userChangeService,
            UsernameService usernameService,
            @Value("${platform.admin.username:admin}") String username,
            @Value("${platform.admin.password:}") @Nullable String password) {
        this.userRepositoryPort = userRepositoryPort;
        this.passwordHasherPort = passwordHasherPort;
        this.oneTimePasswordService = oneTimePasswordService;
        this.passwordPolicyService = passwordPolicyService;
        this.userChangeService = userChangeService;
        this.usernameService = usernameService;
        this.username = username;
        this.password = password == null ? "" : password;
    }

    @EventListener(ContextRefreshedEvent.class)
    void onStart() {
        createFirstAdminIfNoUser();
    }

    @Override
    public void createFirstAdminIfNoUser() {
        boolean configured = !password.isBlank();
        if (userRepositoryPort.count() > 0) {
            if (configured) {
                log.info("Users exist: PLATFORM_ADMIN_USERNAME and PLATFORM_ADMIN_PASSWORD are ignored");
            }
            return;
        }
        Username name = usernameService.username(username);
        if (configured) {
            checkConfiguredPassword(name);
        }
        String plain = configured
                ? password
                : oneTimePasswordService.generate(
                        Math.max(OneTimePasswordService.DEFAULT_LENGTH, passwordPolicyService.minLength()));
        User admin = new User(
                userChangeService.newId(),
                name,
                passwordHasherPort.hash(plain),
                true,
                !configured,
                0,
                Optional.empty(),
                Optional.empty(),
                null,
                null,
                Set.of(RoleId.ADMIN),
                new AnalysisLimits(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty()),
                null);
        try {
            userRepositoryPort.save(admin);
        } catch (DuplicateKeyException e) {
            log.info("Another instance created the first admin at the same time", e);
            return;
        }
        if (configured) {
            log.info("First start: created the admin user \"{}\"", name.value());
        } else {
            log.warn(
                    "First start: created the admin user \"{}\" with the generated password {}. "
                            + "It is shown only this once; change it after the first login.",
                    name.value(),
                    plain);
        }
    }

    private void checkConfiguredPassword(Username name) {
        try {
            passwordPolicyService.check(password, name);
        } catch (IdentityException e) {
            throw new IllegalStateException("PLATFORM_ADMIN_PASSWORD breaks the password policy: "
                    + e.params().get("reasons")
                    + " (at least " + e.params().get("minLength") + " and at most "
                    + e.params().get("maxLength") + " characters, not a common password, not the username)."
                    + " Set another one, or leave it empty to get a generated password.");
        }
    }
}
