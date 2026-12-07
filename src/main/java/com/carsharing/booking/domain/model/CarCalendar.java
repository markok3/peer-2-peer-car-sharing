package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

/**
 * Aggregate root: the reservation calendar of one listed car. All reservations of a car live here,
 * so "no two bookings overlap" is checked and enforced in a single transaction (with optimistic locking).
 * <p>
 * Booking's local copy of what it needs from Listing (host, daily price, bookable) is kept up to date
 * from Listing events.
 * <p>
 * Also the persisted model (table {@code booking.car_calendars}). Its id is the
 * listing's id. The {@link Reservation} entities inside it are saved and loaded with it.
 */
@Entity
@Table(name = "car_calendars", schema = "booking")
@Audited
@AuditTable(value = "car_calendars_aud", schema = "booking")
@SQLDelete(sql = "UPDATE booking.car_calendars SET deleted = true, deleted_at = now() WHERE listing_id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class CarCalendar extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "listing_id"))
    private ListingId listingId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "daily_price_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "daily_price_currency"))
    private Money dailyPrice;

    private boolean bookable;

    /**
     * Reservations are never removed: released ones are kept with {@code active = false}.
     * Each reservation writes its own {@code listing_id}, so the join column is read-only here. The collection is not
     * audited on the calendar; every reservation row has its own history in {@code calendar_reservations_aud}.
     */
    @OneToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.EAGER)
    @JoinColumn(name = "listing_id", insertable = false, updatable = false)
    @OrderBy("period.startDate")
    @NotAudited
    private List<Reservation> reservations;

    private CarCalendar(ListingId listingId, HostId hostId, Money dailyPrice, boolean bookable) {
        this.listingId = Guard.notNull(listingId, "listingId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.dailyPrice = Guard.notNull(dailyPrice, "dailyPrice");
        this.bookable = bookable;
        this.reservations = new ArrayList<>();
    }

    public static CarCalendar open(ListingId listingId, HostId hostId, Money dailyPrice) {
        return new CarCalendar(listingId, hostId, dailyPrice, true);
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
        reservations.add(Reservation.hold(listingId, bookingId, period));
        return dailyPrice.times(period.days());
    }

    /**
     * Frees the dates held by a booking. Idempotent.
     */
    public void release(BookingId bookingId) {
        reservations.stream()
                .filter(reservation -> reservation.getBookingId().equals(bookingId))
                .forEach(Reservation::release);
    }

    @Override
    public ListingId getId() {
        return listingId;
    }

    public List<Reservation> getReservations() {
        return List.copyOf(reservations);
    }
}
