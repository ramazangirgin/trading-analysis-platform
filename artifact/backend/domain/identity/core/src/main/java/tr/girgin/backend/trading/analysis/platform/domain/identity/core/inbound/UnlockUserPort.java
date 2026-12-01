package tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound;

import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;

public interface UnlockUserPort {

    // Unlocking a user that is not locked succeeds and changes nothing.
    void unlock(UserId id);
}
