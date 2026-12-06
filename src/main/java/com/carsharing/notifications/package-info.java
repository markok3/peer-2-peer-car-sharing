/**
 * Notifications: tells renters and hosts, by email, what happened to their account or booking.
 * <p>
 * Stateless: no tables and no copies of anyone's data. It listens to the events of Renters, Hosts and Booking,
 * which carry only ids, and looks the recipient up by id when it sends, through its {@code IRecipientDirectory} port.
 * The adapter behind that port is an anticorruption layer over the owners of the accounts ({@code RenterContacts},
 * {@code HostContacts}); when those modules become services, a REST client replaces it.
 * <p>
 * Its own API (root package): {@link com.carsharing.notifications.IEmailSender} with the
 * {@link com.carsharing.notifications.EmailTemplate}s, and {@link com.carsharing.notifications.IPhoneVerification}.
 * Providers (log, SMTP, SendGrid) sit behind an internal interface and are chosen by configuration.
 * <p>
 * Retries come from the event publication registry: a listener that fails with a temporary error leaves its
 * publication incomplete, and it is handled again.
 */
@ApplicationModule(
        displayName = "Notifications",
        allowedDependencies = {"shared", "renters", "renters :: events", "hosts", "hosts :: events",
                "booking :: events"}
)
package com.carsharing.notifications;

import org.springframework.modulith.ApplicationModule;
