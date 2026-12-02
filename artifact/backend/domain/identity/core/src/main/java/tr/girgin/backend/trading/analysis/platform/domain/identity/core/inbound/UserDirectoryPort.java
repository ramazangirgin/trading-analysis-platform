package tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;

public interface UserDirectoryPort {

    Optional<UserId> firstAdmin();

    Map<UserId, Username> usernames(Collection<UserId> ids);
}
