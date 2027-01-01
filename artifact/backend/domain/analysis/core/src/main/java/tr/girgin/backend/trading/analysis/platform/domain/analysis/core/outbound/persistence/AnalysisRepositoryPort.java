package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisErrorCode;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisFilter;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisSource;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisStatus;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.PartialAnalysisPage;

public interface AnalysisRepositoryPort {

    // The new record's version is null; the stored one starts at 0.
    void insert(Analysis analysis);

    // Writes the whole record; its version must be the stored one.
    Analysis update(Analysis analysis);

    Optional<Analysis> findByExternalRef(String externalRef);

    Optional<Analysis> findById(AnalysisId id);

    // Newest first.
    List<Analysis> findAll(AnalysisFilter filter);

    // Newest first; page counts from 0.
    PartialAnalysisPage findPage(AnalysisFilter filter, int page, int size);

    List<Analysis> findByStatusIn(Collection<AnalysisStatus> statuses);

    List<Analysis> findWithoutOwner();

    // A run without an error code matches too; from is inclusive.
    List<Instant> findCreationTimes(
            OwnerId owner, AnalysisSource source, Set<AnalysisErrorCode> excludedErrorCodes, Instant from);
}
