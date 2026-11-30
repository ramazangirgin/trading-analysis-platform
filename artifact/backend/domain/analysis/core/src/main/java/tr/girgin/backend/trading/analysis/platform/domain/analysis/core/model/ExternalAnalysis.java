package tr.girgin.backend.trading.analysis.platform.domain.analysis.core.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ExternalAnalysis(
        Origin origin,
        String ticker,
        LocalDate tradeDate,
        List<Analyst> analysts,
        Rating rating,
        // Null: the run never finished.
        String decision,
        // Run history entry that wrote the report files, when there is one; required for RUN_HISTORY.
        ExternalRun run,
        Instant finishedAt) {

    public enum Origin {
        // One record per ticker and date, because upstream overwrites the files.
        REPORT_FILES,
        // A run that left no report files (it failed or was stopped early); one record per run.
        RUN_HISTORY
    }
}
