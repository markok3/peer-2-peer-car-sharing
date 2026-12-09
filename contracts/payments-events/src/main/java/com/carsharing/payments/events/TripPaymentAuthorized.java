package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The renter's bank holds the trip's price on their card; the renter can now book with
 * {@code paymentAuthorizationId = tripPaymentId}.
 *
 * @param amountMinor the held amount in the currency's smallest unit (cents)
 * @param expiresAt   until when the hold can be charged
 */
public record TripPaymentAuthorized(UUID eventId, Instant occurredAt, UUID tripPaymentId, UUID renterId,
                                    UUID listingId, long amountMinor, String currency, Instant expiresAt)
        implements DomainEvent {

    public static TripPaymentAuthorized of(UUID tripPaymentId, UUID renterId, UUID listingId, long amountMinor,
                                           String currency, Instant expiresAt) {
        return new TripPaymentAuthorized(UUID.randomUUID(), Instant.now(), tripPaymentId, renterId, listingId,
                amountMinor, currency, expiresAt);
    }
}
