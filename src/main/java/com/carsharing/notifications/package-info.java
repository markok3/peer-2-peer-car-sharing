/**
 * Notifications: tells renters and hosts, by email and text message (SMS), what happened to their account or
 * booking, and proves that a person controls a phone number.
 * <p>
 * Stateless: no tables and no copies of anyone's data. It listens to the events of Renters, Hosts, Listing, Booking,
 * Reviews, Support and Damage claims, which carry only ids, and looks the recipient up by id when it sends, through its {@code IRecipientDirectory} port.
 * The adapter behind that port is an anticorruption layer over the owners of the accounts ({@code RenterContacts},
 * {@code HostContacts}); when those modules become services, a REST client replaces it.
 * <p>
 * Its own API (root package): {@link com.carsharing.notifications.IEmailSender} with the
 * {@link com.carsharing.notifications.EmailTemplate}s, and {@link com.carsharing.notifications.IPhoneVerification}.
 * Providers sit behind internal interfaces and are chosen by configuration: email (log, SMTP, SendGrid), SMS
 * (log, Twilio) and phone verification (fake, Twilio Verify). Only {@code infrastructure.twilio} knows Twilio.
 * <p>
 * Retries come from the event publication registry: a listener that fails with a temporary error leaves its
 * publication incomplete, and it is handled again.
 */
@ApplicationModule(
        displayName = "Notifications",
        allowedDependencies = {"shared", "renters", "renters :: events", "hosts", "hosts :: events",
                "listing :: events", "booking :: events", "reviews :: events", "support", "support :: events",
                "claims :: events", "payments :: events"}
)
package com.carsharing.notifications;

import org.springframework.modulith.ApplicationModule;
