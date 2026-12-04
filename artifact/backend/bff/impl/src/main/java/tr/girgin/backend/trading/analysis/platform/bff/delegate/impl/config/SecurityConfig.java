package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.config;

import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.RegisterSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import tools.jackson.databind.json.JsonMapper;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.inbound.AuthenticatePort;

// ClassFanOutComplexity: the one place that wires the whole security chain.
@SuppressWarnings("checkstyle:ClassFanOutComplexity")
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // The repository, CSRF and session strategy beans are shared with the login endpoint, so a login
    // through it is stored and protected the way this chain expects.
    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository cookieCsrfTokenRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        cookieCsrfTokenRepository.setCookieCustomizer(
                cookie -> cookie.sameSite("Lax").path("/"));
        return cookieCsrfTokenRepository;
    }

    @Bean
    SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    SessionAuthenticationStrategy sessionAuthenticationStrategy(
            CsrfTokenRepository csrfTokenRepository, SessionRegistry sessionRegistry) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new CsrfAuthenticationStrategy(csrfTokenRepository),
                new RegisterSessionAuthenticationStrategy(sessionRegistry)));
    }

    @SuppressWarnings("checkstyle:ParameterNumber") // the chain's collaborators, injected by Spring
    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SecurityContextRepository securityContextRepository,
            CsrfTokenRepository csrfTokenRepository,
            SessionRegistry sessionRegistry,
            LoginAttemptLimiter loginAttemptLimiter,
            PublicRequestLimiter publicRequestLimiter,
            SessionAuthorities sessionAuthorities,
            AuthenticatePort authenticatePort,
            JsonMapper jsonMapper)
            throws Exception {
        ApiErrorWriter writer = new ApiErrorWriter(jsonMapper);
        http.logout(AbstractHttpConfigurer::disable)
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                // No limit of sessions per user: the registry is there to end the other sessions on demand.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionConcurrency(concurrency -> concurrency
                                .maximumSessions(-1)
                                .sessionRegistry(sessionRegistry)
                                .expiredSessionStrategy(new ExpiredSessionStrategy(writer))))
                .exceptionHandling(
                        handling -> handling.authenticationEntryPoint(new ApiAuthenticationEntryPoint(writer))
                                .accessDeniedHandler(new ApiAccessDeniedHandler(writer)));
        http.csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))
                // A blocked address is turned away before any other work.
                .addFilterBefore(new LoginRateLimitFilter(loginAttemptLimiter, writer), CsrfFilter.class)
                .addFilterBefore(new PublicRateLimitFilter(publicRequestLimiter, writer), CsrfFilter.class)
                .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
                .addFilterBefore(
                        new RoleAuthoritiesRefreshFilter(
                                sessionAuthorities, authenticatePort, securityContextRepository),
                        AuthorizationFilter.class)
                .addFilterAfter(new PasswordChangeRequiredFilter(writer), AuthorizationFilter.class)
                .authorizeHttpRequests(this::authorizeApi);
        return http.build();
    }

    // An endpoint's permission is the @RequiresPermission on its delegate method, not a rule here.
    private void authorizeApi(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests
                // An ASYNC dispatch continues a request that was authorized when it
                // started (an event stream closed by its session's end): it must pass,
                // or the entry point would write a 401 onto a committed response.
                .dispatcherTypeMatchers(DispatcherType.ASYNC)
                .permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/logout")
                .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/me")
                .permitAll()
                .requestMatchers("/api/openapi", "/api/openapi.yaml", "/api/openapi/**", "/actuator/**")
                .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/public/**")
                .permitAll()
                // Every user changes their own password: that route needs only the session.
                .requestMatchers("/api/**")
                .authenticated()
                .anyRequest()
                .permitAll();
    }
}
