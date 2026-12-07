package com.carsharing.balances.application.port;

import java.util.Optional;
import java.util.UUID;

/**
 * Balances' own port for what it needs to know about a host: the email the payout provider writes to. Implemented
 * by {@code infrastructure.hosts.HostContactsDirectory} over Hosts' open host service (a REST call after a split).
 */
public interface IHostDirectory {

    Optional<String> emailOf(UUID hostId);
}
