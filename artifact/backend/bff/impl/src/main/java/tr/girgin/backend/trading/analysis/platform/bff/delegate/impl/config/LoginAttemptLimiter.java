package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// In memory like the sessions: a restart clears it. A login holds a slot while it runs and keeps it only when
// it fails, so a busy but honest host is not slowed down; more logins than the limit running at once from one
// address are still blocked, and their Retry-After can be longer than the time their slots are held.
// When MAX_TRACKED_ADDRESSES is reached, addresses without a failure in the window are dropped first, then the
// one whose latest failure is the oldest.
@Component
class LoginAttemptLimiter {

    static final int MAX_TRACKED_ADDRESSES = 10_000;
    static final int LOWEST_MAX_FAILED_ATTEMPTS = 1;
    static final int HIGHEST_MAX_FAILED_ATTEMPTS = 10_000;
    static final Duration LOWEST_WINDOW = Duration.ofMinutes(1);
    static final Duration HIGHEST_WINDOW = Duration.ofHours(24);

    private final Clock clock;
    private final int maxFailedAttempts;
    private final Duration window;
    // Every access goes through compute…, which guards the deque of its address.
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final Object evictionLock = new Object();

    LoginAttemptLimiter(
            Clock clock,
            @Value("${platform.login.ip-max-failed-attempts:20}") int maxFailedAttempts,
            @Value("${platform.login.ip-window:5m}") Duration window) {
        if (maxFailedAttempts < LOWEST_MAX_FAILED_ATTEMPTS || maxFailedAttempts > HIGHEST_MAX_FAILED_ATTEMPTS) {
            throw new IllegalArgumentException("platform.login.ip-max-failed-attempts must be between "
                    + LOWEST_MAX_FAILED_ATTEMPTS + " and " + HIGHEST_MAX_FAILED_ATTEMPTS + " but is "
                    + maxFailedAttempts);
        }
        if (window.compareTo(LOWEST_WINDOW) < 0 || window.compareTo(HIGHEST_WINDOW) > 0) {
            throw new IllegalArgumentException("platform.login.ip-window must be between " + LOWEST_WINDOW + " and "
                    + HIGHEST_WINDOW + " but is " + window);
        }
        this.clock = clock;
        this.maxFailedAttempts = maxFailedAttempts;
        this.window = window;
    }

    // For the tests: the filter uses tryAcquire.
    Optional<Duration> blockedFor(String address) {
        AtomicReference<Duration> blocked = new AtomicReference<>();
        Instant now = clock.instant();
        failures.computeIfPresent(address, (_, times) -> {
            prune(times, now);
            if (times.size() >= maxFailedAttempts) {
                blocked.set(Duration.between(now, times.peekFirst().plus(window)));
            }
            return times.isEmpty() ? null : times;
        });
        return Optional.ofNullable(blocked.get());
    }

    // Check and count in one atomic step, so logins in flight at the same time cannot all pass the check
    // before the first failure is recorded. Nothing is counted when the address is blocked.
    Optional<Duration> tryAcquire(String address) {
        if (failures.size() >= MAX_TRACKED_ADDRESSES && !failures.containsKey(address)) {
            makeRoom();
        }
        AtomicReference<Duration> blocked = new AtomicReference<>();
        Instant now = clock.instant();
        failures.compute(address, (_, times) -> {
            Deque<Instant> kept = times == null ? new ArrayDeque<>() : times;
            prune(kept, now);
            if (kept.size() >= maxFailedAttempts) {
                blocked.set(Duration.between(now, kept.peekFirst().plus(window)));
            } else {
                kept.addLast(now);
            }
            return kept;
        });
        return Optional.ofNullable(blocked.get());
    }

    void release(String address) {
        failures.computeIfPresent(address, (_, times) -> {
            times.pollLast();
            return times.isEmpty() ? null : times;
        });
    }

    int trackedAddresses() {
        return failures.size();
    }

    boolean isTracking(String address) {
        return failures.containsKey(address);
    }

    private void prune(Deque<Instant> times, Instant now) {
        Instant cutoff = now.minus(window);
        while (!times.isEmpty() && !times.peekFirst().isAfter(cutoff)) {
            times.removeFirst();
        }
    }

    private void makeRoom() {
        synchronized (evictionLock) {
            Instant now = clock.instant();
            for (String address : failures.keySet()) {
                failures.computeIfPresent(address, (_, times) -> {
                    prune(times, now);
                    return times.isEmpty() ? null : times;
                });
            }
            if (failures.size() < MAX_TRACKED_ADDRESSES) {
                return;
            }
            String oldest = null;
            Instant oldestFailure = null;
            for (String address : failures.keySet()) {
                Instant latest = latestFailure(address);
                if (latest != null && (oldestFailure == null || latest.isBefore(oldestFailure))) {
                    oldest = address;
                    oldestFailure = latest;
                }
            }
            if (oldest != null) {
                failures.remove(oldest);
            }
        }
    }

    private Instant latestFailure(String address) {
        AtomicReference<Instant> latest = new AtomicReference<>();
        failures.computeIfPresent(address, (_, times) -> {
            latest.set(times.peekLast());
            return times;
        });
        return latest.get();
    }
}
