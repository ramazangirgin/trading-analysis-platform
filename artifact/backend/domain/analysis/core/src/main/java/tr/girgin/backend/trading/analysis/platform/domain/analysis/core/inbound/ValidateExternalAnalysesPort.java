package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.inbound;

import java.util.List;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.ExternalAnalysis;

public interface ValidateExternalAnalysesPort {

    void validate(List<ExternalAnalysis> externals);
}
