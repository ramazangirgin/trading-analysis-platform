package tr.girgin.backend.trading.analysis.platform.bff.controller.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.AnalysisQuotaDto;

@RestController
@RequestMapping("/api/me")
public class MeApiController {

    private final MeApiDelegate delegate;

    public MeApiController(MeApiDelegate delegate) {
        this.delegate = delegate;
    }

    @GetMapping("/analysis-quota")
    public AnalysisQuotaDto getAnalysisQuota() {
        return delegate.getAnalysisQuota();
    }
}
