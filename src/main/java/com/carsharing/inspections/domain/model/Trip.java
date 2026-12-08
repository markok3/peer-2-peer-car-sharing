package com.carsharing.inspections.domain.model;

import com.carsharing.inspections.domain.enums.InspectionStage;
import com.carsharing.inspections.domain.enums.TripStatus;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Trip inspections' local copy of a booked trip (context map decisions v1): whose it is, its days, where it is and
 * how the car reaches the renter. Filled only from Booking's published events (Booking is upstream, Customer/Supplier),
 * so opening an inspection never asks Booking. Decides when its car may be inspected. Persisted in
 * {@code inspections.trips}.
 * <p>
 * Booking's events can arrive more than once and out of order, so every event carries the trip's facts and the status
 * only moves forward ({@link TripStatus}: upcoming, under way, ended; a cancelled trip is never reopened).
 */
@Entity
@Table(name = "trips", schema = "inspections")
@Audited
@AuditTable(value = "trips_aud", schema = "inspections")
@SQLDelete(sql = "UPDATE inspections.trips SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Trip extends BaseAggregateRoot {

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

    /** The pick-up day. */
    private LocalDate startDate;

    /** The booked return day. */
    private LocalDate endDate;

    /** The earlier return day the host agreed to while the trip runs; {@code null} when there is none. */
    private LocalDate earlyReturnDate;

    @Enumerated(EnumType.STRING)
    private TripStatus status;

    /**
     * Delivery v1: {@code ADDRESS} or {@code AIRPORT} when the host brought the car, otherwise {@code null}; the renter
     * then marks where they left it at check-out.
     */
    private String delivery;

    private Trip(BookingId id, ListingId listingId, RenterId renterId, HostId hostId, LocalDate startDate,
                 LocalDate endDate) {
        this.id = Guard.notNull(id, "id");
        this.listingId = Guard.notNull(listingId, "listingId");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.startDate = Guard.notNull(startDate, "startDate");
        this.endDate = Guard.notNull(endDate, "endDate");
        this.status = TripStatus.UPCOMING;
    }

    /**
     * The first event Inspections hears about a trip opens its copy: usually {@code BookingConfirmed}, but any later
     * Booking event (which carries the same facts) opens it when it happens to arrive first.
     */
    public static Trip heardOf(BookingId id, ListingId listingId, RenterId renterId, HostId hostId,
                               LocalDate startDate, LocalDate endDate) {
        return new Trip(id, listingId, renterId, hostId, startDate, endDate);
    }

    /** {@code BookingConfirmed}: the only event that says how the car reaches the renter. */
    public void confirmed(String deliveryKind) {
        this.delivery = deliveryKind;
    }

    /** {@code TripStarted}. */
    public void started() {
        moveTo(TripStatus.UNDER_WAY);
    }

    /** {@code BookingCompleted}. */
    public void ended() {
        moveTo(TripStatus.ENDED);
    }

    /** {@code BookingCancelled}: nothing to inspect any more. A trip that already ended stays ended. */
    public void cancelled() {
        if (status != TripStatus.ENDED) {
            this.status = TripStatus.NOT_CONFIRMED;
        }
    }

    /** {@code EarlyReturnAccepted}: the host agreed that the car comes back on this earlier day. */
    public void returnsEarlyOn(LocalDate returnDate) {
        this.earlyReturnDate = Guard.notNull(returnDate, "returnDate");
    }

    /** {@code EarlyReturnMissed}: the agreed early day passed, the booked return day counts again. */
    public void earlyReturnMissed() {
        this.earlyReturnDate = null;
    }

    /** The day the car is due back: the agreed early return day, if any, otherwise the booked return day. */
    public LocalDate returnDay() {
        return Objects.requireNonNullElse(earlyReturnDate, endDate);
    }

    /**
     * The first day the check-out opens: the return day, or the pick-up day while the development setting same-day
     * return is on (the same setting Booking uses to let a trip end on its pick-up day).
     */
    public LocalDate checkOutFrom(boolean sameDayReturn) {
        return sameDayReturn ? startDate : returnDay();
    }

    /**
     * Throws unless this renter may inspect the car now: the check-in from the pick-up day of a confirmed trip that
     * has not started, the check-out from {@link #checkOutFrom} of a trip under way. Only the trip's renter inspects.
     */
    public void ensureInspectableBy(RenterId actor, InspectionStage stage, LocalDate today, boolean sameDayReturn) {
        if (!renterId.equals(actor)) {
            throw new ForbiddenOperationException("Only the renter of trip %s can inspect the car".formatted(id));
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
                LocalDate opensOn = checkOutFrom(sameDayReturn);
                if (today.isBefore(opensOn)) {
                    throw new BusinessRuleViolationException("You can check out from %s, the return day"
                            .formatted(opensOn));
                }
            }
        }
    }

    /** Statuses only move forward, so a late or repeated event never takes the trip back. */
    private void moveTo(TripStatus next) {
        if (status != TripStatus.NOT_CONFIRMED && next.ordinal() > status.ordinal()) {
            this.status = next;
        }
    }

    @Override
    public BookingId getId() {
        return id;
    }
}
