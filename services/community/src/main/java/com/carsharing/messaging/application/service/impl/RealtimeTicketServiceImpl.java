package com.carsharing.messaging.application.service.impl;

import com.carsharing.messaging.application.config.MessagingProperties;
import com.carsharing.messaging.application.dto.RealtimeTicketResponse;
import com.carsharing.messaging.application.mapper.MessagingDtoMapper;
import com.carsharing.messaging.application.port.IRealtimePublisher;
import com.carsharing.messaging.application.port.IRealtimeTickets;
import com.carsharing.messaging.application.service.IRealtimeTicketService;
import com.carsharing.messaging.domain.model.Actor;
import com.carsharing.shared.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Issues WebSocket tickets to logged-in renters and hosts (see {@link IRealtimeTicketService}). */
@Service
@RequiredArgsConstructor
public class RealtimeTicketServiceImpl implements IRealtimeTicketService {

    private final IRealtimeTickets tickets;
    private final MessagingDtoMapper mapper;
    private final MessagingProperties properties;

    @Override
    public RealtimeTicketResponse issue(AuthenticatedUser user) {
        Actor actor = mapper.toActor(user);
        IRealtimeTickets.Ticket ticket = tickets.issue(actor.role(), actor.accountId(), properties.realtimeTicketTtl());
        return new RealtimeTicketResponse(ticket.value(), ticket.expiresAt(), IRealtimePublisher.USER_QUEUE);
    }
}
