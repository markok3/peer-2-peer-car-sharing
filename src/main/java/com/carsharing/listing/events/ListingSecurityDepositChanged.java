package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The host of an active listing changed the security deposit renters leave on their card (security deposit v1).
 * Only new bookings take it; booked trips keep the deposit they were booked with.
 *
 * @param securityDeposit {@code null} when the car no longer asks for a deposit
 */
@Externalized("carsharing.listing.listings::#{listingId()}")
public record ListingSecurityDepositChanged(UUID eventId, Instant occurredAt, UUID listingId, Money securityDeposit)
        implements DomainEvent {

    public static ListingSecurityDepositChanged of(UUID listingId, Money securityDeposit) {
        return new ListingSecurityDepositChanged(UUID.randomUUID(), Instant.now(), listingId, securityDeposit);
    }
}
