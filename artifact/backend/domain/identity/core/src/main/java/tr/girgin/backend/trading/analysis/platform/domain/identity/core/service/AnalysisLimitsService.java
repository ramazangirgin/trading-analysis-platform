package tr.girgin.backend.trading.analysis.platform.domain.identity.core.service;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityError;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityException;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound.GetAnalysisLimitsPort;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.EffectiveAnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence.UserRepositoryPort;

@Service
class AnalysisLimitsService implements GetAnalysisLimitsPort {

    private final UserRepositoryPort userRepositoryPort;
    private final EffectiveAnalysisLimits defaults;

    AnalysisLimitsService(
            UserRepositoryPort userRepositoryPort,
            @Value("${platform.analysis.quota.default-day:1}") int defaultDay,
            @Value("${platform.analysis.quota.default-week:3}") int defaultWeek,
            @Value("${platform.analysis.quota.default-month:10}") int defaultMonth) {
        this.userRepositoryPort = userRepositoryPort;
        if (!ordered(defaultDay, defaultWeek, defaultMonth)) {
            throw new IllegalArgumentException(
                    "platform.analysis.quota.default-day, -week, -month must satisfy 0 <= day <= week <= month but are "
                            + defaultDay + ", " + defaultWeek + ", " + defaultMonth);
        }
        this.defaults = new EffectiveAnalysisLimits(defaultDay, defaultWeek, defaultMonth);
    }

    @Override
    public EffectiveAnalysisLimits effective(UserId id) {
        return effective(userRepositoryPort
                .findById(id)
                .orElseThrow(() -> new IdentityException(
                        IdentityError.USER_NOT_FOUND, "User " + id.value() + " not found", Map.of("id", id.value())))
                .analysisLimits());
    }

    EffectiveAnalysisLimits effective(AnalysisLimits limits) {
        return new EffectiveAnalysisLimits(
                limits.day() == null ? defaults.day() : limits.day(),
                limits.week() == null ? defaults.week() : limits.week(),
                limits.month() == null ? defaults.month() : limits.month());
    }

    void validate(AnalysisLimits limits) {
        EffectiveAnalysisLimits effective = effective(limits);
        if (!ordered(effective.day(), effective.week(), effective.month())) {
            throw new IdentityException(
                    IdentityError.INVALID_LIMITS,
                    "The limits must satisfy 0 <= day <= week <= month but are " + effective.day() + ", "
                            + effective.week() + ", " + effective.month(),
                    Map.of("day", effective.day(), "week", effective.week(), "month", effective.month()));
        }
    }

    private boolean ordered(int day, int week, int month) {
        return 0 <= day && day <= week && week <= month;
    }
}
