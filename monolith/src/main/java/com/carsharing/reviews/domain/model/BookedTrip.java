package com.carsharing.reviews.domain.model;

import com.carsharing.reviews.domain.enums.TripCopyStatus;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Reviews' local copy of a booked trip (migration step 6, D4): whose it is, which car and its return day. Filled only
 * from Booking's events ({@code BookingRequested}, {@code BookingConfirmed}, {@code TripEndedEarly},
 * {@code BookingCancelled}, {@code BookingCompleted}), so Reviews never asks Booking. Persisted in
 * {@code reviews.trips}.
 * <p>
 * Booking's events can arrive more than once and out of order. Every event carries who and which car; the return day
 * comes from the booking events and {@code TripEndedEarly} (which wins: the trip ended on that day), and the status
 * only moves forward.
 */
@Entity
@Table(name = "trips", schema = "reviews")
@Audited
@AuditTable(value = "trips_aud", schema = "reviews")
@SQLDelete(sql = "UPDATE reviews.trips SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class BookedTrip extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private BookingId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "listing_id"))
    private ListingId listingId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id"))
    private RenterId renterId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    /** The return day; {@code null} while only {@code BookingCompleted} (which has no dates) was heard. */
    private LocalDate endDate;

    /** {@code true} once {@code TripEndedEarly} set the day the trip really ended. */
    private boolean endedEarly;

    @Enumerated(EnumType.STRING)
    private TripCopyStatus status;

    /** The car as the renter booked it; may be {@code null} on old bookings. */
    private String carName;

    private BookedTrip(BookingId id, ListingId listingId, RenterId renterId, HostId hostId, String carName) {
        this.id = Guard.notNull(id, "id");
        this.listingId = Guard.notNull(listingId, "listingId");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.carName = carName;
        this.status = TripCopyStatus.BOOKED;
    }

    /** The first event Reviews hears about a booking opens its copy, whichever it is. */
    public static BookedTrip heardOf(BookingId id, ListingId listingId, RenterId renterId, HostId hostId,
                                     String carName) {
        return new BookedTrip(id, listingId, renterId, hostId, carName);
    }

    /** {@code BookingRequested}, {@code BookingConfirmed}, {@code BookingCancelled}: the booked return day. */
    public void booked(LocalDate returnDay) {
        if (!endedEarly) {
            this.endDate = Guard.notNull(returnDay, "returnDay");
        }
    }

    /** {@code TripEndedEarly}: the trip ended on this day, earlier than booked. */
    public void endedEarlyOn(LocalDate returnDay) {
        this.endDate = Guard.notNull(returnDay, "returnDay");
        this.endedEarly = true;
    }

    /** {@code BookingCancelled}. A completed trip stays completed. */
    public void cancelled() {
        if (status == TripCopyStatus.BOOKED) {
            this.status = TripCopyStatus.CANCELLED;
        }
    }

    /** {@code BookingCompleted}. */
    public void completed() {
        this.status = TripCopyStatus.COMPLETED;
    }

    /** Reviews' view of the trip, once its return day is known. */
    public Optional<Trip> asTrip() {
        if (Objects.isNull(endDate)) {
            return Optional.empty();
        }
        return Optional.of(new Trip(id, listingId, renterId, hostId, endDate, status == TripCopyStatus.COMPLETED,
                carName));
    }

    @Override
    public BookingId getId() {
        return id;
    }
}
