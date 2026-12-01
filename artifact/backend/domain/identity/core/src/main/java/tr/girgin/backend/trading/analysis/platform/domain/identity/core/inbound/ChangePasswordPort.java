package tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AuthenticatedUser;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;

public interface ChangePasswordPort {

    // An unknown or disabled user fails with BAD_CREDENTIALS, so the caller can end their session.
    AuthenticatedUser changePassword(UserId id, CharSequence currentPassword, CharSequence newPassword);
}
