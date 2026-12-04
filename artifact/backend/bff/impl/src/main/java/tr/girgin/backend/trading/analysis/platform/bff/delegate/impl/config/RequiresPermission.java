package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.config;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Permission;

// The caller needs any one of the permissions, not all of them.
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequiresPermission {

    Permission[] value();
}
