package com.carsharing.hosts.domain.model;

import jakarta.persistence.Embeddable;

/**
 * Which optional text messages (SMS) the host wants on their verified mobile number. Phone verification codes are
 * always sent and have no switch here; Notifications keeps a copy of them from
 * {@code HostContactDetailsChanged}.
 *
 * @param tripUpdates new booking requests, instant bookings, cancellations and trip reminders (on by default)
 */
@Embeddable
public record SmsPreferences(boolean tripUpdates) {

    /** What a new account starts with. */
    public static SmsPreferences defaults() {
        return new SmsPreferences(true);
    }
}
