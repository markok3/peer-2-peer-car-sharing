package com.carsharing.balances.application.service;

import com.carsharing.balances.domain.model.HostId;
import java.time.Instant;

/**
 * Keeps Balances' local copy of hosts ({@code PayoutHost}) in step with Hosts' events (context map decisions v1). Used
 * only by {@code HostsBalancesListener}; idempotent, because an event can be delivered more than once.
 */
public interface IPayoutHostService {

    /** Hosts reported this email for the host at {@code asOf} (registration or a confirmed change). */
    void emailReported(HostId hostId, String email, Instant asOf);
}
