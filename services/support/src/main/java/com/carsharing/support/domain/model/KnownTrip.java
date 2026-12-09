package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import com.carsharing.support.domain.enums.KnownTripStatus;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Support's local copy of a booked trip (migration step 7, D4): whose it is, the car, the days and where it stands.
 * Filled only from Booking's events, so Support never asks Booking; cases about a trip and the housekeeping job's
 * priority check read it through {@code ITripDirectory}. Persisted in {@code support.trips}.
 * <p>
 * Booking's events can arrive more than once and out of order: every event carries the trip's facts, the status only
 * moves forward ({@link KnownTripStatus}), and the return day of {@code TripEndedEarly} wins over the booked one.
 */
@Entity
@Table(name = "trips", schema = "support")
@Audited
@AuditTable(value = "trips_aud", schema = "support")
@SQLDelete(sql = "UPDATE support.trips SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class KnownTrip extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private KnownTripId id;

    private UUID renterId;

    private UUID hostId;

    /** The car as the renter booked it; may be {@code null} on old bookings. */
    private String carName;

    private LocalDate startDate;

    private LocalDate endDate;

    /** {@code true} once {@code TripEndedEarly} set the day the trip really ended. */
    private boolean endedEarly;

    @Enumerated(EnumType.STRING)
    private KnownTripStatus status;

    private KnownTrip(KnownTripId id, UUID renterId, UUID hostId, String carName, LocalDate startDate,
                      LocalDate endDate, KnownTripStatus status) {
        this.id = Guard.notNull(id, "id");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.carName = carName;
        this.startDate = Guard.notNull(startDate, "startDate");
        this.endDate = Guard.notNull(endDate, "endDate");
        this.status = Guard.notNull(status, "status");
    }

    /** The first event Support hears about a booking opens its copy, whichever it is. */
    public static KnownTrip heardOf(KnownTripId id, UUID renterId, UUID hostId, String carName, LocalDate startDate,
                                    LocalDate endDate, KnownTripStatus status) {
        return new KnownTrip(id, renterId, hostId, carName, startDate, endDate, status);
    }

    /** A later event of the same booking: its status, if it comes later, and its days (unless the trip ended early). */
    public void heard(KnownTripStatus next, LocalDate start, LocalDate end) {
        if (status.isBefore(Guard.notNull(next, "next"))) {
            this.status = next;
        }
        if (!endedEarly) {
            this.startDate = Guard.notNull(start, "start");
            this.endDate = Guard.notNull(end, "end");
        }
    }

    /** {@code TripEndedEarly}: the trip ended on this day, earlier than booked. */
    public void endedEarlyOn(LocalDate returnDay) {
        this.endDate = Guard.notNull(returnDay, "returnDay");
        this.endedEarly = true;
    }

    /** {@code BookingCompleted} carries no dates. */
    public void completed() {
        if (status.isBefore(KnownTripStatus.COMPLETED)) {
            this.status = KnownTripStatus.COMPLETED;
        }
    }

    /** Support's view of the trip. */
    public Trip asTrip() {
        return new Trip(id.value(), renterId, hostId, carName, startDate, endDate, status.name());
    }

    @Override
    public KnownTripId getId() {
        return id;
    }
}
