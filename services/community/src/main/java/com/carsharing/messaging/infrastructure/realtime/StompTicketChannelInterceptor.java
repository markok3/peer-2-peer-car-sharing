package com.carsharing.messaging.infrastructure.realtime;

import com.carsharing.messaging.application.port.IRealtimePublisher;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * Secures the STOMP frames coming from browsers:
 * <ul>
 *   <li>{@code CONNECT} must carry a valid, unused ticket in the {@code ticket} header (issued by
 *       {@code POST /api/v1/messaging/realtime-tickets} to a logged-in renter or host); it becomes the session's
 *       {@link RealtimePrincipal}. Otherwise the connection is refused with an ERROR frame.</li>
 *   <li>{@code SUBSCRIBE} only to {@link IRealtimePublisher#USER_QUEUE}, which Spring resolves to the caller's own
 *       sessions, so an account never receives another account's events.</li>
 *   <li>{@code SEND} is refused: commands go through the REST API (validated, audited); the socket only pushes.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class StompTicketChannelInterceptor implements ChannelInterceptor {

    static final String TICKET_HEADER = "ticket";

    private final InMemoryRealtimeTickets tickets;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (Objects.isNull(accessor) || Objects.isNull(accessor.getCommand())) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            RealtimePrincipal principal = tickets.redeem(accessor.getFirstNativeHeader(TICKET_HEADER))
                    .orElseThrow(() -> new MessagingException("Not authenticated: get a new ticket and reconnect"));
            accessor.setUser(principal);
        } else if (command == StompCommand.SUBSCRIBE) {
            requireUser(accessor);
            if (!IRealtimePublisher.USER_QUEUE.equals(accessor.getDestination())) {
                throw new MessagingException("You can only subscribe to " + IRealtimePublisher.USER_QUEUE);
            }
        } else if (command == StompCommand.SEND) {
            throw new MessagingException("Sending over the WebSocket is not supported; use the REST API");
        }
        return message;
    }

    private static void requireUser(StompHeaderAccessor accessor) {
        if (!(accessor.getUser() instanceof RealtimePrincipal)) {
            throw new MessagingException("Not authenticated");
        }
    }
}
