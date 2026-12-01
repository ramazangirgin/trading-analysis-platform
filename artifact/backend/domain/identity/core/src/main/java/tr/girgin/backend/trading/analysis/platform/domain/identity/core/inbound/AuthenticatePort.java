package tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound;

import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AuthenticatedUser;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;

public interface AuthenticatePort {

    // Every failure (invalid username, unknown, disabled or locked user, wrong password) is the same
    // BAD_CREDENTIALS with the same message and about the same response time, so a caller cannot tell
    // which it was; a locked account fails even with the right password.
    AuthenticatedUser authenticate(String username, CharSequence password);

    Optional<AuthenticatedUser> findActiveUser(UserId id);
}
