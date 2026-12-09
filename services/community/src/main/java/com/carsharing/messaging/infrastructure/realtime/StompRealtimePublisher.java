package com.carsharing.messaging.infrastructure.realtime;

import com.carsharing.messaging.application.dto.RealtimeEvent;
import com.carsharing.messaging.application.port.IRealtimePublisher;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/** Pushes events to an account's user queue through the STOMP broker (all its open sessions, none if offline). */
@Component
@RequiredArgsConstructor
public class StompRealtimePublisher implements IRealtimePublisher {

    private final SimpMessagingTemplate template;

    @Override
    public void publish(ParticipantRole role, UUID accountId, RealtimeEvent event) {
        template.convertAndSendToUser(RealtimePrincipal.nameOf(role, accountId), QUEUE, event);
    }
}
