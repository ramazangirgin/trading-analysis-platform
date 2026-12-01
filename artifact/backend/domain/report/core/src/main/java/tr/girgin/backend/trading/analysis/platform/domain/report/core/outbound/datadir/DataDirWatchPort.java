package tr.girgin.backend.trading.analysis.platform.domain.report.core.outbound.datadir;

public interface DataDirWatchPort {

    // onChange runs on a background thread. Bursts are passed on as they come; nothing is
    // coalesced here.
    AutoCloseable watch(Runnable onChange);
}
