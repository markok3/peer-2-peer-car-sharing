package com.carsharing.messaging.infrastructure.realtime;

import com.carsharing.messaging.application.port.IPresence;
import com.carsharing.messaging.application.port.PresenceChanged;
import com.carsharing.messaging.application.port.PresenceStatus;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Presence from live WebSocket sessions, in memory. An account is online while at least one of its sessions is open
 * (several tabs or devices count once); when the last one closes it is offline and "last seen" is now. A session
 * that disappears without closing is dropped when STOMP heartbeats stop (10 s). Only the change between online and
 * offline is published ({@link PresenceChanged}). Stays in memory, unlike the tickets (Redis): presence changes are
 * pushed through the in-memory STOMP broker, which reaches only this instance's sessions, so shared presence only
 * pays off together with a broker relay (several community replicas); then this moves to Redis with sessions that
 * expire unless refreshed, so a crashed replica can't leave accounts online.
 */
@Component
@RequiredArgsConstructor
public class InMemoryPresenceTracker implements IPresence {

    private final Map<String, Set<String>> sessionsByAccount = new ConcurrentHashMap<>();
    private final Map<String, Instant> lastSeen = new ConcurrentHashMap<>();
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Override
    public PresenceStatus statusOf(ParticipantRole role, UUID accountId) {
        String name = RealtimePrincipal.nameOf(role, accountId);
        Set<String> sessions = sessionsByAccount.get(name);
        boolean online = Objects.nonNull(sessions) && !sessions.isEmpty();
        return new PresenceStatus(online, online ? null : lastSeen.get(name));
    }

    @EventListener
    void on(SessionConnectedEvent event) {
        if (!(event.getUser() instanceof RealtimePrincipal principal)) {
            return;
        }
        String sessionId = sessionIdOf(event.getMessage().getHeaders().get("simpSessionId"));
        boolean[] cameOnline = {false};
        sessionsByAccount.compute(principal.getName(), (name, sessions) -> {
            Set<String> open = Objects.isNull(sessions) ? ConcurrentHashMap.newKeySet() : sessions;
            cameOnline[0] = open.isEmpty();
            open.add(sessionId);
            return open;
        });
        if (cameOnline[0]) {
            events.publishEvent(new PresenceChanged(principal.role(), principal.accountId(),
                    new PresenceStatus(true, null)));
        }
    }

    @EventListener
    void on(SessionDisconnectEvent event) {
        if (!(event.getUser() instanceof RealtimePrincipal principal)) {
            return;
        }
        boolean[] wentOffline = {false};
        Instant now = clock.instant();
        sessionsByAccount.computeIfPresent(principal.getName(), (name, sessions) -> {
            boolean removed = sessions.remove(event.getSessionId());
            wentOffline[0] = removed && sessions.isEmpty();
            if (wentOffline[0]) {
                lastSeen.put(name, now);
            }
            return sessions.isEmpty() ? null : sessions;
        });
        if (wentOffline[0]) {
            events.publishEvent(new PresenceChanged(principal.role(), principal.accountId(),
                    new PresenceStatus(false, now)));
        }
    }

    private static String sessionIdOf(Object header) {
        return Objects.requireNonNullElse(header, "unknown").toString();
    }
}
