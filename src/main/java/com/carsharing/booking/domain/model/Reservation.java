package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.BaseEntity;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Entity inside the {@link CarCalendar} aggregate: a period on a car's calendar held by a booking.
 * Identified by the booking's id. Released reservations are kept for history but no longer block the dates.
 * Only the calendar creates and changes reservations.
 * <p>
 * Persisted in {@code booking.calendar_reservations}.
 */
@Entity
@Table(name = "calendar_reservations", schema = "booking")
@Audited
@AuditTable(value = "calendar_reservations_aud", schema = "booking")
@SQLDelete(sql = "UPDATE booking.calendar_reservations SET deleted = true, deleted_at = now() WHERE booking_id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Reservation extends BaseEntity {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "booking_id"))
    private BookingId bookingId;

    /**
     * The calendar this reservation belongs to, by id (the {@code listing_id} foreign key). An id, not an object
     * reference, so the entity never points back at its aggregate root.
     */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "listing_id", updatable = false))
    private ListingId listingId;

    @Embedded
    private DateRange period;

    private boolean active;

    private Reservation(ListingId listingId, BookingId bookingId, DateRange period) {
        this.listingId = Guard.notNull(listingId, "listingId");
        this.bookingId = Guard.notNull(bookingId, "bookingId");
        this.period = Guard.notNull(period, "period");
        this.active = true;
    }

    static Reservation hold(ListingId listingId, BookingId bookingId, DateRange period) {
        return new Reservation(listingId, bookingId, period);
    }

    void release() {
        this.active = false;
    }

    /**
     * The trip ends earlier: the reservation now runs to {@code returnDate}. Never made longer, never empty; the same
     * day again changes nothing.
     */
    void shortenTo(LocalDate returnDate) {
        if (returnDate.isAfter(period.startDate()) && returnDate.isBefore(period.endDate())) {
            this.period = DateRange.of(period.startDate(), returnDate);
        }
    }

    public boolean blocks(DateRange other) {
        return active && period.overlaps(other);
    }

    @Override
    public BookingId getId() {
        return bookingId;
    }
}
