package com.carsharing.support.application.service;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.support.application.dto.AgentResponse;
import java.util.List;

/** Staff members known to support: linked on their first visit to the console, refreshed on every login. */
public interface ISupportAgentService {

    AgentResponse linkMe(AuthenticatedUser staff);

    List<AgentResponse> all();
}
