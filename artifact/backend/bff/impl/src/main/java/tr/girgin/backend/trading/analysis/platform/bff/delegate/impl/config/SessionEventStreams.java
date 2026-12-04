package tr.girgin.backend.trading.analysis.platform.bff.delegate.impl.config;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.context.event.EventListener;
import org.springframework.security.web.session.HttpSessionDestroyedEvent;
import org.springframework.security.web.session.HttpSessionIdChangedEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// A session that is only marked expired, as a password change marks the user's other sessions, never
// makes another request to be invalidated on, so the caller closes its streams directly.
@Component
public final class SessionEventStreams {

    private final ConcurrentMap<String, Set<SseEmitter>> streams = new ConcurrentHashMap<>();

    public void register(String sessionId, SseEmitter emitter) {
        streams.computeIfAbsent(sessionId, _ -> ConcurrentHashMap.newKeySet()).add(emitter);
        emitter.onCompletion(() -> remove(emitter));
        emitter.onTimeout(() -> remove(emitter));
        emitter.onError(_ -> remove(emitter));
    }

    // An emitter that completed before Spring MVC initialised it never runs the callbacks register()
    // adds, so its owner removes it by hand.
    public void unregister(SseEmitter emitter) {
        remove(emitter);
    }

    // No end event: the run may go on.
    public void close(String sessionId) {
        Set<SseEmitter> emitters = streams.remove(sessionId);
        if (emitters != null) {
            emitters.forEach(SseEmitter::complete);
        }
    }

    @EventListener
    void onSessionDestroyed(HttpSessionDestroyedEvent event) {
        close(event.getId());
    }

    @EventListener
    void onSessionIdChanged(HttpSessionIdChangedEvent event) {
        Set<SseEmitter> emitters = streams.remove(event.getOldSessionId());
        if (emitters != null) {
            streams.computeIfAbsent(event.getNewSessionId(), _ -> ConcurrentHashMap.newKeySet())
                    .addAll(emitters);
        }
    }

    // Searches every set: the emitter's session ID may have changed since it registered.
    private void remove(SseEmitter emitter) {
        streams.keySet()
                .forEach(sessionId -> streams.computeIfPresent(sessionId, (_, emitters) -> {
                    emitters.remove(emitter);
                    return emitters.isEmpty() ? null : emitters;
                }));
    }
}
