package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.enums.CancellingSide;
import com.carsharing.payments.domain.enums.DisputeStatus;
import com.carsharing.payments.domain.enums.TripPaymentStatus;
import com.carsharing.payments.events.TripPaymentAuthorized;
import com.carsharing.payments.events.TripPaymentCaptured;
import com.carsharing.payments.events.TripPaymentDisputeClosed;
import com.carsharing.payments.events.TripPaymentDisputed;
import com.carsharing.payments.events.TripPaymentFailed;
import com.carsharing.payments.events.TripPaymentRefundFailed;
import com.carsharing.payments.events.TripPaymentRefunded;
import com.carsharing.payments.events.TripPaymentVoided;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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
import org.hibernate.envers.NotAudited;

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
 *   <li>Only an authorized, unexpired hold can be charged; a charged payment is never voided, it is refunded.</li>
 *   <li>Never more is paid back than was charged. A cancelled booking is refunded once, by the {@link RefundPolicy}
 *       the payment was made under. An early return is refunded once, by what the host chose to give back.</li>
 *   <li>Only a charged payment can be disputed, for at most what was charged and in its currency. A dispute only moves
 *       from open to won or lost, as the provider says, and never reopens.</li>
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

    /** The charged money at the provider, once charged (the source of the host's payout); opaque. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "charge_ref"))
    private GatewayReference charge;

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

    /** The {@link RefundPolicy} version this payment was made under. */
    private int refundPolicyVersion;

    /**
     * Claims v3: the version of the checkout terms by which the renter agreed that a damage claim about this trip may
     * be charged to their saved card when they don't pay it in time; {@code null} when they didn't (or before v3).
     */
    private Integer claimTermsVersion;

    private Instant claimTermsAcceptedAt;

    /**
     * Delivery v1: the part of {@link #amount} that pays for delivery, in minor units (0 without delivery). Always paid
     * back when the trip is cancelled ({@link RefundPolicy}).
     */
    private long deliveryFeeMinor;

    /** Delivery v1: where the host brings the car, as quoted; {@code null} without delivery. */
    @Embedded
    @AttributeOverride(name = "airportCode", column = @Column(name = "delivery_airport_code", updatable = false))
    @AttributeOverride(name = "address", column = @Column(name = "delivery_address", updatable = false))
    @AttributeOverride(name = "latitude", column = @Column(name = "delivery_latitude", updatable = false))
    @AttributeOverride(name = "longitude", column = @Column(name = "delivery_longitude", updatable = false))
    private DeliveryPlace delivery;

    /** Paid back so far (succeeded refunds), in minor units. */
    private long refundedMinor;

    @OneToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.EAGER)
    @JoinColumn(name = "trip_payment_id", insertable = false, updatable = false)
    @OrderBy("requestedAt")
    @NotAudited
    private List<Refund> refunds;

    @OneToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.EAGER)
    @JoinColumn(name = "trip_payment_id", insertable = false, updatable = false)
    @OrderBy("openedAt")
    @NotAudited
    private List<Dispute> disputes;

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
        this.refundPolicyVersion = RefundPolicy.CURRENT.version();
        this.refunds = new ArrayList<>();
        this.disputes = new ArrayList<>();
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

    /**
     * Delivery v1: the quoted trip is delivered to this place for this fee (part of the amount). Set once, before the
     * hold is asked for.
     */
    public void deliverTo(DeliveryPlace place, Amount fee) {
        if (Objects.isNull(place)) {
            return;
        }
        Guard.notNull(fee, "deliveryFee");
        Guard.isTrue(status == TripPaymentStatus.AUTHORIZING && Objects.isNull(hold),
                "the delivery is set before the hold");
        Guard.isTrue(fee.sameCurrencyAs(amount) && fee.minor() <= amount.minor(),
                "the delivery fee must be part of the amount");
        this.delivery = place;
        this.deliveryFeeMinor = fee.minor();
    }

    /** Claims v3: the renter agreed at checkout to the damage claim terms of {@code policy}. Set once, before the hold. */
    public void acceptClaimTerms(ClaimCollectionPolicy policy, Instant now) {
        Guard.notNull(policy, "policy");
        Guard.isTrue(status == TripPaymentStatus.AUTHORIZING && Objects.isNull(hold),
                "the claim terms are accepted before the hold");
        this.claimTermsVersion = policy.termsVersion();
        this.claimTermsAcceptedAt = Guard.notNull(now, "now");
    }

    /** Whether the trip's security deposit hold may be renewed without the renter (security deposit v1). */
    public boolean allowsDepositRenewals() {
        return Objects.nonNull(claimTermsVersion) && claimTermsVersion >= ClaimCollectionPolicy.DEPOSIT_TERMS_VERSION;
    }

    /**
     * Whether the kilometres this trip goes over its allowance may be charged to the trip's card at check-out
     * (extra mileage v1): the renter agreed to checkout terms that cover it.
     */
    public boolean allowsAutomaticMileageCharges() {
        return Objects.nonNull(claimTermsVersion) && claimTermsVersion >= ClaimCollectionPolicy.MILEAGE_TERMS_VERSION;
    }

    /** Whether a damage claim about this trip may be charged to the renter's saved card (claims v3). */
    public boolean allowsAutomaticClaimCharges() {
        return Objects.nonNull(claimTermsVersion);
    }

    public Optional<DeliveryPlace> deliveryPlace() {
        return Optional.ofNullable(delivery);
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
    public void captured(GatewayReference chargeAtProvider, Instant now) {
        if (status.wasCharged()) {
            return;
        }
        if (status != TripPaymentStatus.AUTHORIZED) {
            throw new IllegalStateException("Trip payment " + id + " was charged while " + status);
        }
        this.status = TripPaymentStatus.CAPTURED;
        this.capturedAt = Guard.notNull(now, "now");
        this.charge = chargeAtProvider;
        registerEvent(TripPaymentCaptured.of(id.value(), bookingIdValue(), renterId.value(), hostId.value(),
                listingId.value(), period.startDate(), period.endDate(), amount.minor(), amount.currency(),
                capturedAt, carName, Objects.isNull(chargeAtProvider) ? null : chargeAtProvider.value()));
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
        if (status.wasCharged()) {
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

    /**
     * How much a cancellation now would pay back, by this payment's refund policy (nothing before it is charged: then
     * the hold is released instead).
     *
     * @param pickUpStarts the start of the pick-up day in the platform's time zone
     */
    public long cancellationRefund(CancellingSide side, Instant pickUpStarts, Instant cancelledAt) {
        if (!status.isCharged()) {
            return 0;
        }
        long due = RefundPolicy.version(refundPolicyVersion).refundFor(side, amount.minor(), deliveryFeeMinor,
                period.days(),
                pickUpStarts, capturedAt, cancelledAt);
        return Math.min(due, refundableMinor());
    }

    /**
     * The booking this payment charged was cancelled: asks for the refund the policy gives. Once per payment: a
     * repeated cancellation returns the refund already asked for.
     *
     * @return the refund, or empty when nothing is paid back (a late cancellation of a one-day trip)
     */
    public Optional<Refund> refundCancellation(RefundId refundId, CancellingSide side, Instant pickUpStarts,
                                               Instant cancelledAt) {
        Optional<Refund> earlier = refunds.stream()
                .filter(refund -> Refund.BOOKING_CANCELLED.equals(refund.getReason())).findFirst();
        if (earlier.isPresent()) {
            return earlier;
        }
        if (!status.isCharged()) {
            throw new BusinessRuleViolationException("Only a charged payment can be refunded (" + status + ")");
        }
        long due = cancellationRefund(side, pickUpStarts, cancelledAt);
        if (due <= 0) {
            return Optional.empty();
        }
        Refund refund = Refund.request(refundId, id, due, Refund.BOOKING_CANCELLED, cancelledAt);
        refunds.add(refund);
        return Optional.of(refund);
    }

    /**
     * The renter returned the car early and the host chose to give back {@code given} of the unused days' price
     * (Booking decided the most the host may give). Once per payment: a repeated request returns the refund already
     * asked for. Never more than is still refundable: what is left is given back, so a late or repeated event never
     * fails.
     *
     * @return the refund, or empty when nothing is paid back (nothing given, nothing left, or never charged)
     */
    public Optional<Refund> refundEarlyReturn(RefundId refundId, Amount given, Instant now) {
        Guard.notNull(given, "given");
        Optional<Refund> earlier = refunds.stream()
                .filter(refund -> Refund.EARLY_RETURN.equals(refund.getReason())).findFirst();
        if (earlier.isPresent()) {
            return earlier;
        }
        if (!given.currency().equals(amount.currency())) {
            throw new BusinessRuleViolationException("Refunds are in %s, the trip's currency"
                    .formatted(amount.currency()));
        }
        if (!status.isCharged()) {
            return Optional.empty();
        }
        long due = Math.min(given.minor(), refundableMinor());
        if (due <= 0) {
            return Optional.empty();
        }
        Refund refund = Refund.request(refundId, id, due, Refund.EARLY_RETURN, Guard.notNull(now, "now"));
        refunds.add(refund);
        return Optional.of(refund);
    }

    /**
     * Our support team gives {@code amount} back as a gesture (support v6), borne by the platform. Never more than is
     * still refundable; an agent gives at most {@code agentLimit} per trip in all (goodwill refunds that didn't fail),
     * above that only a supervisor.
     */
    public Refund refundGoodwill(RefundId refundId, Amount amount, UUID staffId, boolean bySupervisor,
                                 Amount agentLimit, String note, UUID caseId, Instant now) {
        Guard.notNull(amount, "amount");
        if (!status.isCharged()) {
            throw new BusinessRuleViolationException("Only a charged trip can get a goodwill refund (" + status + ")");
        }
        if (!amount.currency().equals(this.amount.currency())) {
            throw new BusinessRuleViolationException("Refunds are in %s, the trip's currency"
                    .formatted(this.amount.currency()));
        }
        if (amount.minor() <= 0) {
            throw new BusinessRuleViolationException("A goodwill refund must pay something back");
        }
        if (amount.minor() > refundableMinor()) {
            throw new BusinessRuleViolationException("At most %s %s can still be paid back for this trip"
                    .formatted(new Amount(refundableMinor(), this.amount.currency()).major(), this.amount.currency()));
        }
        if (!bySupervisor && goodwillRefundedMinor() + amount.minor() > agentLimit.minor()) {
            throw new ForbiddenOperationException("Goodwill refunds above %s %s per trip need a supervisor"
                    .formatted(agentLimit.major(), agentLimit.currency()));
        }
        Refund refund = Refund.goodwill(refundId, id, amount.minor(), staffId, note, caseId, Guard.notNull(now, "now"));
        refunds.add(refund);
        return refund;
    }

    /** What our support team gave back as goodwill so far (refunds that didn't fail). */
    public long goodwillRefundedMinor() {
        return refunds.stream().filter(Refund::isGoodwill).filter(refund -> !refund.isFailed())
                .mapToLong(Refund::getAmountMinor).sum();
    }

    /** Charged minus paid back minus refunds still on their way. */
    public long refundableMinor() {
        long pending = refunds.stream().filter(Refund::isPending).mapToLong(Refund::getAmountMinor).sum();
        return amount.minor() - refundedMinor - pending;
    }

    public Refund refund(RefundId refundId) {
        return refunds.stream().filter(refund -> refund.getId().equals(refundId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Trip payment " + id + " has no refund " + refundId));
    }

    /** The provider took the refund and is still paying it back. */
    public void refundPending(RefundId refundId, GatewayReference refundAtProvider) {
        refund(refundId).recordAtProvider(refundAtProvider);
    }

    /** The money is back on the renter's card. Repeated news changes nothing. */
    public void refundSucceeded(RefundId refundId, GatewayReference refundAtProvider, Instant now) {
        Refund refund = refund(refundId);
        refund.recordAtProvider(refundAtProvider);
        if (!refund.isPending()) {
            return;
        }
        refund.succeeded(now);
        this.refundedMinor += refund.getAmountMinor();
        this.status = refundedMinor >= amount.minor() ? TripPaymentStatus.REFUNDED : TripPaymentStatus.PARTLY_REFUNDED;
        registerEvent(TripPaymentRefunded.of(id.value(), refundId.value(), bookingIdValue(), renterId.value(),
                hostId.value(), refund.getAmountMinor(), refundedMinor, amount.minor(), amount.currency(),
                refund.getReason(), refund.getGatewayReference().value(), now));
    }

    /** The bank refused the refund: the renter is still owed it (staff follow up). */
    public void refundFailed(RefundId refundId, GatewayReference refundAtProvider, String reason, Instant now) {
        Refund refund = refund(refundId);
        if (Objects.nonNull(refundAtProvider)) {
            refund.recordAtProvider(refundAtProvider);
        }
        if (!refund.isPending()) {
            return;
        }
        refund.failed(reason, now);
        registerEvent(TripPaymentRefundFailed.of(id.value(), refundId.value(), bookingIdValue(), renterId.value(),
                refund.getAmountMinor(), amount.currency(), refund.getFailureReason()));
    }

    /**
     * The provider says the renter's bank disputes this payment's charge (re-read from the provider, never from the
     * webhook body). The first news opens the dispute here; news of the bank's decision closes it. Repeated or late
     * news changes nothing.
     *
     * @param newId the id for the dispute if it is new
     */
    public void disputeChanged(DisputeId newId, GatewayReference disputeAtProvider, long amountMinor, String currency,
                               DisputeStatus decision, String reason, Instant respondBy, Instant now) {
        Guard.notNull(disputeAtProvider, "dispute");
        Guard.notNull(decision, "decision");
        Dispute dispute = disputes.stream().filter(candidate -> candidate.isAbout(disputeAtProvider)).findFirst()
                .orElse(null);
        if (Objects.isNull(dispute)) {
            if (Objects.isNull(charge) || !status.wasCharged()) {
                throw new IllegalStateException("Trip payment " + id + " was disputed before it was charged");
            }
            if (!amount.currency().equals(currency) || amountMinor <= 0 || amountMinor > amount.minor()) {
                throw new IllegalStateException("Dispute " + disputeAtProvider + " of trip payment " + id
                        + " is for " + amountMinor + " " + currency + ", the payment was " + amount);
            }
            dispute = Dispute.open(newId, id, disputeAtProvider, amountMinor, reason, respondBy, now);
            disputes.add(dispute);
            registerEvent(TripPaymentDisputed.of(id.value(), dispute.getId().value(), bookingIdValue(),
                    renterId.value(), hostId.value(), dispute.getAmountMinor(), amount.currency(),
                    dispute.getReason(), disputeAtProvider.value(), now));
        }
        dispute.respondBy(respondBy);
        if (decision.isClosed() && dispute.close(decision, now)) {
            registerEvent(TripPaymentDisputeClosed.of(id.value(), dispute.getId().value(), bookingIdValue(),
                    renterId.value(), hostId.value(), decision.name(), dispute.getAmountMinor(), amount.currency(),
                    disputeAtProvider.value(), now));
        }
    }

    /** Whether the renter's bank is disputing this payment right now. */
    public boolean isDisputed() {
        return disputes.stream().anyMatch(Dispute::isOpen);
    }

    private UUID bookingIdValue() {
        return Objects.isNull(bookingId) ? null : bookingId.value();
    }

    @Override
    public TripPaymentId getId() {
        return id;
    }
}
