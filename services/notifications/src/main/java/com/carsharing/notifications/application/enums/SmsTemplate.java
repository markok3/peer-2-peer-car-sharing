package com.carsharing.notifications.application.enums;

import java.util.Set;

/**
 * The text messages (SMS) the platform sends. Each one is a plain-text file {@code notifications/sms/<file>.txt} on
 * the classpath with {@code {name}} placeholders; {@code {appUrl}} and {@code {firstName}} are added automatically,
 * the others listed here must be in the model.
 * <p>
 * All of them are trip updates: they go only to a verified mobile number whose owner kept trip texts on (Settings →
 * Notifications). Phone verification codes are not templates here; the verification provider sends them.
 * Keep texts short and in plain characters (no dashes like "–", no emoji): one SMS part holds 160 such characters,
 * but only 70 once a single other character is used, and every part is paid for.
 */
public enum SmsTemplate {

    BOOKING_REQUESTED_HOST("booking-requested-host", "bookingId", "renterFirstName", "carName", "startDate",
            "endDate", "responseDeadline"),
    BOOKING_CONFIRMED_HOST("booking-confirmed-host", "bookingId", "carName", "startDate", "endDate"),
    BOOKING_CANCELLED_BY_RENTER_HOST("booking-cancelled-by-renter-host", "carName", "startDate", "endDate"),
    PICK_UP_TOMORROW_HOST("pick-up-tomorrow-host", "bookingId", "carName"),
    RETURN_TOMORROW_HOST("return-tomorrow-host", "bookingId", "carName");

    private final String file;
    private final Set<String> placeholders;

    SmsTemplate(String file, String... placeholders) {
        this.file = file;
        this.placeholders = Set.of(placeholders);
    }

    /** Classpath location of the template. */
    public String resource() {
        return "notifications/sms/" + file + ".txt";
    }

    /** The values the model must contain (besides {@code appUrl} and {@code firstName}). */
    public Set<String> placeholders() {
        return placeholders;
    }
}
