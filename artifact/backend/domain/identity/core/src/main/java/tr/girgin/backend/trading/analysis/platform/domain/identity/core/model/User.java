package tr.girgin.backend.trading.analysis.platform.domain.identity.core.model;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

// createdAt, updatedAt and version are set by persistence: null on a user the core builds before its first save.
public record User(
        UserId id,
        Username username,
        PasswordHash passwordHash,
        boolean enabled,
        boolean mustChangePassword,
        int failedLoginCount,
        Optional<Instant> lockedUntil,
        Optional<Instant> lastLoginAt,
        @Nullable Instant createdAt,
        @Nullable Instant updatedAt,
        Set<RoleId> roleIds,
        AnalysisLimits analysisLimits,
        @Nullable Long version) {}
