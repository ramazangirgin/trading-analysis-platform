package tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.CreatedUserAccount;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserAccount;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;

// There is no hard delete: a user is disabled instead.
public interface ManageUsersPort {

    List<UserAccount> list();

    UserAccount get(UserId id);

    CreatedUserAccount create(String username, Set<RoleId> roleIds, Optional<String> password);

    // An empty argument leaves its part unchanged. Given limits replace all three stored values. A null
    // expectedVersion applies the change to what is stored.
    UserAccount update(
            UserId actor,
            UserId target,
            Optional<Set<RoleId>> roleIds,
            Optional<Boolean> enabled,
            Optional<AnalysisLimits> analysisLimits,
            Long expectedVersion);

    // Returns the generated password, empty when the admin entered one. Does not enable a disabled user.
    Optional<String> resetPassword(UserId target, Optional<String> password);
}
