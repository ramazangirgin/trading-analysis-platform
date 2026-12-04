package tr.girgin.backend.trading.analysis.platform.domain.report.core.inbound;

public interface WatchDataDirPort {

    // onSettled runs on a background thread, once the data dir has been quiet for a moment
    // after a change or has kept changing for a while.
    AutoCloseable watch(Runnable onSettled);
}
