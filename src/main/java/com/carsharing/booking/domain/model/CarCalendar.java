package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.AggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;

/**
 * Aggregate root: the reservation calendar of one listed car. All reservations of a car live here,
 * so "no two bookings overlap" is checked and enforced in a single transaction (with optimistic locking).
 * <p>
 * Booking's local copy of what it needs from Listing (host, daily price, bookable) is kept up to date
 * from Listing events.
 */
@Getter
public class CarCalendar extends AggregateRoot<ListingId> {

    private final ListingId listingId;
    private HostId hostId;
    private Money dailyPrice;
    private boolean bookable;
    private final List<Reservation> reservations;

    private CarCalendar(ListingId listingId, HostId hostId, Money dailyPrice, boolean bookable,
                        List<Reservation> reservations) {
        this.listingId = Guard.notNull(listingId, "listingId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.dailyPrice = Guard.notNull(dailyPrice, "dailyPrice");
        this.bookable = bookable;
        this.reservations = new ArrayList<>(reservations == null ? List.of() : reservations);
    }

    public static CarCalendar open(ListingId listingId, HostId hostId, Money dailyPrice) {
        return new CarCalendar(listingId, hostId, dailyPrice, true, List.of());
    }

    public static CarCalendar rehydrate(ListingId listingId, HostId hostId, Money dailyPrice, boolean bookable,
                                        List<Reservation> reservations) {
        return new CarCalendar(listingId, hostId, dailyPrice, bookable, reservations);
    }

    /**
     * The car was listed again: it can be booked at the given price.
     */
    public void reopen(HostId host, Money price) {
        this.hostId = Guard.notNull(host, "hostId");
        this.dailyPrice = Guard.notNull(price, "dailyPrice");
        this.bookable = true;
    }

    /**
     * The car was delisted: no new reservations. Existing ones stay.
     */
    public void close() {
        this.bookable = false;
    }

    public void changeDailyPrice(Money price) {
        this.dailyPrice = Guard.notNull(price, "dailyPrice");
    }

    public boolean isAvailable(DateRange period) {
        return bookable && reservations.stream().noneMatch(reservation -> reservation.blocks(period));
    }

    /**
     * Holds the period for a booking and returns its total price.
     */
    public Money reserve(BookingId bookingId, DateRange period, LocalDate today) {
        if (!bookable) {
            throw new BusinessRuleViolationException("This car is not available for booking");
        }
        if (period.startDate().isBefore(today)) {
            throw new BusinessRuleViolationException("A booking cannot start in the past");
        }
        if (!isAvailable(period)) {
            throw new BusinessRuleViolationException("The car is already booked for some of these dates");
        }
        reservations.add(Reservation.hold(bookingId, period));
        return dailyPrice.times(period.days());
    }

    /**
     * Frees the dates held by a booking. Idempotent.
     */
    public void release(BookingId bookingId) {
        reservations.replaceAll(reservation -> reservation.bookingId().equals(bookingId)
                ? reservation.release()
                : reservation);
    }

    @Override
    public ListingId getId() {
        return listingId;
    }

    public List<Reservation> getReservations() {
        return List.copyOf(reservations);
    }
}
