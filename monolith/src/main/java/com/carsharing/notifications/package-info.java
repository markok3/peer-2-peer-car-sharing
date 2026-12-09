/**
 * Notifications: tells renters and hosts, by email and text message (SMS), what happened to their account or
 * booking. (Proving that a host controls a phone number moved to Hosts, context map decisions v1.)
 * <p>
 * It listens to the events of Renters, Hosts, Listing, Booking, Reviews, Support and Damage claims, which carry only
 * ids, and looks the recipient up by id when it sends, through its {@code IRecipientDirectory} port. Since migration
 * step 0b (docs/architecture/migration-step-0b-contact-copies-v1.md) it is no longer stateless: the adapter behind that
 * port reads Notifications' own copies (schema {@code notifications}), filled from the owners' contact snapshot events
 * ({@code RenterContactDetailsChanged}, {@code HostContactDetailsChanged}, {@code AgentContactDetailsChanged}), so it
 * asks no other module. A message whose recipient is not copied yet is sent again by {@code UndeliveredNotificationsJob}.
 * <p>
 * Its own API (root package): {@link com.carsharing.notifications.IEmailSender} with the
 * {@link com.carsharing.notifications.EmailTemplate}s. Providers sit behind internal interfaces and are chosen by
 * configuration: email (log, SMTP, SendGrid) and SMS (log, Twilio). Only {@code infrastructure.twilio} knows Twilio.
 * <p>
 * Retries come from the event publication registry: a listener that fails with a temporary error leaves its
 * publication incomplete, and it is handled again.
 */
@ApplicationModule(
        displayName = "Notifications",
        allowedDependencies = {"shared", "renters :: events", "hosts :: events",
                "listing :: events", "booking :: events", "reviews :: events", "support :: events",
                "claims :: events", "payments :: events"}
)
package com.carsharing.notifications;

import org.springframework.modulith.ApplicationModule;
