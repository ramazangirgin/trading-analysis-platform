package tr.girgin.backend.trading.analysis.platform.bff.controller.api;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tr.girgin.backend.trading.analysis.platform.bff.controller.api.model.ImportResultDto;

@RestController
@RequestMapping("/api/reports")
public class ReportsApiController {

    private final ReportsApiDelegate delegate;

    public ReportsApiController(ReportsApiDelegate delegate) {
        this.delegate = delegate;
    }

    @PostMapping("/rescan")
    public ImportResultDto rescan() {
        return delegate.rescan();
    }
}
