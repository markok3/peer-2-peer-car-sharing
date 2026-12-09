package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter was charged for a confirmed booking. Balances (slice 4) turns it into the host's earning.
 *
 * @param amountMinor the charged amount in the currency's smallest unit (cents)
 * @param carName     the car's name when the renter paid; may be {@code null}
 * @param chargeReference the charged money at the payment provider: an opaque token that only the provider adapters
 *                    understand (Balances hands it back to the provider as the source of the host's payout); may be
 *                    {@code null}
 */
@Externalized("carsharing.payments.trip-payments::#{tripPaymentId()}")
public record TripPaymentCaptured(UUID eventId, Instant occurredAt, UUID tripPaymentId, UUID bookingId,
                                  UUID renterId, UUID hostId, UUID listingId, LocalDate startDate, LocalDate endDate,
                                  long amountMinor, String currency, Instant capturedAt, String carName,
                                  String chargeReference)
        implements DomainEvent {

    public static TripPaymentCaptured of(UUID tripPaymentId, UUID bookingId, UUID renterId, UUID hostId,
                                         UUID listingId, LocalDate startDate, LocalDate endDate, long amountMinor,
                                         String currency, Instant capturedAt, String carName,
                                         String chargeReference) {
        return new TripPaymentCaptured(UUID.randomUUID(), Instant.now(), tripPaymentId, bookingId, renterId, hostId,
                listingId, startDate, endDate, amountMinor, currency, capturedAt, carName, chargeReference);
    }
}
