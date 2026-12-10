package com.carsharing.booking.domain.model;

import com.carsharing.booking.domain.enums.BookingMode;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.enums.DeclineReason;
import com.carsharing.booking.domain.enums.CancellingParty;
import com.carsharing.booking.domain.enums.CancellationReason;
import com.carsharing.booking.events.EarlyReturnAccepted;
import com.carsharing.booking.events.EarlyReturnDeclined;
import com.carsharing.booking.events.EarlyReturnMissed;
import com.carsharing.booking.events.EarlyReturnRequested;
import com.carsharing.booking.events.EarlyReturnWithdrawn;
import com.carsharing.booking.events.TripEndedEarly;
import com.carsharing.booking.events.BookingDeclined;
import com.carsharing.booking.events.BookingRequestExpired;
import com.carsharing.booking.events.BookingRequested;
import com.carsharing.booking.events.PickUpReminderIssued;
import com.carsharing.booking.events.ReturnReminderIssued;
import com.carsharing.booking.events.TripStarted;
import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.booking.events.TripMileage;
import com.carsharing.booking.TripOdometer;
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
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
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
 * Rules: only the renter or the host can see it. Instant bookings are confirmed at once; requests wait for the host
 * ({@link #accept}, {@link #decline}) or expire. The renter starts the trip at pick-up and ends it at return, each
 * after inspecting the car (check-in, check-out).
 * A confirmed booking can be cancelled before it starts (cancellation policies come later). During the trip the
 * renter may ask to return the car early ({@link #requestEarlyReturn}); if the host accepts, the car is due on the
 * agreed day, and only when the trip ends that day are the days freed and the part of the unused days' price the host
 * chose to give back refunded. An agreed day that passes with the trip under way is missed.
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
    @AttributeOverride(name = "pickupLatitude", column = @Column(name = "car_pickup_latitude"))
    @AttributeOverride(name = "pickupLongitude", column = @Column(name = "car_pickup_longitude"))
    @AttributeOverride(name = "pickupInstructions", column = @Column(name = "car_pickup_instructions"))
    private CarSummary carSummary;

    /** The renter's first name, for the host ("Bo wants to book"). {@code null} on bookings before plan v5. */
    private String renterFirstName;

    /** The daily price the trip was priced at. {@code null} on bookings before plan v5. */
    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "daily_price_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "daily_price_currency"))
    private Money dailyPrice;

    /** Requests only: when the request expires unless the host answers. */
    private Instant responseDeadline;

    /**
     * Requests only: when the host answered (accepted, or declined themselves). {@code null} until then, for requests
     * declined because the dates were taken, and for answers given before it was recorded.
     */
    private Instant answeredAt;

    /** Declined requests only. */
    @Enumerated(EnumType.STRING)
    private DeclineReason declineReason;

    /** The host's optional message to the renter when declining. */
    private String declineMessage;

    /** Cancelled bookings only: who cancelled, when, why, and their optional message to the other side. */
    @Enumerated(EnumType.STRING)
    private CancellingParty cancelledBy;

    private Instant cancelledAt;

    @Enumerated(EnumType.STRING)
    private CancellationReason cancelReason;

    private String cancelMessage;

    /**
     * The renter's payment hold (Payments) this booking was placed with; {@code null} on bookings from before
     * payments plan v3, slice 2. Unique: one hold pays for one booking.
     */
    private UUID paymentAuthorizationId;

    /** When the renter and host were reminded that the pick-up day is tomorrow; {@code null} until then. */
    private Instant pickUpRemindedAt;

    /** When the renter and host were reminded that the return day is tomorrow; {@code null} until then. */
    private Instant returnRemindedAt;

    /** The renter's latest request to return the car early, and the host's answer; {@code null} if never asked. */
    @Embedded
    private EarlyReturn earlyReturn;

    /**
     * Delivery v1: where the host brings the car and collects it, and its fee (part of {@link #totalPrice});
     * {@code null} when the renter picks the car up at its spot.
     */
    @Embedded
    @AttributeOverride(name = "airportCode", column = @Column(name = "delivery_airport_code"))
    @AttributeOverride(name = "address", column = @Column(name = "delivery_address"))
    @AttributeOverride(name = "latitude", column = @Column(name = "delivery_latitude"))
    @AttributeOverride(name = "longitude", column = @Column(name = "delivery_longitude"))
    @AttributeOverride(name = "distanceKm", column = @Column(name = "delivery_distance_km"))
    @AttributeOverride(name = "fee.amount", column = @Column(name = "delivery_fee_amount"))
    @AttributeOverride(name = "fee.currency", column = @Column(name = "delivery_fee_currency"))
    @AttributeOverride(name = "handover", column = @Column(name = "delivery_handover"))
    @AttributeOverride(name = "instructions", column = @Column(name = "delivery_instructions"))
    private Delivery delivery;

    /**
     * Security deposit v1: what the renter leaves on their card during the trip, as the car asked when they booked;
     * {@code null} for none (and on bookings from before).
     */
    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "security_deposit_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "security_deposit_currency"))
    private Money securityDeposit;

    /**
     * Extra mileage v1: the kilometres a day the trip includes and the fee per extra kilometre, as the car had them
     * when the renter booked; {@code null} for unlimited kilometres (and on bookings from before).
     */
    @Embedded
    @AttributeOverride(name = "dailyLimitKm", column = @Column(name = "mileage_daily_limit_km"))
    @AttributeOverride(name = "extraKmFee.amount", column = @Column(name = "mileage_extra_km_fee_amount"))
    @AttributeOverride(name = "extraKmFee.currency", column = @Column(name = "mileage_extra_km_fee_currency"))
    private MileageTerms mileageTerms;

    /**
     * Extra mileage v1: how far the trip went and what driving over the allowance cost, recorded when the trip ends;
     * {@code null} before that and when the inspections recorded no odometer readings.
     */
    @Embedded
    @AttributeOverride(name = "pickUpOdometerKm", column = @Column(name = "mileage_pick_up_odometer_km"))
    @AttributeOverride(name = "returnOdometerKm", column = @Column(name = "mileage_return_odometer_km"))
    @AttributeOverride(name = "drivenKm", column = @Column(name = "mileage_driven_km"))
    @AttributeOverride(name = "includedKm", column = @Column(name = "mileage_included_km"))
    @AttributeOverride(name = "extraKm", column = @Column(name = "mileage_extra_km"))
    @AttributeOverride(name = "extraCharge.amount", column = @Column(name = "mileage_extra_charge_amount"))
    @AttributeOverride(name = "extraCharge.currency", column = @Column(name = "mileage_extra_charge_currency"))
    private MileageUsage mileageUsage;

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
                                 DateRange period, Instant placedAt, BookingMode mode, BookingStatus status,
                                 PaymentHold payment, boolean paymentRequired, DeliveryPoint deliveryPoint) {
        Delivery delivery = Objects.isNull(deliveryPoint) ? null : car.quoteDelivery(deliveryPoint, period);
        Money tripPrice = car.priceOf(period);
        Money price = Objects.isNull(delivery) ? tripPrice : tripPrice.plus(delivery.fee());
        if (Objects.nonNull(payment)) {
            payment.ensureGuarantees(id, renterId, car.getListingId(), period, price, delivery);
        } else if (paymentRequired) {
            throw new BusinessRuleViolationException("Choose a card to pay for this trip");
        }
        Booking booking = new Booking(id, car.getListingId(), renterId, car.getHostId(), period, price, status);
        booking.paymentAuthorizationId = Objects.isNull(payment) ? null : payment.id();
        booking.bookingMode = mode;
        booking.placedAt = Guard.notNull(placedAt, "placedAt");
        booking.carSummary = car.getCarSummary();
        booking.renterFirstName = renterFirstName;
        booking.dailyPrice = car.getDailyPrice();
        booking.delivery = delivery;
        booking.securityDeposit = car.getSecurityDeposit();
        booking.mileageTerms = car.getMileageTerms();
        return booking;
    }

    /**
     * An instant booking: created once the car's calendar has reserved the dates ({@link CarCalendar#reserve}),
     * confirmed at once. Needs a payment hold that guarantees the price ({@link PaymentHold#ensureGuarantees}),
     * unless payments are switched off ({@code paymentRequired = false}).
     */
    public static Booking placeInstant(BookingId id, CarCalendar car, RenterId renterId, String renterFirstName,
                                       DateRange period, Instant placedAt, PaymentHold payment,
                                       boolean paymentRequired, DeliveryPoint delivery) {
        Booking booking = place(id, car, renterId, renterFirstName, period, placedAt, BookingMode.INSTANT,
                BookingStatus.CONFIRMED, payment, paymentRequired, delivery);
        booking.registerConfirmed("INSTANT");
        return booking;
    }

    /**
     * A request to book a car the host reviews: holds no dates (others may request the same days). The host answers
     * within the response window, but at the latest when the pick-up day starts (for a same-day request: when it ends);
     * otherwise it expires.
     * The car's calendar has checked the dates first ({@link CarCalendar#ensureBookable}). The payment hold stays a
     * hold until the host accepts (then it is charged) or not (then it is released).
     */
    public static Booking placeRequest(BookingId id, CarCalendar car, RenterId renterId, String renterFirstName,
                                       DateRange period, Instant placedAt, Duration responseWindow, ZoneId zone,
                                       PaymentHold payment, boolean paymentRequired, DeliveryPoint delivery) {
        Booking booking = place(id, car, renterId, renterFirstName, period, placedAt, BookingMode.REQUEST,
                BookingStatus.REQUESTED, payment, paymentRequired, delivery);
        Instant windowEnds = placedAt.plus(responseWindow);
        Instant pickUpDayStarts = period.startDate().atStartOfDay(zone).toInstant();
        // A same-day request (same-day booking, a development setting) is answered by the end of the pick-up day.
        Instant cap = pickUpDayStarts.isAfter(placedAt) ? pickUpDayStarts
                : period.startDate().plusDays(1).atStartOfDay(zone).toInstant();
        booking.responseDeadline = windowEnds.isBefore(cap) ? windowEnds : cap;
        booking.registerEvent(BookingRequested.of(id.value(), booking.listingId.value(), renterId.value(),
                booking.hostId.value(), period.startDate(), period.endDate(), booking.totalPrice,
                booking.responseDeadline, booking.carName(), booking.city(), renterFirstName,
                booking.paymentAuthorizationId));
        return booking;
    }

    /**
     * Throws unless the host may accept this request now: it is theirs, still a request, and not past its deadline.
     * Asked before the car's calendar reserves the dates.
     */
    public void ensureCanBeAcceptedBy(UUID actor, Instant now) {
        ensureHost(actor, "accept");
        ensurePendingRequest(now);
    }

    /**
     * The host accepts the request, once the car's calendar has reserved the dates: the booking is confirmed.
     */
    public void accept(UUID actor, Instant now) {
        ensureCanBeAcceptedBy(actor, now);
        this.status = BookingStatus.CONFIRMED;
        this.answeredAt = now;
        registerConfirmed("HOST_ACCEPTED");
    }

    /** The host says no, with an optional message to the renter. */
    public void decline(UUID actor, String message, Instant now) {
        ensureHost(actor, "decline");
        ensurePendingRequest(now);
        this.answeredAt = now;
        markDeclined(DeclineReason.DECLINED_BY_HOST, message);
    }

    /**
     * The host accepted another request for some of the same days, or blocked them. Does nothing unless this is
     * still a request (so it can run more than once).
     */
    public void declineBecauseDatesTaken() {
        if (status == BookingStatus.REQUESTED) {
            markDeclined(DeclineReason.DATES_TAKEN, null);
        }
    }

    /**
     * Our team terminated the renter's or the host's account: an open request is declined and a confirmed booking is
     * cancelled by our team, so the renter gets everything back (Payments, on {@link BookingCancelled} with party
     * SUPPORT) and any security deposit is let go. A trip under way goes on (the car is with the renter: our team
     * handles it), and a booking that already ended stays as it is. Can run more than once.
     *
     * @param staffId the staff member who terminated the account
     */
    public void endBecauseAccountTerminated(UUID staffId, Instant now) {
        if (status == BookingStatus.REQUESTED) {
            markDeclined(DeclineReason.ACCOUNT_RESTRICTED, null);
        } else if (status == BookingStatus.CONFIRMED) {
            cancelled(CancellingParty.SUPPORT, Guard.notNull(staffId, "staffId"), CancellationReason.ACCOUNT_RESTRICTED,
                    null, now);
        }
    }

    /** The host did not answer in time. Does nothing unless this is a request past its deadline. */
    public void expire(Instant now) {
        if (status == BookingStatus.REQUESTED && !now.isBefore(responseDeadline)) {
            this.status = BookingStatus.EXPIRED;
            registerEvent(BookingRequestExpired.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                    period.startDate(), period.endDate(), carName(), paymentAuthorizationId));
        }
    }

    /**
     * The day before the pick-up: the renter and the host are reminded once. Does nothing unless this booking is
     * confirmed, its pick-up day is tomorrow and it was not reminded yet.
     */
    public void remindOfPickUp(LocalDate today, Instant now) {
        if (status == BookingStatus.CONFIRMED && Objects.isNull(pickUpRemindedAt)
                && period.startDate().equals(today.plusDays(1))) {
            this.pickUpRemindedAt = Guard.notNull(now, "now");
            registerEvent(PickUpReminderIssued.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                    period.startDate(), period.endDate(), carName(), city()));
        }
    }

    /**
     * The day before the return: the renter and the host are reminded once. Does nothing unless the trip is under
     * way, its return day is tomorrow and it was not reminded yet.
     */
    public void remindOfReturn(LocalDate today, Instant now) {
        if (status == BookingStatus.IN_PROGRESS && Objects.isNull(returnRemindedAt)
                && returnDay().equals(today.plusDays(1))) {
            this.returnRemindedAt = Guard.notNull(now, "now");
            registerEvent(ReturnReminderIssued.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                    period.startDate(), returnDay(), carName(), city()));
        }
    }

    /** Another booking of the same car that asks for some of the same days. */
    public boolean overlaps(Booking other) {
        return !id.equals(other.id) && listingId.equals(other.listingId) && period.overlaps(other.period);
    }

    public boolean isRequest() {
        return status == BookingStatus.REQUESTED;
    }

    private void markDeclined(DeclineReason reason, String message) {
        this.status = BookingStatus.DECLINED;
        this.declineReason = reason;
        this.declineMessage = Objects.isNull(message) || message.isBlank() ? null : message.strip();
        registerEvent(BookingDeclined.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                period.startDate(), period.endDate(), reason.name(), declineMessage, carName(),
                paymentAuthorizationId));
    }

    private void ensureHost(UUID actor, String action) {
        if (!hostId.value().equals(actor)) {
            throw new ForbiddenOperationException("Only the host can %s booking %s".formatted(action, id));
        }
    }

    private void ensurePendingRequest(Instant now) {
        if (status != BookingStatus.REQUESTED) {
            throw new BusinessRuleViolationException("This booking is not a request waiting for an answer");
        }
        if (!now.isBefore(responseDeadline)) {
            throw new BusinessRuleViolationException("This request has expired");
        }
    }

    private void registerConfirmed(String confirmation) {
        registerEvent(BookingConfirmed.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                period.startDate(), period.endDate(), totalPrice, confirmation, carName(), city(),
                paymentAuthorizationId, securityDeposit, deliveryKind()));
    }

    /** Whether the renter leaves a security deposit on their card for this trip (security deposit v1). */
    public boolean hasSecurityDeposit() {
        return Objects.nonNull(securityDeposit) && securityDeposit.isPositive();
    }

    /** The car's name as the renter booked it, or {@code null} on old bookings. */
    public String carName() {
        return Objects.isNull(carSummary) ? null : carSummary.carName();
    }

    /**
     * The pick-up address is only for a renter whose trip is confirmed (or over), not for requests, and not for a
     * delivered trip (the car comes to the renter).
     */
    public String visiblePickupAddress() {
        return Objects.isNull(carSummary) || !confirmedOnce() || isDelivered() ? null : carSummary.pickupAddress();
    }

    /** Delivery v1: the host brings the car to the renter's address or an airport. */
    public boolean isDelivered() {
        return Objects.nonNull(delivery);
    }

    /** How the car reaches the renter, in published words: {@code ADDRESS}, {@code AIRPORT}, or {@code null} (pick-up). */
    public String deliveryKind() {
        if (!isDelivered()) {
            return null;
        }
        return delivery.isAirport() ? "AIRPORT" : "ADDRESS";
    }

    /** What the delivery costs; zero when the car is picked up at its spot. */
    public Money deliveryFee() {
        return isDelivered() ? delivery.fee() : Money.of(BigDecimal.ZERO, totalPrice.currency());
    }

    /** The price of the trip's days alone: the total without the delivery fee. */
    public Money tripPrice() {
        return totalPrice.minus(deliveryFee());
    }

    /**
     * The pick-up spot with the host's pin and instructions (map location v1), on the same terms as the address:
     * only once the trip is confirmed. Empty for requests and for trips booked before the pin was kept.
     */
    public Optional<CarSummary> visiblePickupSpot() {
        return Objects.nonNull(carSummary) && confirmedOnce() && !isDelivered() && carSummary.hasPickupPoint()
                ? Optional.of(carSummary) : Optional.empty();
    }

    /** The host's instructions (pick-up spot or airport handover) are for a confirmed trip only. */
    public boolean visiblePickupInstructions() {
        return confirmedOnce();
    }

    private boolean confirmedOnce() {
        return status == BookingStatus.CONFIRMED || status == BookingStatus.IN_PROGRESS
                || status == BookingStatus.COMPLETED;
    }

    private String city() {
        return Objects.isNull(carSummary) ? null : carSummary.city();
    }

    /** A trip: the booking holds the car's days (confirmed, under way or completed). */
    public boolean isTrip() {
        return status == BookingStatus.CONFIRMED || status == BookingStatus.IN_PROGRESS
                || status == BookingStatus.COMPLETED;
    }

    /** How many of this trip's days fall inside {@code range}; 0 unless it is a trip. */
    public long tripDaysWithin(DateRange range) {
        if (!isTrip()) {
            return 0;
        }
        LocalDate from = period.startDate().isAfter(range.startDate()) ? period.startDate() : range.startDate();
        LocalDate to = period.endDate().isBefore(range.endDate()) ? period.endDate() : range.endDate();
        return from.isBefore(to) ? ChronoUnit.DAYS.between(from, to) : 0;
    }

    /** It was confirmed at some point: a trip now, or cancelled (only confirmed bookings can be cancelled). */
    public boolean wasConfirmed() {
        return isTrip() || status == BookingStatus.CANCELLED;
    }

    /** It was a request (not an instant booking); old bookings without a mode count as requests only if answered. */
    public boolean wasRequest() {
        return bookingMode == BookingMode.REQUEST;
    }

    /** The host declined it themselves (not because the dates were taken). */
    public boolean isDeclinedByHost() {
        return status == BookingStatus.DECLINED && declineReason == DeclineReason.DECLINED_BY_HOST;
    }

    /** How long the host took to answer the request, if it was answered and both times are known. */
    public Optional<Duration> responseTime() {
        return Objects.isNull(answeredAt) || Objects.isNull(placedAt) ? Optional.empty()
                : Optional.of(Duration.between(placedAt, answeredAt));
    }

    /** When it was placed; for old bookings without that time, the start of the pick-up day. */
    public Instant placedAtOr(ZoneId zone) {
        return Objects.requireNonNullElse(placedAt, period.startDate().atStartOfDay(zone).toInstant());
    }

    public boolean involves(UUID accountId) {
        return renterId.value().equals(accountId) || hostId.value().equals(accountId);
    }

    public void ensureVisibleTo(UUID accountId) {
        if (!involves(accountId)) {
            throw new ForbiddenOperationException("Only the renter or the host can access booking " + id);
        }
    }

    /**
     * The renter or the host cancels a confirmed booking before its pick-up day. The host must say why (the renter
     * is told); the dates are freed on the car's calendar afterwards ({@link BookingCancelled}). What the renter gets
     * back is Payments' refund policy, applied on that event.
     */
    public void cancel(UUID actor, CancellationReason reason, String message, Instant now, LocalDate today) {
        ensureVisibleTo(actor);
        if (status != BookingStatus.CONFIRMED) {
            throw new BusinessRuleViolationException("Only a confirmed booking can be cancelled");
        }
        if (!today.isBefore(period.startDate())) {
            throw new BusinessRuleViolationException("A booking can only be cancelled before its start date");
        }
        CancellingParty party = hostId.value().equals(actor) ? CancellingParty.HOST : CancellingParty.RENTER;
        if (party == CancellingParty.HOST && Objects.isNull(reason)) {
            throw new BusinessRuleViolationException("Tell the renter why you cancel");
        }
        if (Objects.nonNull(reason) && !reason.pickableByRenterOrHost()) {
            throw new BusinessRuleViolationException("Pick one of the reasons offered");
        }
        cancelled(party, actor, reason, message, now);
    }

    /**
     * Our team cancels a confirmed booking (support v6): also on or after the pick-up day, as long as the renter
     * never started the trip. Our team always says why; the renter gets everything back (Payments, on
     * {@link BookingCancelled} with party SUPPORT) and the cancellation counts against neither side.
     */
    public void cancelBySupport(UUID staffId, CancellationReason reason, String message, Instant now) {
        Guard.notNull(staffId, "staffId");
        if (status != BookingStatus.CONFIRMED) {
            throw new BusinessRuleViolationException(status == BookingStatus.IN_PROGRESS
                    ? "The trip has started: it can't be cancelled any more, offer a goodwill refund instead"
                    : "Only a confirmed booking can be cancelled");
        }
        if (Objects.isNull(reason)) {
            throw new BusinessRuleViolationException("Say why our team cancels the trip");
        }
        cancelled(CancellingParty.SUPPORT, staffId, reason, message, now);
    }

    /**
     * The host took the car off the platform (car removal v1): a confirmed trip that hasn't started is cancelled as the
     * host's cancellation (it counts in their reliability), also on its pick-up day, and the renter gets everything
     * back (Payments, on {@link BookingCancelled} with party HOST). A trip under way can't exist here (Listing refuses
     * to delist a car on a trip) and would go on; anything else stays as it is. Can run more than once.
     */
    public void cancelBecauseCarDelisted(Instant now) {
        if (status == BookingStatus.CONFIRMED) {
            cancelled(CancellingParty.HOST, hostId.value(), CancellationReason.CAR_DELISTED, null, now);
        }
    }

    /**
     * Our team removed the car from the platform (car removal v1): a confirmed trip that hasn't started is cancelled by
     * our team, so the renter gets everything back and it counts against neither side (like
     * {@link #cancelBySupport}). Anything else stays as it is. Can run more than once.
     *
     * @param staffId the staff member who removed the car
     */
    public void cancelBecauseCarRemoved(UUID staffId, Instant now) {
        if (status == BookingStatus.CONFIRMED) {
            cancelled(CancellingParty.SUPPORT, Guard.notNull(staffId, "staffId"), CancellationReason.LISTING_REMOVED,
                    null, now);
        }
    }

    private void cancelled(CancellingParty party, UUID actor, CancellationReason reason, String message,
                           Instant now) {
        this.status = BookingStatus.CANCELLED;
        this.cancelledBy = party;
        this.cancelledAt = Guard.notNull(now, "now");
        this.cancelReason = reason;
        this.cancelMessage = Objects.isNull(message) || message.isBlank() ? null : message.strip();
        registerEvent(BookingCancelled.of(id.value(), listingId.value(), renterId.value(), hostId.value(), actor,
                period.startDate(), period.endDate(), party.name(),
                Objects.isNull(reason) ? null : reason.name(), cancelMessage, carName(), paymentAuthorizationId));
    }

    /**
     * The renter picks up the car and starts the trip, on or after the pick-up day, once they have finished the
     * check-in inspection of the car (photos, dashboard, damage).
     *
     * @param checkInCompleted whether the renter completed the check-in inspection (asked through
     *                         {@link com.carsharing.booking.TripInspections})
     * @param depositSecured   whether the security deposit is held on the renter's card (asked through
     *                         {@link com.carsharing.booking.TripDeposits}); ignored when the trip has none
     */
    public void startTrip(UUID actor, LocalDate today, boolean checkInCompleted, boolean depositSecured) {
        ensureRenter(actor, "start");
        if (status != BookingStatus.CONFIRMED) {
            throw new BusinessRuleViolationException("Only a confirmed trip can be started");
        }
        if (today.isBefore(period.startDate())) {
            throw new BusinessRuleViolationException("The trip can be started from %s, the pick-up day"
                    .formatted(period.startDate()));
        }
        if (!checkInCompleted) {
            throw new BusinessRuleViolationException("Finish the check-in inspection of the car before you start "
                    + "the trip");
        }
        if (hasSecurityDeposit() && !depositSecured) {
            throw new BusinessRuleViolationException("Hold the security deposit on your card before you start the "
                    + "trip");
        }
        this.status = BookingStatus.IN_PROGRESS;
        registerEvent(TripStarted.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                period.startDate(), period.endDate(), carName()));
    }

    /**
     * The renter returns the car and ends the trip, on or after the return day ({@link #returnDay()}: the agreed
     * early return day, if any), once they have finished the check-out inspection of the car. A request to return
     * early that nobody answered is closed as lapsed. Ended on the agreed early return day, the trip's dates shrink
     * to it and {@link TripEndedEarly} frees the days and has the refund sent.
     *
     * <p>
     * Extra mileage v1: with the odometer readings of the trip's inspections, the trip records how far it went
     * ({@link MileageUsage}): every kilometre over the allowance (the daily limit the renter booked with, times the
     * trip's days as it ended) costs the fee the renter booked with, and {@link BookingCompleted} tells Payments to
     * charge it.
     *
     * @param checkOutCompleted whether the renter completed the check-out inspection (asked through
     *                          {@link com.carsharing.booking.TripInspections})
     * @param odometer          the check-in and check-out readings, {@code null} when there are none (trips from before
     *                          the inspections)
     * @param sameDayReturn     development setting: the trip may end from its pick-up day ({@link #endableFrom})
     */
    public void complete(UUID actor, LocalDate today, boolean checkOutCompleted, TripOdometer odometer, Instant now,
                         boolean sameDayReturn) {
        ensureRenter(actor, "end");
        if (status != BookingStatus.IN_PROGRESS) {
            throw new BusinessRuleViolationException("Only a trip under way can be ended");
        }
        earlyReturnDayPassed(today, now);
        if (today.isBefore(endableFrom(sameDayReturn))) {
            throw new BusinessRuleViolationException("The trip can be ended from %s, the return day"
                    .formatted(endableFrom(sameDayReturn)));
        }
        if (!checkOutCompleted) {
            throw new BusinessRuleViolationException("Finish the check-out inspection of the car before you end "
                    + "the trip");
        }
        this.status = BookingStatus.COMPLETED;
        if (hasOpenEarlyReturn()) {
            this.earlyReturn = earlyReturn.lapsed(Guard.notNull(now, "now"));
        }
        if (hasAcceptedEarlyReturn()) {
            LocalDate bookedReturn = period.endDate();
            this.period = DateRange.of(period.startDate(), earlyReturn.endOfTripStartedOn(period.startDate()));
            this.earlyReturn = earlyReturn.returned();
            registerEvent(TripEndedEarly.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                    period.startDate(), period.endDate(), bookedReturn, earlyReturn.refund(), carName(),
                    paymentAuthorizationId));
        }
        if (Objects.nonNull(odometer)) {
            this.mileageUsage = MileageUsage.of(odometer.pickUpKm(), odometer.returnKm(), mileageTerms,
                    period.days());
        }
        registerEvent(BookingCompleted.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                carName(), tripMileage()));
    }

    /**
     * The renter asks to bring the car back on {@code returnDate}, before the booked return day (Turo's "change
     * trip"). Only during the trip, one open request at a time, and only for a day that keeps at least one trip day,
     * is not in the past and comes before the booked return day. The host accepts or declines; until then nothing
     * changes.
     *
     * @param sameDayReturn development setting: the car may also come back on the pick-up day (the trip still keeps
     *                      that one day)
     */
    public void requestEarlyReturn(UUID actor, LocalDate returnDate, String message, LocalDate today, Instant now,
                                   boolean sameDayReturn) {
        ensureRenter(actor, "shorten");
        Guard.notNull(returnDate, "returnDate");
        if (status != BookingStatus.IN_PROGRESS) {
            throw new BusinessRuleViolationException(
                    "Only a trip under way can end early. Before pick-up, cancel the trip instead");
        }
        if (hasOpenEarlyReturn()) {
            throw new BusinessRuleViolationException(
                    "You already asked to return on %s. Withdraw that request to ask for another day"
                            .formatted(earlyReturn.returnDate()));
        }
        if (hasAcceptedEarlyReturn()) {
            throw new BusinessRuleViolationException("The host already agreed that you return the car on %s"
                    .formatted(earlyReturn.returnDate()));
        }
        LocalDate earliest = sameDayReturn ? period.startDate() : period.startDate().plusDays(1);
        if (returnDate.isBefore(earliest)) {
            throw new BusinessRuleViolationException("A trip lasts at least one day: return on %s or later"
                    .formatted(earliest));
        }
        if (returnDate.isBefore(today)) {
            throw new BusinessRuleViolationException("The return day can't be in the past");
        }
        if (!returnDate.isBefore(period.endDate())) {
            throw new BusinessRuleViolationException("Pick a day before your return day, %s"
                    .formatted(period.endDate()));
        }
        this.earlyReturn = EarlyReturn.requested(returnDate, period.endDate(), message, Guard.notNull(now, "now"));
        registerEvent(EarlyReturnRequested.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                period.startDate(), returnDate, period.endDate(), renterFirstName, earlyReturn.renterMessage(),
                carName()));
    }

    /** The renter takes back their open request to return early, before the host answered. */
    public void withdrawEarlyReturn(UUID actor, Instant now) {
        ensureRenter(actor, "withdraw the early return of");
        ensureOpenEarlyReturn();
        this.earlyReturn = earlyReturn.withdrawn(now);
        registerEvent(EarlyReturnWithdrawn.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                period.startDate(), earlyReturn.returnDate(), earlyReturn.bookedReturnDate(), carName()));
    }

    /**
     * The host agrees that the car comes back early: the car is due on the requested day, so the renter can check
     * out and end the trip from then ({@link EarlyReturnAccepted}). Nothing changes on the calendar or the payment
     * yet: the days are freed and the refund is sent only when the trip ends on that day ({@link #complete}).
     * Unused days are not refunded unless the host chooses to give some money back, at most
     * {@link #refundableForEarlyReturn()}. A day that has already passed can't be accepted.
     *
     * @param refund what to give back to the renter once the car is back; {@code null} or zero for nothing
     */
    public void acceptEarlyReturn(UUID actor, Money refund, String message, LocalDate today, Instant now) {
        ensureHost(actor, "accept the early return of");
        ensureOpenEarlyReturn();
        if (status != BookingStatus.IN_PROGRESS) {
            throw new BusinessRuleViolationException("This trip is no longer under way");
        }
        if (earlyReturn.returnDate().isBefore(today)) {
            throw new BusinessRuleViolationException("%s, the day the renter asked for, has passed"
                    .formatted(earlyReturn.returnDate()));
        }
        Money given = Objects.requireNonNullElse(refund, Money.of(BigDecimal.ZERO, totalPrice.currency()));
        if (!given.currency().equals(totalPrice.currency())) {
            throw new BusinessRuleViolationException("Refund in %s, the trip's currency"
                    .formatted(totalPrice.currency()));
        }
        Money most = refundableForEarlyReturn();
        if (given.amount().compareTo(most.amount()) > 0) {
            throw new BusinessRuleViolationException("You can give back at most %s %s, the price of the unused days"
                    .formatted(most.amount().toPlainString(), most.currency()));
        }
        this.earlyReturn = earlyReturn.accepted(given, message, Guard.notNull(now, "now"));
        registerEvent(EarlyReturnAccepted.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                period.startDate(), earlyReturn.returnDate(), period.endDate(), given, earlyReturn.hostMessage(),
                carName()));
    }

    /**
     * The early return's day has passed ({@code today} is later): an unanswered request lapses, and an accepted one
     * on a trip still under way is missed ({@link EarlyReturnMissed}): nothing is refunded and the booked return day
     * stands. Does nothing otherwise, so it is safe to call again.
     */
    public void earlyReturnDayPassed(LocalDate today, Instant now) {
        if (Objects.isNull(earlyReturn) || !earlyReturn.returnDate().isBefore(today)) {
            return;
        }
        if (hasOpenEarlyReturn()) {
            this.earlyReturn = earlyReturn.lapsed(Guard.notNull(now, "now"));
        } else if (hasAcceptedEarlyReturn() && status == BookingStatus.IN_PROGRESS) {
            this.earlyReturn = earlyReturn.missed();
            registerEvent(EarlyReturnMissed.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                    period.startDate(), earlyReturn.returnDate(), period.endDate(), carName()));
        }
    }

    /** The day the car is due back: the agreed early return day while one is accepted, otherwise the booked one. */
    public LocalDate returnDay() {
        return hasAcceptedEarlyReturn() ? earlyReturn.returnDate() : period.endDate();
    }

    /**
     * The first day the renter may check out and end the trip: the return day ({@link #returnDay()}), or the pick-up
     * day while the development setting same-day return is on (the car comes back whenever the renter is done; the
     * trip's dates and price stay as booked unless an early return was agreed).
     */
    /** Extra mileage v1: the kilometres this trip includes as booked; {@code null} for unlimited kilometres. */
    public Integer includedKm() {
        return Objects.isNull(mileageTerms) ? null : mileageTerms.includedKmFor(period.days());
    }

    /** The trip's mileage as Payments learns it from {@link BookingCompleted}; {@code null} when none was recorded. */
    private TripMileage tripMileage() {
        if (Objects.isNull(mileageUsage)) {
            return null;
        }
        return new TripMileage(mileageUsage.pickUpOdometerKm(), mileageUsage.returnOdometerKm(),
                mileageUsage.drivenKm(), mileageUsage.includedKm(), mileageUsage.extraKm(),
                Objects.isNull(mileageTerms) ? null : mileageTerms.extraKmFee(), mileageUsage.extraCharge());
    }

    public LocalDate endableFrom(boolean sameDayReturn) {
        return sameDayReturn ? period.startDate() : returnDay();
    }

    /** The host keeps the booked return day; the renter may ask again. */
    public void declineEarlyReturn(UUID actor, String message, Instant now) {
        ensureHost(actor, "decline the early return of");
        ensureOpenEarlyReturn();
        this.earlyReturn = earlyReturn.declined(message, Guard.notNull(now, "now"));
        registerEvent(EarlyReturnDeclined.of(id.value(), listingId.value(), renterId.value(), hostId.value(),
                period.startDate(), earlyReturn.returnDate(), earlyReturn.bookedReturnDate(),
                earlyReturn.hostMessage(), carName()));
    }

    /**
     * The most the host may give back for an open early return: the price of a trip day as charged
     * ({@link #pricePerChargedDay()}) times the unused days ({@link EarlyReturn#unusedDays()}: the full days after
     * the new return day, which itself counts as used), never more than the total. Zero when nothing is open.
     */
    public Money refundableForEarlyReturn() {
        if (!hasOpenEarlyReturn()) {
            return Money.of(BigDecimal.ZERO, totalPrice.currency());
        }
        BigDecimal unused = pricePerChargedDay().amount().multiply(BigDecimal.valueOf(earlyReturn.unusedDays()));
        return Money.of(unused.min(tripPrice().amount()), totalPrice.currency());
    }

    /**
     * What one booked day cost the renter: the trip price (the total without a delivery fee, which is not a day's
     * price and stays paid once the car was delivered) divided by the booked days, rounded down to the cent.
     */
    public Money pricePerChargedDay() {
        long days = Objects.nonNull(earlyReturn) ? earlyReturn.bookedReturnDate().toEpochDay()
                - period.startDate().toEpochDay() : period.days();
        return Money.of(tripPrice().amount().divide(BigDecimal.valueOf(days), 2, RoundingMode.DOWN),
                totalPrice.currency());
    }

    public boolean hasOpenEarlyReturn() {
        return Objects.nonNull(earlyReturn) && earlyReturn.isOpen();
    }

    public boolean hasAcceptedEarlyReturn() {
        return Objects.nonNull(earlyReturn) && earlyReturn.isAccepted();
    }

    private void ensureOpenEarlyReturn() {
        if (!hasOpenEarlyReturn()) {
            throw new BusinessRuleViolationException("There is no open request to return this car early");
        }
    }

    private void ensureRenter(UUID actor, String action) {
        if (!renterId.value().equals(actor)) {
            throw new ForbiddenOperationException("Only the renter can %s the trip of booking %s"
                    .formatted(action, id));
        }
    }
}
