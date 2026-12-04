package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.config;

import org.springframework.aop.Advisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

@Configuration
@EnableMethodSecurity(prePostEnabled = false)
// HideUtilityClassConstructor: the only method is the static @Bean method below.
@SuppressWarnings("checkstyle:HideUtilityClassConstructor")
public class MethodSecurityConfig {

    // TAP-D7: Spring requires a static @Bean method for an infrastructure bean (it is created before this
    // configuration).
    @SuppressWarnings("checkstyle:TAP-D7")
    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor requiresPermissionAdvisor() {
        return new AuthorizationManagerBeforeMethodInterceptor(
                new AnnotationMatchingPointcut(null, RequiresPermission.class, true),
                new RequiresPermissionAuthorizationManager());
    }
}
