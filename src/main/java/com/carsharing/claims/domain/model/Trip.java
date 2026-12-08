package com.carsharing.claims.domain.model;

import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

/**
 * Damage claims' view of a trip as Booking reports it right now (not persisted).
 *
 * @param endDate   the return day
 * @param completed the renter ended the trip (returned the car)
 * @param carName   the car as the renter booked it; may be {@code null} on old bookings
 */
public record Trip(BookingId bookingId, ListingId listingId, RenterId renterId, HostId hostId, LocalDate startDate,
                   LocalDate endDate, boolean completed, String carName) {

    public Trip {
        Guard.notNull(bookingId, "bookingId");
        Guard.notNull(listingId, "listingId");
        Guard.notNull(renterId, "renterId");
        Guard.notNull(hostId, "hostId");
        Guard.notNull(startDate, "startDate");
        Guard.notNull(endDate, "endDate");
    }

    /** The last moment a claim can be filed: the filing window after the return day ends, in the trip's zone. */
    public Instant fileClaimBefore(Duration filingWindow, ZoneId zone) {
        return endDate.plusDays(1).atStartOfDay(zone).toInstant().plus(filingWindow);
    }

    /** Only the trip's host files a claim about it. */
    public void ensureHostedBy(HostId host) {
        if (!hostId.equals(host)) {
            throw new ForbiddenOperationException("Only the host of trip %s can file a claim about it"
                    .formatted(bookingId));
        }
    }

    /**
     * Why no claim can be filed about this trip now, if so: only once the car is back (Turo: within 24 hours of the
     * trip's end; we give hosts the filing window), and never after the window closed.
     */
    public Optional<String> whyNoClaim(Instant now, Duration filingWindow, ZoneId zone) {
        if (!completed) {
            return Optional.of("A claim can be filed only after the trip has ended");
        }
        if (!now.isBefore(fileClaimBefore(filingWindow, zone))) {
            return Optional.of("The time to file a claim for this trip has passed");
        }
        return Optional.empty();
    }

    /** The trip's host may file a claim about it now. */
    public void ensureClaimableBy(HostId host, Instant now, Duration filingWindow, ZoneId zone) {
        ensureHostedBy(host);
        whyNoClaim(now, filingWindow, zone).ifPresent(reason -> {
            throw new BusinessRuleViolationException(reason);
        });
    }
}
