package tr.girgin.backend.trading.analysis.platform.domain.settings.core.outbound.secrets;

import java.util.Map;

/** Reads and writes the secrets files (dotenv): the platform's own, and read-only ones. */
public interface SecretStorePort {

    Map<String, String> readManaged();

    // The file gets owner-only permissions.
    void writeManaged(Map<String, String> secrets);

    // The files are merged in configuration order.
    Map<String, String> readExternal();
}
