package tr.girgin.backend.trading.analysis.platform.domain.identity.core.model;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record UserAccount(
        UserId id,
        Username username,
        List<Role> roles,
        boolean enabled,
        boolean mustChangePassword,
        // An expired lock reads as not locked.
        boolean locked,
        Optional<Instant> lockedUntil,
        Optional<Instant> lastLoginAt,
        Instant createdAt,
        Instant updatedAt,
        AnalysisLimits analysisLimits,
        EffectiveAnalysisLimits effectiveAnalysisLimits,
        Long version) {}
