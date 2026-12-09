package com.carsharing.messaging.api.controller;

import com.carsharing.messaging.application.dto.RealtimeTicketResponse;
import com.carsharing.messaging.application.service.IRealtimeTicketService;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. A logged-in renter or host (access token) gets a single-use ticket for the WebSocket at {@code /ws}:
 * the STOMP CONNECT frame carries it in the {@code ticket} header.
 */
@RestController
@RequestMapping("/api/v1/messaging/realtime-tickets")
@RequiredArgsConstructor
public class RealtimeTicketController {

    private final IRealtimeTicketService ticketService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RealtimeTicketResponse issue(@CurrentAccount AuthenticatedUser user) {
        return ticketService.issue(user);
    }
}
