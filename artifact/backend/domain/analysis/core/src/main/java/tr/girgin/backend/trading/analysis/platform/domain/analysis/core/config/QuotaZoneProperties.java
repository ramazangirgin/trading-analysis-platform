package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.config;

import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("platform.analysis.quota")
public record QuotaZoneProperties(@DefaultValue("UTC") ZoneId zone) {}
