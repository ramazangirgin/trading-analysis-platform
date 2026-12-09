package tr.girgin.backend.trading.analysis.platform.domain.sample.adapter.persistence;

import tr.girgin.backend.trading.analysis.platform.domain.sample.adapter.persistence.entity.SampleEntity;

public class JpaSampleRepositoryAdapter {

    public SampleEntity rename(SampleEntity entity, String name) {
        entity.setName(name);
        entity.setUpdatedAt(null);
        return entity;
    }
}
