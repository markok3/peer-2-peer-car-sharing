package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The renter was charged for a confirmed booking. Balances (slice 4) turns it into the host's earning.
 *
 * @param amountMinor the charged amount in the currency's smallest unit (cents)
 */
public record TripPaymentCaptured(UUID eventId, Instant occurredAt, UUID tripPaymentId, UUID bookingId,
                                  UUID renterId, UUID hostId, UUID listingId, LocalDate startDate, LocalDate endDate,
                                  long amountMinor, String currency, Instant capturedAt) implements DomainEvent {

    public static TripPaymentCaptured of(UUID tripPaymentId, UUID bookingId, UUID renterId, UUID hostId,
                                         UUID listingId, LocalDate startDate, LocalDate endDate, long amountMinor,
                                         String currency, Instant capturedAt) {
        return new TripPaymentCaptured(UUID.randomUUID(), Instant.now(), tripPaymentId, bookingId, renterId, hostId,
                listingId, startDate, endDate, amountMinor, currency, capturedAt);
    }
}
