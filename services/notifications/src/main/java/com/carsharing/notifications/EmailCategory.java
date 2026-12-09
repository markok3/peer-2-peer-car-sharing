package com.carsharing.notifications;

/**
 * What an email is about, which decides whether the person can turn it off. Account and security emails are always
 * sent; the others follow the account's email preferences (kept by Renters and Hosts).
 */
public enum EmailCategory {
    /** Welcome, license checks, activation, suspension: always sent. */
    ACCOUNT,
    /** Booking requests, confirmations, cancellations and trips. */
    TRIP_UPDATES,
    /** Tips, news and offers: only with consent. */
    TIPS_AND_OFFERS
}
