package com.carsharing.inspections.domain.model;

import com.carsharing.inspections.domain.enums.InspectionStage;
import com.carsharing.inspections.domain.enums.TripStatus;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import java.time.LocalDate;

/**
 * Trip inspections' view of a booked trip, as Booking reports it right now (not persisted): whose it is, its days
 * and where it is. Decides when its car may be inspected.
 *
 * @param listingId the car (Listing's id)
 * @param startDate the pick-up day
 * @param endDate   the return day
 * @param delivery  delivery v1: {@code ADDRESS} or {@code AIRPORT} when the host brought the car, otherwise
 *                  {@code null}; the renter then marks where they left it at check-out
 * @param checkOutFrom  the first day the check-out opens, as Booking decides it: the return day (the pick-up day while
 *                      Booking's development setting same-day return is on)
 */
public record Trip(BookingId bookingId, ListingId listingId, RenterId renterId, HostId hostId, LocalDate startDate, LocalDate endDate,
                   TripStatus status, String delivery, LocalDate checkOutFrom) {

    public Trip {
        Guard.notNull(bookingId, "bookingId");
        Guard.notNull(listingId, "listingId");
        Guard.notNull(renterId, "renterId");
        Guard.notNull(hostId, "hostId");
        Guard.notNull(startDate, "startDate");
        Guard.notNull(endDate, "endDate");
        Guard.notNull(status, "status");
        Guard.notNull(checkOutFrom, "checkOutFrom");
    }

    /**
     * Throws unless this renter may inspect the car now: the check-in from the pick-up day of a confirmed trip that
     * has not started, the check-out from the return day ({@code checkOutFrom}) of a trip under way. Only the trip's renter inspects.
     */
    public void ensureInspectableBy(RenterId actor, InspectionStage stage, LocalDate today) {
        if (!renterId.equals(actor)) {
            throw new ForbiddenOperationException("Only the renter of trip %s can inspect the car".formatted(bookingId));
        }
        switch (stage) {
            case CHECK_IN -> {
                if (status != TripStatus.UPCOMING) {
                    throw new BusinessRuleViolationException("The check-in is for a confirmed trip that has not "
                            + "started yet");
                }
                if (today.isBefore(startDate)) {
                    throw new BusinessRuleViolationException("You can check in from %s, the pick-up day"
                            .formatted(startDate));
                }
            }
            case CHECK_OUT -> {
                if (status != TripStatus.UNDER_WAY) {
                    throw new BusinessRuleViolationException("The check-out is for a trip under way");
                }
                if (today.isBefore(checkOutFrom)) {
                    throw new BusinessRuleViolationException("You can check out from %s, the return day"
                            .formatted(checkOutFrom));
                }
            }
        }
    }
}
