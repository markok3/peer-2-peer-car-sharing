package com.carsharing.booking.domain.model;

import com.carsharing.booking.domain.enums.BookingMode;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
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

    /** How the car was booked: instantly, or as a request the host answers. {@code null} on bookings before plan v5. */
    @Enumerated(EnumType.STRING)
    private BookingMode bookingMode;

    /** When the renter booked or sent the request. {@code null} on bookings before plan v5. */
    private Instant placedAt;

    /** The car as it was when the renter booked, so the trip keeps it. {@code null} on bookings before plan v5. */
    @Embedded
    @AttributeOverride(name = "carName", column = @Column(name = "car_name"))
    @AttributeOverride(name = "thumbnailUrl", column = @Column(name = "car_thumbnail_url"))
    @AttributeOverride(name = "city", column = @Column(name = "car_city"))
    @AttributeOverride(name = "pickupAddress", column = @Column(name = "car_pickup_address"))
    private CarSummary carSummary;

    /** The renter's first name, for the host ("Bo wants to book"). {@code null} on bookings before plan v5. */
    private String renterFirstName;

    /** The daily price the trip was priced at. {@code null} on bookings before plan v5. */
    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "daily_price_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "daily_price_currency"))
    private Money dailyPrice;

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

    private static Booking place(BookingId id, CarCalendar car, RenterId renterId, String renterFirstName,
                                 DateRange period, Instant placedAt, BookingMode mode, BookingStatus status) {
        Booking booking = new Booking(id, car.getListingId(), renterId, car.getHostId(), period,
                car.priceOf(period), status);
        booking.bookingMode = mode;
        booking.placedAt = Guard.notNull(placedAt, "placedAt");
        booking.carSummary = car.getCarSummary();
        booking.renterFirstName = renterFirstName;
        booking.dailyPrice = car.getDailyPrice();
        return booking;
    }

    /**
     * An instant booking: created once the car's calendar has reserved the dates ({@link CarCalendar#reserve}),
     * confirmed at once.
     */
    public static Booking placeInstant(BookingId id, CarCalendar car, RenterId renterId, String renterFirstName,
                                       DateRange period, Instant placedAt) {
        Booking booking = place(id, car, renterId, renterFirstName, period, placedAt, BookingMode.INSTANT,
                BookingStatus.CONFIRMED);
        booking.registerConfirmed("INSTANT");
        return booking;
    }

    private void registerConfirmed(String confirmation) {
        registerEvent(BookingConfirmed.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                period.startDate(), period.endDate(), totalPrice, confirmation, carName(), city()));
    }

    /** The car's name as the renter booked it, or {@code null} on old bookings. */
    public String carName() {
        return Objects.isNull(carSummary) ? null : carSummary.carName();
    }

    /** The pick-up address is only for a renter whose trip is confirmed (or under way, or over). */
    public String visiblePickupAddress() {
        return Objects.isNull(carSummary) || status == BookingStatus.CANCELLED ? null : carSummary.pickupAddress();
    }

    private String city() {
        return Objects.isNull(carSummary) ? null : carSummary.city();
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
