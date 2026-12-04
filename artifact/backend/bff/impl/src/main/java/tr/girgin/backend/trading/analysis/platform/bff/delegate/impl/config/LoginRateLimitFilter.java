package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

final class LoginRateLimitFilter extends OncePerRequestFilter {

    static final String ERROR_CODE = "too_many_login_attempts";

    private static final String LOGIN_PATH = "/api/auth/login";

    private final LoginAttemptLimiter limiter;
    private final ApiErrorWriter writer;

    LoginRateLimitFilter(LoginAttemptLimiter limiter, ApiErrorWriter writer) {
        this.limiter = limiter;
        this.writer = writer;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod()) || !LOGIN_PATH.equals(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // Behind a reverse proxy on an internal address (the Caddy overlay), Tomcat replaces it with the
        // X-Forwarded-For client (server.forward-headers-strategy=native); from any other address
        // X-Forwarded-For is ignored, as any client can set it.
        String address = request.getRemoteAddr();
        // The attempt is counted before the login runs: a check followed by a count would let every login
        // in flight at the limit through.
        Optional<Duration> blocked = limiter.tryAcquire(address);
        if (blocked.isPresent()) {
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(seconds(blocked.get())));
            writer.write(
                    response,
                    HttpStatus.TOO_MANY_REQUESTS,
                    ERROR_CODE,
                    "Too many failed logins from this address, try again later");
            return;
        }
        boolean failed = false;
        try {
            chain.doFilter(request, response);
            failed = response.getStatus() == HttpStatus.UNAUTHORIZED.value();
        } finally {
            // Only a 401 (wrong password, unknown user, locked account) counts as a failure.
            if (!failed) {
                limiter.release(address);
            }
        }
    }

    private static long seconds(Duration duration) {
        long seconds = duration.getSeconds() + (duration.getNano() > 0 ? 1 : 0);
        return Math.max(1, seconds);
    }
}
