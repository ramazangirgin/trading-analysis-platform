package tr.girgin.backend.trading.analysis.platform.domain.identity.core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("platform.analysis.quota")
public record AnalysisQuotaProperties(
        @DefaultValue("1") int defaultDay,
        @DefaultValue("3") int defaultWeek,
        @DefaultValue("10") int defaultMonth) {}
