package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.credentials;

import java.util.Map;

public interface CredentialsPort {

    // Provider API keys; never logged.
    Map<String, String> environment();
}
