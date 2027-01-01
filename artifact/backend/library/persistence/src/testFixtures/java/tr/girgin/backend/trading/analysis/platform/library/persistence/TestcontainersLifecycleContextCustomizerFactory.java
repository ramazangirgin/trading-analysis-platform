package tr.girgin.backend.trading.analysis.platform.library.persistence;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.testcontainers.lifecycle.TestcontainersLifecycleApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;

public class TestcontainersLifecycleContextCustomizerFactory implements ContextCustomizerFactory {

    @Override
    public @Nullable ContextCustomizer createContextCustomizer(
            Class<?> testClass, List<ContextConfigurationAttributes> configAttributes) {
        if (!AnnotatedElementUtils.hasAnnotation(testClass, JpaAdapterTest.class)) {
            return null;
        }
        return new TestcontainersLifecycleContextCustomizer();
    }

    // Equal to every other instance, so the context cache is not split by it.
    private record TestcontainersLifecycleContextCustomizer() implements ContextCustomizer {

        @Override
        public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
            new TestcontainersLifecycleApplicationContextInitializer().initialize(context);
        }
    }
}
