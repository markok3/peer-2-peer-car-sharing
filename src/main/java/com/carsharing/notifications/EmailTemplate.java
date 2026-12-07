package com.carsharing.notifications;

import java.util.Set;

/**
 * The emails the platform sends. Each one is a plain-text file {@code notifications/email/<file>.txt} on the
 * classpath: the first line is {@code Subject: ...}, the rest is the body; {@code {name}} marks a placeholder.
 * Every template may use {@code {appUrl}} (the frontend's address, added automatically) and {@code {firstName}}
 * (added when Notifications sends to an account); the other placeholders listed here must be in the model.
 */
public enum EmailTemplate {

    WELCOME_RENTER("welcome-renter"),
    WELCOME_HOST("welcome-host"),
    HOST_ACTIVATED("host-activated"),
    DRIVER_LICENSE_VERIFIED("driver-license-verified", "licenseExpiresOn"),
    LICENSE_CHECK_RETRY("license-check-retry", "hint"),
    ACCOUNT_SUSPENDED("account-suspended"),
    BOOKING_CONFIRMED_RENTER("booking-confirmed-renter", "bookingId", "startDate", "endDate", "totalPrice"),
    BOOKING_CONFIRMED_HOST("booking-confirmed-host", "bookingId", "startDate", "endDate", "totalPrice"),
    BOOKING_CANCELLED("booking-cancelled", "bookingId", "startDate", "endDate", "cancelledBy"),
    BOOKING_COMPLETED("booking-completed", "bookingId");

    private final String file;
    private final Set<String> placeholders;

    EmailTemplate(String file, String... placeholders) {
        this.file = file;
        this.placeholders = Set.of(placeholders);
    }

    /** Classpath location of the template. */
    public String resource() {
        return "notifications/email/" + file + ".txt";
    }

    /** The values the model must contain (besides {@code appUrl}). */
    public Set<String> placeholders() {
        return placeholders;
    }
}
