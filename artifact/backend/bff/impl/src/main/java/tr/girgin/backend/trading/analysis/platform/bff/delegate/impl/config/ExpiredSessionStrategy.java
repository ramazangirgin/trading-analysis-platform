package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.session.SessionInformationExpiredEvent;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;

final class ExpiredSessionStrategy implements SessionInformationExpiredStrategy {

    private static final String API_PREFIX = "/api/";

    private final ApiErrorWriter writer;

    ExpiredSessionStrategy(ApiErrorWriter writer) {
        this.writer = writer;
    }

    @Override
    public void onExpiredSessionDetected(SessionInformationExpiredEvent event) throws IOException {
        HttpServletRequest request = event.getRequest();
        HttpServletResponse response = event.getResponse();
        if (request.getServletPath().startsWith(API_PREFIX)) {
            writer.write(response, HttpStatus.UNAUTHORIZED, ApiAuthenticationEntryPoint.ERROR_CODE, "Session ended");
            return;
        }
        // The concurrency filter has logged the session out already: the repeated request arrives without a
        // session and gets the static UI, so a page or script of the SPA still loads and the SPA goes to login.
        String query = request.getQueryString();
        response.sendRedirect(request.getRequestURI() + (query == null ? "" : "?" + query));
    }
}
