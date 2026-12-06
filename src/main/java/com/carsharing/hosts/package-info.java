/**
 * Hosts: the contractor side of the platform. A {@code HostAccount} belongs to one login of the Keycloak realm
 * {@code hosts} (its id is that user's {@code sub}). A host onboards as a contractor (profile photo, verified mobile
 * number, driver's license, payout account, contractor agreement: the host steps of listing a first car) and only an
 * active host may list cars.
 * <p>
 * Fully separate from Renters: no shared account type, no events between them. Upstream of Listing; depends only on
 * the shared kernel and Media's events (to know which images a host uploaded). SMS codes go through its own port
 * {@link com.carsharing.hosts.HostPhoneVerifier}, which Notifications implements.
 */
@ApplicationModule(displayName = "Hosts", allowedDependencies = {"shared", "media :: events"})
package com.carsharing.hosts;

import org.springframework.modulith.ApplicationModule;
