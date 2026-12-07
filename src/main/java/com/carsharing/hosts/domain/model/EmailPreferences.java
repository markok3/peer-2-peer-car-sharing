package com.carsharing.hosts.domain.model;

import jakarta.persistence.Embeddable;

/**
 * Which optional emails the host wants. Emails about the account and its security are always sent and have no
 * switch here; Notifications asks for these preferences when it sends (through {@code hosts.HostContacts}).
 *
 * @param tripUpdates   booking requests, confirmations, cancellations and trip reminders (on by default)
 * @param tipsAndOffers tips, news and offers (off by default: only with the host's consent)
 */
@Embeddable
public record EmailPreferences(boolean tripUpdates, boolean tipsAndOffers) {

    /** What a new account starts with. */
    public static EmailPreferences defaults() {
        return new EmailPreferences(true, false);
    }
}
