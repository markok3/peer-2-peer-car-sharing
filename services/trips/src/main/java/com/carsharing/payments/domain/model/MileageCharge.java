package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.enums.MileageChargeStatus;
import com.carsharing.payments.domain.enums.MileageDisputeStatus;
import com.carsharing.payments.domain.enums.MileageRefundStatus;
import com.carsharing.payments.events.MileageChargeDisputed;
import com.carsharing.payments.events.MileageChargeFailed;
import com.carsharing.payments.events.MileageChargeOpened;
import com.carsharing.payments.events.MileageChargePaid;
import com.carsharing.payments.events.MileageChargeRefundFailed;
import com.carsharing.payments.events.MileageChargeRefunded;
import com.carsharing.payments.events.MileageDisputeDecided;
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
import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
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
 * Aggregate root: what a renter owes for the kilometres a trip went over its allowance, how it is paid, and the
 * renter's dispute of it (extra mileage v1, {@code docs/payments/extra-mileage-v1-charge-and-dispute.md}). One per
 * trip (id = the booking id), opened from Booking's {@code BookingCompleted} with the readings and the amount Booking
 * worked out.
 * <p>
 * Paying, like Turo's mileage fees: when the renter agreed at checkout, the trip's card is charged at once without
 * them ({@link #startAutomaticAttempt}, once); otherwise, or when the bank refused or wants the renter to confirm,
 * it is {@code DUE} and the renter pays it on the trip's page ({@link #startAttempt}). Each attempt is its own charge
 * at the provider ({@code mileage-charge:<id>:<attempt>}); an unfinished 3-D Secure attempt is cancelled before a new
 * one, so a late confirmation can never charge twice. A paid charge never changes, except by a refund our team
 * decides.
 * <p>
 * Disputing: the renter may dispute it once, with a reason, within the dispute window after it was opened
 * ({@link #dispute}); both sides see it, and our team decides what the renter still owes, from nothing to all of it
 * ({@link #decide}). What was paid above that goes back to the card ({@link #refundSent}); an unpaid charge is lowered
 * (or waived).
 * <p>
 * Also the persisted model (table {@code payments.mileage_charges}).
 */
@Entity
@Table(name = "mileage_charges", schema = "payments")
@Audited
@AuditTable(value = "mileage_charges_aud", schema = "payments")
@SQLDelete(sql = "UPDATE payments.mileage_charges SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class MileageCharge extends BaseAggregateRoot {

    /** Attempts per charge (card testing guard); more need our team. */
    public static final int MAX_ATTEMPTS = 10;
    public static final int MIN_REASON_LENGTH = 10;
    public static final int MAX_REASON_LENGTH = 1000;
    public static final int MIN_NOTE_LENGTH = 10;
    public static final int MAX_NOTE_LENGTH = 2000;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private MileageChargeId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id", updatable = false))
    private RenterId renterId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id", updatable = false))
    private HostId hostId;

    private String carName;

    // --- The trip's kilometres, as Booking worked them out ----------------------------------------------------------

    private int pickUpOdometerKm;

    private int returnOdometerKm;

    private int drivenKm;

    private int includedKm;

    private int extraKm;

    // --- Money (minor units of the settlement currency) -------------------------------------------------------------

    private String currency;

    private long feePerKmMinor;

    /** What the extra kilometres cost: {@code extraKm × feePerKm}. */
    private long amountMinor;

    /** What the renter owes: {@link #amountMinor}, or what our team decided on a dispute. */
    private long owedMinor;

    /** What the card was charged; 0 until paid. */
    private long paidMinor;

    @Enumerated(EnumType.STRING)
    private MileageChargeStatus status;

    private Instant openedAt;

    private Instant paidAt;

    // --- Attempts ---------------------------------------------------------------------------------------------------

    /** The renter agreed at checkout that it may be charged to the trip's card at check-out. */
    private boolean autoChargeAllowed;

    /** The card that paid for the trip: charged automatically once. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "auto_charge_card_id"))
    private SavedCardId autoChargeCardId;

    private int attempts;

    /** Whether the current attempt was the automatic charge (and not the renter paying). */
    private boolean lastAttemptAutomatic;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "card_id"))
    private SavedCardId cardId;

    private String cardBrand;

    @Column(name = "card_last4")
    private String cardLast4;

    /** The current attempt's charge request at the provider (a PaymentIntent at Stripe). */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "intent_ref"))
    private GatewayReference intent;

    /** The charged money at the provider, once paid. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "charge_ref"))
    private GatewayReference charge;

    /** Why the last attempt failed, in the bank's words for the renter; cleared by a new attempt. */
    private String lastFailure;

    // --- Dispute ----------------------------------------------------------------------------------------------------

    /** Until when the renter may dispute it. */
    private Instant disputeUntil;

    @Enumerated(EnumType.STRING)
    private MileageDisputeStatus disputeStatus;

    private String disputeReason;

    private Instant disputedAt;

    /** Our team's note, read by both sides. */
    private String decisionNote;

    /** The staff member who decided; never shown to the renter or the host. */
    private UUID decidedBy;

    private Instant decidedAt;

    // --- Refund after a decision ------------------------------------------------------------------------------------

    private long refundMinor;

    @Enumerated(EnumType.STRING)
    private MileageRefundStatus refundStatus;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "refund_ref"))
    private GatewayReference refund;

    private String refundFailure;

    private Instant refundedAt;

    /**
     * The renter owes {@code extraKm × feePerKm} for a trip that went over its allowance. The renter may dispute it
     * for {@code disputeWindow}.
     *
     * @param autoChargeAllowed the renter agreed at the trip's checkout that it may be charged automatically
     * @param tripCard          the card that paid for the trip, if known
     */
    public static MileageCharge open(MileageChargeId id, RenterId renterId, HostId hostId, String carName,
                                     int pickUpOdometerKm, int returnOdometerKm, int includedKm, int extraKm,
                                     Amount feePerKm, Amount amount, boolean autoChargeAllowed,
                                     SavedCardId tripCard, Instant now, Duration disputeWindow) {
        Guard.isTrue(returnOdometerKm >= pickUpOdometerKm, "the odometer can't go back during a trip");
        Guard.isTrue(includedKm >= 0, "includedKm must not be negative");
        Guard.isTrue(extraKm > 0, "a mileage charge needs kilometres over the allowance");
        Guard.isTrue(returnOdometerKm - pickUpOdometerKm - includedKm == extraKm,
                "the extra kilometres must be the driven kilometres over the allowance");
        Guard.notNull(feePerKm, "feePerKm");
        Guard.notNull(amount, "amount");
        Guard.isTrue(feePerKm.sameCurrencyAs(amount), "the fee and the amount must be in one currency");
        Guard.isTrue(feePerKm.isPositive() && amount.minor() == feePerKm.minor() * extraKm,
                "the amount must be the extra kilometres times the fee");
        MileageCharge charge = new MileageCharge();
        charge.id = Guard.notNull(id, "id");
        charge.renterId = Guard.notNull(renterId, "renterId");
        charge.hostId = Guard.notNull(hostId, "hostId");
        charge.carName = carName;
        charge.pickUpOdometerKm = pickUpOdometerKm;
        charge.returnOdometerKm = returnOdometerKm;
        charge.drivenKm = returnOdometerKm - pickUpOdometerKm;
        charge.includedKm = includedKm;
        charge.extraKm = extraKm;
        charge.currency = Currency.getInstance(amount.currency()).getCurrencyCode();
        charge.feePerKmMinor = feePerKm.minor();
        charge.amountMinor = amount.minor();
        charge.owedMinor = amount.minor();
        charge.status = MileageChargeStatus.DUE;
        charge.openedAt = Guard.notNull(now, "now");
        charge.disputeUntil = now.plus(Guard.notNull(disputeWindow, "disputeWindow"));
        charge.autoChargeAllowed = autoChargeAllowed;
        charge.autoChargeCardId = tripCard;
        charge.registerEvent(MileageChargeOpened.of(id.value(), renterId.value(), hostId.value(), carName,
                charge.drivenKm, includedKm, extraKm, charge.feePerKmMinor, charge.amountMinor, charge.currency,
                charge.disputeUntil, autoChargeAllowed));
        return charge;
    }

    /** What the extra kilometres cost before any decision. */
    public Amount amount() {
        return new Amount(amountMinor, currency);
    }

    /** What the renter still has to pay: nothing once paid or waived. */
    public Amount amountDue() {
        return new Amount(isSettled() ? 0 : owedMinor, currency);
    }

    public Amount feePerKm() {
        return new Amount(feePerKmMinor, currency);
    }

    public boolean isPaid() {
        return status == MileageChargeStatus.PAID;
    }

    /** Paid, or nothing left to pay. */
    public boolean isSettled() {
        return status == MileageChargeStatus.PAID || status == MileageChargeStatus.WAIVED;
    }

    /** Only the trip's renter and host see it. */
    public void ensureVisibleTo(UUID actor) {
        if (!renterId.value().equals(actor) && !hostId.value().equals(actor)) {
            throw new ForbiddenOperationException("This trip isn't yours");
        }
    }

    /** Only the renter who owes it pays or disputes it. */
    public void ensureOwedBy(RenterId renter) {
        if (!renterId.equals(renter)) {
            throw new ForbiddenOperationException("This payment isn't yours");
        }
    }

    // --- Paying -----------------------------------------------------------------------------------------------------

    /** Whether the trip's card may be charged now without the renter: agreed at checkout, and not tried yet. */
    public boolean isDueForAutomaticCharge() {
        return autoChargeAllowed && attempts == 0 && status == MileageChargeStatus.DUE && owedMinor > 0;
    }

    /** The trip's card is charged at check-out, as the renter agreed when they booked. Once only. */
    public void startAutomaticAttempt(SavedCard card) {
        Guard.isTrue(isDueForAutomaticCharge(), "no automatic charge is due");
        Guard.isTrue(card.getRenterId().equals(renterId), "only the renter's own card is charged");
        begin(card, true);
    }

    /**
     * The renter pays with {@code card} (theirs, usable: checked by their {@link PaymentProfile}). Starts a new
     * attempt.
     *
     * @return the unfinished attempt's charge request to cancel first, if one waits for 3-D Secure
     */
    public Optional<GatewayReference> startAttempt(RenterId renter, SavedCard card) {
        ensureOwedBy(renter);
        return begin(card, false);
    }

    private Optional<GatewayReference> begin(SavedCard card, boolean automatic) {
        Guard.notNull(card, "card");
        switch (status) {
            case PAID -> throw new BusinessRuleViolationException("The extra kilometres are already paid");
            case WAIVED -> throw new BusinessRuleViolationException("You don't owe anything for the extra kilometres");
            case PAYING, PROCESSING -> throw new BusinessRuleViolationException(
                    "Your bank is still processing the last payment. Check again in a moment.");
            default -> {
                // DUE or ACTION_REQUIRED: a new attempt
            }
        }
        if (attempts >= MAX_ATTEMPTS) {
            throw new BusinessRuleViolationException(
                    "This payment was tried too often. Contact support and we'll help you settle it.");
        }
        Optional<GatewayReference> unfinished = status == MileageChargeStatus.ACTION_REQUIRED
                ? Optional.ofNullable(intent) : Optional.empty();
        this.attempts++;
        this.cardId = card.getId();
        this.cardBrand = card.getDetails().brand();
        this.cardLast4 = card.getDetails().last4();
        this.intent = null;
        this.lastFailure = null;
        this.lastAttemptAutomatic = automatic;
        this.status = MileageChargeStatus.PAYING;
        return unfinished;
    }

    /** The idempotency key of the current attempt: the same attempt sent again is the same charge. */
    public String attemptKey() {
        return "mileage-charge:%s:%d".formatted(id, attempts);
    }

    /** An attempt whose answer never came back (the provider was unreachable): it can be sent again as it was. */
    public boolean isInterrupted() {
        return status == MileageChargeStatus.PAYING && Objects.isNull(intent);
    }

    /** The bank wants the renter to confirm with 3-D Secure. */
    public void actionRequired(GatewayReference answered) {
        if (isCurrent(answered) && !isSettled()) {
            this.intent = answered;
            this.status = MileageChargeStatus.ACTION_REQUIRED;
        }
    }

    /** The provider is still settling the payment. */
    public void processing(GatewayReference answered) {
        if (isCurrent(answered) && !isSettled()) {
            this.intent = answered;
            this.status = MileageChargeStatus.PROCESSING;
        }
    }

    /**
     * The card was charged. Any attempt's charge counts (an old one confirmed late is still the renter's money);
     * once paid, nothing changes.
     *
     * @param chargedMinor what the attempt charged (the amount due when it was sent)
     * @return whether this answer paid the charge now
     */
    public boolean paid(GatewayReference answered, GatewayReference charged, long chargedMinor, Instant now) {
        if (isSettled()) {
            return false;
        }
        this.intent = Guard.notNull(answered, "intent");
        this.charge = charged;
        this.paidMinor = chargedMinor;
        this.status = MileageChargeStatus.PAID;
        this.paidAt = Guard.notNull(now, "now");
        this.lastFailure = null;
        registerEvent(MileageChargePaid.of(id.value(), renterId.value(), hostId.value(), carName, extraKm, paidMinor,
                currency, Objects.isNull(charged) ? null : charged.value(), now, lastAttemptAutomatic));
        return true;
    }

    /** The bank refused, or the attempt was cancelled: the amount is due again, paid on the trip's page. */
    public void failed(GatewayReference answered, String reason) {
        if (isSettled() || !isCurrent(answered)) {
            return;
        }
        this.intent = Objects.requireNonNullElse(answered, this.intent);
        this.status = MileageChargeStatus.DUE;
        String why = Objects.requireNonNullElse(reason, "Your bank didn't confirm this payment");
        this.lastFailure = why.length() > 300 ? why.substring(0, 300) : why;
        if (lastAttemptAutomatic) {
            registerEvent(MileageChargeFailed.of(id.value(), renterId.value(), hostId.value(), carName, extraKm,
                    owedMinor, currency, lastFailure));
            this.lastAttemptAutomatic = false;
        }
    }

    /**
     * The renter agreed to an automatic charge, but has no card left to charge (removed or expired): they pay on the
     * trip's page, told like after a refused charge.
     */
    public void noCardForAutomaticCharge() {
        Guard.isTrue(isDueForAutomaticCharge(), "no automatic charge is due");
        this.lastFailure = "No saved card to charge";
        registerEvent(MileageChargeFailed.of(id.value(), renterId.value(), hostId.value(), carName, extraKm,
                owedMinor, currency, lastFailure));
    }

    /** Whether an answer is about the current attempt (its first answer, or the request it already has). */
    private boolean isCurrent(GatewayReference answered) {
        return Objects.isNull(intent) || Objects.isNull(answered) || intent.equals(answered);
    }

    // --- Dispute ----------------------------------------------------------------------------------------------------

    /** Whether the renter may still dispute it: within the window, once, and something is owed. */
    public boolean isDisputable(Instant now) {
        return Objects.isNull(disputeStatus) && now.isBefore(disputeUntil) && status != MileageChargeStatus.WAIVED;
    }

    /**
     * The renter disputes the extra kilometres (a wrong odometer reading, a detour the host asked for, ...), once,
     * before {@link #disputeUntil}. Our team decides; until then a paid charge stays paid and an unpaid one may still
     * be paid.
     */
    public void dispute(RenterId renter, String reason, Instant now) {
        ensureOwedBy(renter);
        if (Objects.nonNull(disputeStatus)) {
            throw new BusinessRuleViolationException("You already disputed these extra kilometres");
        }
        if (status == MileageChargeStatus.WAIVED) {
            throw new BusinessRuleViolationException("You don't owe anything for the extra kilometres");
        }
        if (!Guard.notNull(now, "now").isBefore(disputeUntil)) {
            throw new BusinessRuleViolationException("These extra kilometres could be disputed until %s"
                    .formatted(disputeUntil));
        }
        String text = Objects.requireNonNullElse(reason, "").strip();
        if (text.length() < MIN_REASON_LENGTH || text.length() > MAX_REASON_LENGTH) {
            throw new BusinessRuleViolationException("Tell us in %d to %d characters why the charge is wrong"
                    .formatted(MIN_REASON_LENGTH, MAX_REASON_LENGTH));
        }
        this.disputeStatus = MileageDisputeStatus.OPEN;
        this.disputeReason = text;
        this.disputedAt = now;
        registerEvent(MileageChargeDisputed.of(id.value(), renterId.value(), hostId.value(), carName,
                pickUpOdometerKm, returnOdometerKm, drivenKm, includedKm, extraKm, amountMinor, currency, text,
                isPaid(), now));
    }

    /**
     * Our team decides an open dispute: the renter owes {@code owed} (from nothing to the whole amount; the outcome
     * follows from it), with a note both sides read. A paid charge gives back what was paid above it (a refund to
     * send, {@link #refundToSend}); an unpaid one is lowered, or waived when nothing is owed. Not while a payment is
     * under way: its answer comes first.
     */
    public void decide(UUID staffId, Amount owed, String note, Instant now) {
        Guard.notNull(staffId, "staffId");
        Guard.notNull(owed, "owed");
        if (disputeStatus != MileageDisputeStatus.OPEN) {
            throw new BusinessRuleViolationException("Only an open dispute can be decided");
        }
        if (status == MileageChargeStatus.PAYING || status == MileageChargeStatus.PROCESSING) {
            throw new BusinessRuleViolationException(
                    "A payment of this charge is under way. Decide once the bank answered.");
        }
        Guard.isTrue(owed.currency().equals(currency), "the amount owed must be in " + currency);
        Guard.isTrue(owed.minor() >= 0 && owed.minor() <= amountMinor,
                "the renter owes from nothing to the whole charge");
        String text = Objects.requireNonNullElse(note, "").strip();
        if (text.length() < MIN_NOTE_LENGTH || text.length() > MAX_NOTE_LENGTH) {
            throw new BusinessRuleViolationException("Explain the decision to both sides in %d to %d characters"
                    .formatted(MIN_NOTE_LENGTH, MAX_NOTE_LENGTH));
        }
        this.owedMinor = owed.minor();
        this.disputeStatus = owed.minor() == amountMinor ? MileageDisputeStatus.UPHELD
                : owed.minor() == 0 ? MileageDisputeStatus.CANCELLED : MileageDisputeStatus.REDUCED;
        this.decisionNote = text;
        this.decidedBy = staffId;
        this.decidedAt = Guard.notNull(now, "now");
        if (isPaid() && paidMinor > owedMinor) {
            this.refundMinor = paidMinor - owedMinor;
            this.refundStatus = MileageRefundStatus.PENDING;
        } else if (!isPaid() && owedMinor == 0) {
            this.status = MileageChargeStatus.WAIVED;
            this.lastFailure = null;
        }
        registerEvent(MileageDisputeDecided.of(id.value(), renterId.value(), hostId.value(), carName,
                disputeStatus.name(), amountMinor, owedMinor, refundMinor, currency, text, staffId, now));
    }

    /** The refund our team decided, still to be sent to the provider (or re-read from it). */
    public Optional<Amount> refundToSend() {
        return refundStatus == MileageRefundStatus.PENDING && Objects.isNull(refund)
                ? Optional.of(new Amount(refundMinor, currency)) : Optional.empty();
    }

    /** The idempotency key of the decided refund: sending it again is the same refund. */
    public String refundKey() {
        return "mileage-refund:%s".formatted(id);
    }

    /** What the provider answered about the refund; only a pending refund changes, and only forward. */
    public void refundSent(GatewayReference sent, boolean succeeded, boolean failed, String reason, Instant now) {
        if (refundStatus != MileageRefundStatus.PENDING) {
            return;
        }
        this.refund = Objects.requireNonNullElse(sent, this.refund);
        if (succeeded) {
            this.refundStatus = MileageRefundStatus.SUCCEEDED;
            this.refundedAt = Guard.notNull(now, "now");
            registerEvent(MileageChargeRefunded.of(id.value(), renterId.value(), hostId.value(), refundMinor,
                    currency, Objects.isNull(refund) ? null : refund.value(), now));
        } else if (failed) {
            this.refundStatus = MileageRefundStatus.FAILED;
            this.refundFailure = Objects.requireNonNullElse(reason, "refused by the provider");
            registerEvent(MileageChargeRefundFailed.of(id.value(), renterId.value(), refundMinor, currency,
                    refundFailure));
        }
    }

    @Override
    public MileageChargeId getId() {
        return id;
    }
}
