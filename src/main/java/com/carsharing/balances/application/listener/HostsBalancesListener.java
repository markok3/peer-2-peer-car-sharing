package com.carsharing.balances.application.listener;

import com.carsharing.balances.application.service.IPayoutHostService;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.hosts.events.HostEmailChanged;
import com.carsharing.hosts.events.HostRegistered;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Keeps Balances' local copy of each host's email from Hosts' events (context map decisions v1: Hosts is upstream, so
 * Balances listens and never asks back through {@code hosts.HostContacts}).
 */
@Component
@RequiredArgsConstructor
public class HostsBalancesListener {

    private final IPayoutHostService payoutHosts;

    @ApplicationModuleListener
    void on(HostRegistered event) {
        payoutHosts.emailReported(new HostId(event.hostId()), event.email(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(HostEmailChanged event) {
        payoutHosts.emailReported(new HostId(event.hostId()), event.newEmail(), event.occurredAt());
    }
}
