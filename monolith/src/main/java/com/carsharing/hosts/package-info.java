/**
 * Hosts: the contractor side of the platform. A {@code HostAccount} belongs to one login of the Keycloak realm
 * {@code hosts} (its id is that user's {@code sub}). A host onboards as a contractor (profile photo, verified mobile
 * number, payout account, contractor agreement: the host steps of listing a first car) and only an
 * active host may list cars.
 * <p>
 * Fully separate from Renters: no shared account type, no events between them. Upstream of Listing; depends only on
 * the shared kernel and Media's events (to know which images a host uploaded). Verifying a mobile number is a generic
 * capability it uses directly (context map decisions v1): its own technical port {@code application.port.IPhoneVerification}
 * with the adapters in {@code infrastructure.verification} (fake, Twilio Verify), so Hosts never calls another
 * module to change state. Asks Balances only through its own port {@link com.carsharing.hosts.PayoutReadiness}.
 */
@ApplicationModule(displayName = "Hosts", allowedDependencies = {"shared", "media :: events"})
package com.carsharing.hosts;

import org.springframework.modulith.ApplicationModule;
