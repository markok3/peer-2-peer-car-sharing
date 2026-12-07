package com.carsharing.booking.domain.model;

import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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
 * Aggregate root: a renter's booking of a car for a period, with the price agreed at booking time.
 * <p>
 * Rules: only the renter or the host can see or cancel it; it can be cancelled only before it starts;
 * the host completes it once the car is back.
 * <p>
 * Also the persisted model (table {@code booking.bookings}). Listing, renter and
 * host are other aggregates, referenced by id only.
 */
@Entity
@Table(name = "bookings", schema = "booking")
@Audited
@AuditTable(value = "bookings_aud", schema = "booking")
@SQLDelete(sql = "UPDATE booking.bookings SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Booking extends BaseAggregateRoot {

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

    @Embedded
    private DateRange period;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "total_price_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "total_price_currency"))
    private Money totalPrice;

    @Enumerated(EnumType.STRING)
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
        registerEvent(BookingCancelled.of(id.value(), listingId.value(), renterId.value(), hostId.value(), actor,
                period.startDate(), period.endDate()));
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
