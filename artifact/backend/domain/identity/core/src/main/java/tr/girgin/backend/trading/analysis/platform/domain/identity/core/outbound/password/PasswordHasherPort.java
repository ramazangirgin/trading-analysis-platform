package tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.password;

import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.PasswordHash;

public interface PasswordHasherPort {

    PasswordHash hash(CharSequence rawPassword);

    boolean matches(CharSequence rawPassword, PasswordHash hash);

    boolean needsRehash(PasswordHash hash);
}
