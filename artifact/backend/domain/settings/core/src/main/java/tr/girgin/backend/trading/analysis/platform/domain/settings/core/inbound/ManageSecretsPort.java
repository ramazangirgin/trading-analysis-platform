package tr.girgin.backend.trading.analysis.platform.domain.settings.core.inbound;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.settings.core.model.SecretStatus;

public interface ManageSecretsPort {

    // A name set in several places is reported once, as the runner sees it.
    List<SecretStatus> listSecrets();

    // Only provider keys and endpoints may be set.
    SecretStatus setSecret(String name, String value);

    // Read-only files are not touched.
    void removeSecret(String name);
}
