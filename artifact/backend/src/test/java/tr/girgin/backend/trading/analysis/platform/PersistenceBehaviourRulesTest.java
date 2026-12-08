package tr.girgin.backend.trading.analysis.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.List;
import org.junit.jupiter.api.Test;

class PersistenceBehaviourRulesTest {

    private static final JavaClasses SAMPLE =
            new ClassFileImporter().importPackages("tr.girgin.backend.trading.analysis.platform.domain.sample");

    @Test
    void anEntityMayOnlyHoldAccessorsOverridesAndCallbacks() {
        assertThat(violations(PersistenceArchitectureTest.entities_hold_only_state))
                .hasSize(3)
                .anySatisfy(violation -> assertThat(violation).contains("SampleEntity.<init>("))
                .anySatisfy(violation -> assertThat(violation).contains("SampleEntity.copyOnto("))
                .anySatisfy(violation -> assertThat(violation).contains("SampleEntity.setTitle("));
    }

    @Test
    void anAdapterMaySetOnlyAuditFieldsOfAnEntity() {
        assertThat(violations(PersistenceArchitectureTest.persistence_adapters_write_entities_only_through_mappers))
                .hasSize(1)
                .allSatisfy(violation -> assertThat(violation).contains("SampleEntity.setName("));
    }

    private static List<String> violations(ArchRule rule) {
        return rule.evaluate(SAMPLE).getFailureReport().getDetails();
    }
}
