/**
 * Hosts: the contractor side of the platform. A {@code HostAccount} belongs to one login of the Keycloak realm
 * {@code hosts} (its id is that user's {@code sub}). A host onboards as a contractor (payout account, contractor
 * agreement) and only an active host may list cars.
 * <p>
 * Fully separate from Renters: no shared account type, no events between them. Upstream of Listing; depends on
 * nothing but the shared kernel.
 */
@ApplicationModule(displayName = "Hosts", allowedDependencies = "shared")
package com.carsharing.hosts;

import org.springframework.modulith.ApplicationModule;
