package com.carsharing.messaging.application.service;

import com.carsharing.messaging.application.dto.RealtimeTicketResponse;
import com.carsharing.shared.security.AuthenticatedUser;

/** Issues the single-use ticket a logged-in renter or host presents in the WebSocket CONNECT frame. */
public interface IRealtimeTicketService {

    RealtimeTicketResponse issue(AuthenticatedUser user);
}
