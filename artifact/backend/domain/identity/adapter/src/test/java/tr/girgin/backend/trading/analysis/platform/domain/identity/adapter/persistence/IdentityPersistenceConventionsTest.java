package tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence;

import tr.girgin.backend.trading.analysis.platform.library.persistence.DomainPersistenceConventionsTest;

class IdentityPersistenceConventionsTest extends DomainPersistenceConventionsTest {

    IdentityPersistenceConventionsTest() {
        super(
                IdentityPersistenceConfiguration.class,
                IdentityPersistenceConfiguration.SCHEMA,
                dataSource -> new IdentityPersistenceConfiguration().identityFlyway(dataSource));
    }
}
