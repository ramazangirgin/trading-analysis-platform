package tr.girgin.backend.trading.analysis.platform.domain.analysis.adapter.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.adapter.persistence.entity.AnalysisEntity;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.adapter.persistence.entity.AnalysisIdEmbeddable;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisErrorCode;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSource;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisStatus;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;

interface AnalysisJpaRepository
        extends JpaRepository<AnalysisEntity, AnalysisIdEmbeddable>, JpaSpecificationExecutor<AnalysisEntity> {

    Optional<AnalysisEntity> findByExternalRef(String externalRef);

    List<AnalysisEntity> findByStatusIn(Collection<AnalysisStatus> statuses);

    List<AnalysisEntity> findByOwnerIsNull();

    @Query("""
            select a.createdAt from AnalysisEntity a
            where a.owner = :owner and a.source = :source and a.createdAt >= :from
              and (a.errorCode is null or a.errorCode not in :excludedErrorCodes)
            """)
    List<Instant> findCreationTimes(
            @Param("owner") OwnerId owner,
            @Param("source") AnalysisSource source,
            @Param("excludedErrorCodes") Collection<AnalysisErrorCode> excludedErrorCodes,
            @Param("from") Instant from);
}
