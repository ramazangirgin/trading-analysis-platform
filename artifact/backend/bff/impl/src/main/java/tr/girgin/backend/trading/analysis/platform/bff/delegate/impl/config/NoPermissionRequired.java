package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.config;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// No runtime effect: MethodSecurityConfig matches RequiresPermission only. It makes each exception to
// TAP-A1 visible, and the value is the reason.
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface NoPermissionRequired {

    String value();
}
