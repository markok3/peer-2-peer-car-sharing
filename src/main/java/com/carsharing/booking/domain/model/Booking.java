package com.carsharing.booking.domain.model;

import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.shared.domain.AggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;

/**
 * Aggregate root: a renter's booking of a car for a period, with the price agreed at booking time.
 * <p>
 * Rules: only the renter or the host can see or cancel it; it can be cancelled only before it starts;
 * the host completes it once the car is back.
 */
@Getter
public class Booking extends AggregateRoot<BookingId> {

    private final BookingId id;
    private final ListingId listingId;
    private final RenterId renterId;
    private final HostId hostId;
    private final DateRange period;
    private final Money totalPrice;
    private BookingStatus status;

    private Booking(BookingId id, ListingId listingId, RenterId renterId, HostId hostId, DateRange period,
                    Money totalPrice, BookingStatus status) {
        this.id = Guard.notNull(id, "id");
        this.listingId = Guard.notNull(listingId, "listingId");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.period = Guard.notNull(period, "period");
        this.totalPrice = Guard.notNull(totalPrice, "totalPrice");
        this.status = Guard.notNull(status, "status");
    }

    /**
     * Created once the car's calendar has accepted the reservation.
     */
    public static Booking confirm(BookingId id, ListingId listingId, RenterId renterId, HostId hostId,
                                  DateRange period, Money totalPrice) {
        Booking booking = new Booking(id, listingId, renterId, hostId, period, totalPrice, BookingStatus.CONFIRMED);
        booking.registerEvent(BookingConfirmed.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                period.startDate(), period.endDate(), totalPrice));
        return booking;
    }

    public static Booking rehydrate(BookingId id, ListingId listingId, RenterId renterId, HostId hostId,
                                    DateRange period, Money totalPrice, BookingStatus status) {
        return new Booking(id, listingId, renterId, hostId, period, totalPrice, status);
    }

    public boolean involves(UUID accountId) {
        return renterId.value().equals(accountId) || hostId.value().equals(accountId);
    }

    public void ensureVisibleTo(UUID accountId) {
        if (!involves(accountId)) {
            throw new ForbiddenOperationException("Only the renter or the host can access booking " + id);
        }
    }

    public void cancel(UUID actor, LocalDate today) {
        ensureVisibleTo(actor);
        if (status != BookingStatus.CONFIRMED) {
            throw new BusinessRuleViolationException("Only a confirmed booking can be cancelled");
        }
        if (!today.isBefore(period.startDate())) {
            throw new BusinessRuleViolationException("A booking can only be cancelled before its start date");
        }
        this.status = BookingStatus.CANCELLED;
        registerEvent(BookingCancelled.of(id.value(), listingId.value(), actor, period.startDate(),
                period.endDate()));
    }

    public void complete(UUID actor, LocalDate today) {
        if (!hostId.value().equals(actor)) {
            throw new ForbiddenOperationException("Only the host can complete booking " + id);
        }
        if (status != BookingStatus.CONFIRMED) {
            throw new BusinessRuleViolationException("Only a confirmed booking can be completed");
        }
        if (today.isBefore(period.endDate())) {
            throw new BusinessRuleViolationException("A booking can only be completed on or after its end date");
        }
        this.status = BookingStatus.COMPLETED;
        registerEvent(BookingCompleted.of(id.value(), listingId.value(), renterId.value()));
    }
}
