package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.enums.TripPaymentStatus;
import com.carsharing.payments.events.TripPaymentAuthorized;
import com.carsharing.payments.events.TripPaymentCaptured;
import com.carsharing.payments.events.TripPaymentFailed;
import com.carsharing.payments.events.TripPaymentVoided;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: a renter's payment for one trip, which starts as a hold on their card (plan v3, section 3.1). Booking
 * calls its id the <em>payment authorization id</em> and places a booking only with an authorized one.
 * <p>
 * Rules:
 * <ul>
 *   <li>The amount comes from Booking's quote, never from the browser, and is in the settlement currency.</li>
 *   <li>The renter pays with one of their own saved cards ({@link PaymentProfile#cardToPayWith}); brand and last 4
 *       are kept so the history still shows the card after it is removed.</li>
 *   <li>The status only moves forward ({@link TripPaymentStatus}). Provider results that arrive late or twice (webhooks,
 *       retries) change nothing.</li>
 *   <li>One payment pays for one booking: once linked, another booking is refused. A booking must be placed within
 *       {@code BOOKING_WINDOW} of the hold.</li>
 *   <li>Only an authorized, unexpired hold can be charged; a charged payment is never voided (it is refunded,
 *       slice 3).</li>
 * </ul>
 */
@Entity
@Table(name = "trip_payments", schema = "payments")
@Audited
@AuditTable(value = "trip_payments_aud", schema = "payments")
@SQLDelete(sql = "UPDATE payments.trip_payments SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class TripPayment extends BaseAggregateRoot {

    /** How long after the hold a booking may be placed with it (unused holds are released after 30 minutes). */
    public static final Duration BOOKING_WINDOW = Duration.ofMinutes(20);

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private TripPaymentId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id", updatable = false))
    private RenterId renterId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "listing_id", updatable = false))
    private ListingId listingId;

    /** The host who earns from the trip (from Booking's quote). */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id", updatable = false))
    private HostId hostId;

    /** Pick-up day and return day, as quoted. */
    @Embedded
    private DateRange period;

    /** The car's name when the renter paid, for the payment history; may be {@code null}. */
    private String carName;

    @Embedded
    private Amount amount;

    /** The renter's saved card that pays, with its brand and last 4 at that time. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "card_id", updatable = false))
    private SavedCardId cardId;

    private String cardBrand;

    @Column(name = "card_last4")
    private String cardLast4;

    /** The hold at the payment provider; {@code null} until the provider answered. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "hold_ref"))
    private GatewayReference hold;

    @Enumerated(EnumType.STRING)
    private TripPaymentStatus status;

    /** The booking placed with this payment; {@code null} until Booking used it. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "booking_id"))
    private BookingId bookingId;

    /** When the renter started paying (unlinked holds are released 30 minutes after). */
    private Instant startedAt;

    private Instant authorizedAt;

    /** Until when the bank keeps the hold (it can be charged until then). */
    private Instant expiresAt;

    private Instant capturedAt;

    private Instant voidedAt;

    private String voidReason;

    private Instant failedAt;

    /** Why the bank refused, in words for the renter. */
    private String failureReason;

    private TripPayment(TripPaymentId id, RenterId renterId, ListingId listingId, HostId hostId, DateRange period,
                        String carName, Amount amount, SavedCard card, Instant startedAt) {
        this.id = Guard.notNull(id, "id");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.listingId = Guard.notNull(listingId, "listingId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.period = Guard.notNull(period, "period");
        this.carName = carName;
        this.amount = Guard.notNull(amount, "amount");
        Guard.notNull(card, "card");
        this.cardId = card.getId();
        this.cardBrand = card.getDetails().brand();
        this.cardLast4 = card.getDetails().last4();
        this.status = TripPaymentStatus.AUTHORIZING;
        this.startedAt = Guard.notNull(startedAt, "startedAt");
    }

    /**
     * The renter asks to hold the quoted price of a trip on one of their cards. Stored before the provider is asked,
     * so a crash in between can be finished or released ({@code UnlinkedHoldsJob}).
     *
     * @param card               the renter's own, usable card ({@link PaymentProfile#cardToPayWith})
     * @param settlementCurrency the only currency Payments settles in
     */
    public static TripPayment start(TripPaymentId id, RenterId renterId, ListingId listingId, HostId hostId,
                                    DateRange period, String carName, Amount amount, SavedCard card,
                                    String settlementCurrency, Instant now) {
        Guard.notNull(amount, "amount");
        if (!amount.isPositive()) {
            throw new BusinessRuleViolationException("This trip has no price to pay");
        }
        if (!amount.currency().equals(settlementCurrency)) {
            throw new BusinessRuleViolationException(
                    "Payments in %s aren't supported yet".formatted(amount.currency()));
        }
        if (!card.getRenterId().equals(renterId)) {
            throw new BusinessRuleViolationException("You can only pay with your own cards");
        }
        return new TripPayment(id, renterId, listingId, hostId, period, carName, amount, card, now);
    }

    /** The provider answered with a hold; it must be the same hold every time. */
    public void recordHold(GatewayReference holdAtProvider) {
        Guard.notNull(holdAtProvider, "hold");
        if (Objects.nonNull(hold) && !hold.equals(holdAtProvider)) {
            throw new IllegalStateException("Trip payment " + id + " already has another hold at the provider");
        }
        this.hold = holdAtProvider;
    }

    /** The bank wants the renter to confirm the payment (3-D Secure) first. */
    public void actionRequired(GatewayReference holdAtProvider) {
        recordHold(holdAtProvider);
        if (status == TripPaymentStatus.AUTHORIZING) {
            this.status = TripPaymentStatus.ACTION_REQUIRED;
        }
    }

    /** The bank holds the amount until {@code expiresAt}. Repeated or late news changes nothing. */
    public void authorized(GatewayReference holdAtProvider, Instant expiresAt, Instant now) {
        recordHold(holdAtProvider);
        if (status != TripPaymentStatus.AUTHORIZING && status != TripPaymentStatus.ACTION_REQUIRED) {
            return;
        }
        this.status = TripPaymentStatus.AUTHORIZED;
        this.authorizedAt = Guard.notNull(now, "now");
        this.expiresAt = Guard.notNull(expiresAt, "expiresAt");
        registerEvent(TripPaymentAuthorized.of(id.value(), renterId.value(), listingId.value(), amount.minor(),
                amount.currency(), expiresAt));
    }

    /**
     * The bank refused the hold or the charge, or the renter did not confirm it. A payment already charged or
     * released stays as it is.
     *
     * @param holdAtProvider the hold, if the provider created one
     */
    public void failed(GatewayReference holdAtProvider, String reason, Instant now) {
        if (Objects.nonNull(holdAtProvider)) {
            recordHold(holdAtProvider);
        }
        if (!status.isOpen()) {
            return;
        }
        this.status = TripPaymentStatus.FAILED;
        this.failedAt = Guard.notNull(now, "now");
        this.failureReason = Objects.isNull(reason) || reason.isBlank() ? "Your bank declined this payment"
                : reason.strip().substring(0, Math.min(reason.strip().length(), 300));
        registerEvent(TripPaymentFailed.of(id.value(), bookingIdValue(), renterId.value(), failureReason));
    }

    /**
     * Booking placed {@code booking} with this payment. Recorded whatever the status (it is a fact); a second booking
     * is refused.
     */
    public void linkTo(BookingId booking) {
        Guard.notNull(booking, "bookingId");
        if (Objects.nonNull(bookingId) && !bookingId.equals(booking)) {
            throw new BusinessRuleViolationException("This payment was already used for another booking");
        }
        this.bookingId = booking;
    }

    /**
     * Whether a new booking may still be placed with this payment: authorized less than
     * {@code BOOKING_WINDOW} ago (unused holds are released after 30 minutes) and chargeable.
     */
    public boolean isUsableForNewBooking(Instant now) {
        return isChargeable(now) && now.isBefore(authorizedAt.plus(BOOKING_WINDOW));
    }

    /** Whether the hold can still be charged now: authorized and not expired. */
    public boolean isChargeable(Instant now) {
        return status == TripPaymentStatus.AUTHORIZED && Objects.nonNull(expiresAt) && now.isBefore(expiresAt);
    }

    /** Throws unless the hold may be charged now, for the booking it is linked to. */
    public void ensureCanBeCaptured(Instant now) {
        if (Objects.isNull(bookingId)) {
            throw new BusinessRuleViolationException("Only a payment for a booking can be charged");
        }
        if (!isChargeable(now)) {
            throw new BusinessRuleViolationException("This payment can't be charged any more (" + status + ")");
        }
    }

    /** The held amount was charged. Repeated news changes nothing. */
    public void captured(Instant now) {
        if (status == TripPaymentStatus.CAPTURED) {
            return;
        }
        if (status != TripPaymentStatus.AUTHORIZED) {
            throw new IllegalStateException("Trip payment " + id + " was charged while " + status);
        }
        this.status = TripPaymentStatus.CAPTURED;
        this.capturedAt = Guard.notNull(now, "now");
        registerEvent(TripPaymentCaptured.of(id.value(), bookingIdValue(), renterId.value(), hostId.value(),
                listingId.value(), period.startDate(), period.endDate(), amount.minor(), amount.currency(),
                capturedAt));
    }

    /** Whether there is (or may be) a hold to release. */
    public boolean canBeVoided() {
        return status.isOpen();
    }

    /**
     * The hold was released without charging. A charged payment is never voided: it is refunded (slice 3).
     *
     * @param reason see {@link TripPaymentVoided#reason()}
     */
    public void voided(String reason, Instant now) {
        if (status == TripPaymentStatus.CAPTURED) {
            throw new BusinessRuleViolationException("A charged payment is refunded, not released");
        }
        if (!status.isOpen()) {
            return;
        }
        this.status = TripPaymentStatus.VOIDED;
        this.voidedAt = Guard.notNull(now, "now");
        this.voidReason = Guard.notBlank(reason, "reason");
        registerEvent(TripPaymentVoided.of(id.value(), bookingIdValue(), renterId.value(), voidReason));
    }

    private UUID bookingIdValue() {
        return Objects.isNull(bookingId) ? null : bookingId.value();
    }

    @Override
    public TripPaymentId getId() {
        return id;
    }
}
