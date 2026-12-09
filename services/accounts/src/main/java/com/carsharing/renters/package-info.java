/**
 * Renters: the customer side of the platform. A {@code RenterAccount} belongs to one login of the Keycloak realm
 * {@code renters} (its id is that user's {@code sub}) and holds the driver's license that lets the renter book.
 * <p>
 * Fully separate from Hosts: no shared account type, no events between them. Someone who rents and hosts has two
 * unrelated logins and accounts. Upstream of Booking; depends on nothing but the shared kernel.
 */
@ApplicationModule(displayName = "Renters", allowedDependencies = "shared")
package com.carsharing.renters;

import org.springframework.modulith.ApplicationModule;
