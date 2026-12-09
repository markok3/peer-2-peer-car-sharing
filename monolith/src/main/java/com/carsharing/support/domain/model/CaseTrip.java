package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The trip a case is about, as Booking described it when the case was opened (a local copy, shown in lists; staff
 * see the trip as it is now in the case view).
 */
@Embeddable
public record CaseTrip(UUID bookingId, String carName, LocalDate startDate, LocalDate endDate, String status) {

    public CaseTrip {
        Guard.notNull(bookingId, "bookingId");
    }

    public static CaseTrip of(Trip trip) {
        return new CaseTrip(trip.bookingId(), trip.carName(), trip.startDate(), trip.endDate(), trip.status());
    }
}
