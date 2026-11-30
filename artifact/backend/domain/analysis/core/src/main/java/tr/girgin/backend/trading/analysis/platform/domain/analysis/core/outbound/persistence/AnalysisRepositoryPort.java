package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.outbound.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.Analysis;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisFilter;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.AnalysisStatus;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.OwnerId;
import tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model.PartialAnalysisPage;

public interface AnalysisRepositoryPort {

    // The new record's version is null; the stored one starts at 0.
    void insert(Analysis analysis);

    // Writes only the run state and the visibility.
    Analysis update(Analysis analysis);

    // Unlike a platform run, an EXTERNAL record's spec follows the data dir, so it is rewritten whole.
    Analysis replaceImported(Analysis analysis);

    Optional<Analysis> findByExternalRef(String externalRef);

    Optional<Analysis> findById(AnalysisId id);

    // Newest first.
    List<Analysis> findAll(AnalysisFilter filter);

    // Newest first; page counts from 0.
    PartialAnalysisPage findPage(AnalysisFilter filter, int page, int size);

    List<Analysis> findByStatusIn(Collection<AnalysisStatus> statuses);

    // Raises the version of each record it changes; returns how many.
    int assignOwnerWhereMissing(OwnerId owner);
}
