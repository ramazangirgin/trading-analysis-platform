package tr.girgin.backend.trading.analysis.platform.domain.identity.core.service;

import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.config.AnalysisQuotaProperties;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityError;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.exception.IdentityException;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound.GetAnalysisLimitsPort;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.AnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.EffectiveAnalysisLimits;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.UserId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence.UserRepositoryPort;

@Service
@EnableConfigurationProperties(AnalysisQuotaProperties.class)
class AnalysisLimitsService implements GetAnalysisLimitsPort {

    private final UserRepositoryPort userRepositoryPort;
    private final EffectiveAnalysisLimits defaults;

    AnalysisLimitsService(UserRepositoryPort userRepositoryPort, AnalysisQuotaProperties analysisQuotaProperties) {
        this.userRepositoryPort = userRepositoryPort;
        int day = analysisQuotaProperties.defaultDay();
        int week = analysisQuotaProperties.defaultWeek();
        int month = analysisQuotaProperties.defaultMonth();
        if (!ordered(day, week, month)) {
            throw new IllegalArgumentException(
                    "platform.analysis.quota.default-day, -week, -month must satisfy 0 <= day <= week <= month but are "
                            + day + ", " + week + ", " + month);
        }
        this.defaults = new EffectiveAnalysisLimits(day, week, month);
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
                limits.day().orElse(defaults.day()),
                limits.week().orElse(defaults.week()),
                limits.month().orElse(defaults.month()));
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
