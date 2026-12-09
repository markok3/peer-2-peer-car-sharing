package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.enums.ClaimChargeStatus;
import com.carsharing.payments.domain.enums.ClaimCollectionStep;
import com.carsharing.payments.events.ClaimAutoChargeFailed;
import com.carsharing.payments.events.ClaimChargeCoveredByPlatform;
import com.carsharing.payments.events.ClaimChargeEscalated;
import com.carsharing.payments.events.ClaimChargeOverdue;
import com.carsharing.payments.events.ClaimChargePaid;
import com.carsharing.payments.events.ClaimChargeReminderIssued;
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
import java.time.Instant;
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
 * Aggregate root: what a renter owes for a damage claim and how they pay it (claims v2,
 * {@code docs/claims/damage-claims-v2-resolution-centre-and-payment.md}). Opened when the renter accepts a claim or
 * our team approves an amount; the renter pays it themselves with a saved card, like Airbnb's Resolution Center.
 * <p>
 * Claims v3 ({@code docs/claims/damage-claims-v3-unpaid-claims-collection.md}): when it isn't paid in time it is
 * collected like Turo's unpaid invoices, step by step ({@link #collectionStep}, {@link ClaimCollectionPolicy}): a
 * reminder, then overdue (the renter can't book), automatic charges of the saved card when the renter agreed to them
 * at checkout, our team's attention, and finally the platform paying the host. The renter still owes it after that.
 * <p>
 * Each attempt is its own charge at the provider ({@code claim-charge:<id>:<attempt>} as idempotency key). Before a
 * new attempt, an unfinished one (waiting for 3-D Secure) is cancelled first ({@link #startAttempt} returns it), so a
 * late confirmation of an old attempt can never charge twice. A refused attempt goes back to {@code DUE}; a paid one
 * never changes again.
 * <p>
 * Also the persisted model (table {@code payments.claim_charges}).
 */
@Entity
@Table(name = "claim_charges", schema = "payments")
@Audited
@AuditTable(value = "claim_charges_aud", schema = "payments")
@SQLDelete(sql = "UPDATE payments.claim_charges SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class ClaimCharge extends BaseAggregateRoot {

    /** Attempts per claim (card testing guard); more need our team. */
    public static final int MAX_ATTEMPTS = 10;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ClaimChargeId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id", updatable = false))
    private RenterId renterId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id", updatable = false))
    private HostId hostId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "booking_id", updatable = false))
    private BookingId bookingId;

    private String carName;

    @Embedded
    private Amount amount;

    @Enumerated(EnumType.STRING)
    private ClaimChargeStatus status;

    /** Attempts made so far; the current one is number {@code attempts}. */
    private int attempts;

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

    private Instant dueSince;

    private Instant paidAt;

    // --- Collection (claims v3) ------------------------------------------------------------------------------------

    /** The renter agreed at checkout of this trip that the claim may be charged to their saved card. */
    private boolean autoChargeAllowed;

    /** The card that paid for the trip: charged automatically while it can be. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "auto_charge_card_id"))
    private SavedCardId autoChargeCardId;

    private Instant remindedAt;

    private Instant overdueAt;

    /** Automatic charges tried so far (they count toward {@link #MAX_ATTEMPTS} too). */
    private int autoAttempts;

    private Instant nextAutoChargeAt;

    /** Whether the current attempt was an automatic charge (and not the renter paying). */
    private boolean lastAttemptAutomatic;

    private Instant escalatedAt;

    /** When the platform paid the host from its protection fund. */
    private Instant coveredAt;

    /**
     * Security deposit v1: the part of {@link #amount} the trip's security deposit paid. The renter pays only the rest
     * ({@link #amountDue}); the deposit's money reaches the host on its own ({@code SecurityDepositApplied}).
     */
    private long depositMinor;

    private ClaimCharge(ClaimChargeId id, RenterId renterId, HostId hostId, BookingId bookingId, String carName,
                        Amount amount, long depositMinor, boolean autoChargeAllowed, SavedCardId tripCard,
                        Instant now) {
        this.id = Guard.notNull(id, "id");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.bookingId = Guard.notNull(bookingId, "bookingId");
        this.carName = carName;
        this.amount = Guard.notNull(amount, "amount");
        Guard.isTrue(amount.isPositive(), "A claim charge must be above zero");
        this.status = ClaimChargeStatus.DUE;
        this.dueSince = Guard.notNull(now, "now");
        this.autoChargeAllowed = autoChargeAllowed;
        this.autoChargeCardId = tripCard;
        Guard.isTrue(depositMinor >= 0 && depositMinor <= amount.minor(), "the deposit pays at most the claim");
        this.depositMinor = depositMinor;
        if (depositMinor == amount.minor()) {
            // The deposit paid all of it: nothing is left for the renter to pay.
            this.status = ClaimChargeStatus.PAID;
            this.paidAt = now;
            registerEvent(ClaimChargePaid.of(id.value(), bookingId.value(), renterId.value(), hostId.value(), carName,
                    0, amount.currency(), null, now, false, false, depositMinor));
        }
    }

    /**
     * The renter owes {@code amount} for the claim: accepted by them, or approved by our team.
     *
     * @param depositMinor      what the trip's security deposit already paid of it (security deposit v1); all of it
     *                          pays the claim at once
     * @param autoChargeAllowed the renter agreed at the trip's checkout that it may be charged automatically
     * @param tripCard          the card that paid for the trip, if known
     */
    public static ClaimCharge open(ClaimChargeId id, RenterId renterId, HostId hostId, BookingId bookingId,
                                   String carName, Amount amount, long depositMinor, boolean autoChargeAllowed,
                                   SavedCardId tripCard, Instant now) {
        return new ClaimCharge(id, renterId, hostId, bookingId, carName, amount, depositMinor, autoChargeAllowed,
                tripCard, now);
    }

    /** What the trip's security deposit paid of the claim (security deposit v1). */
    public Amount depositPaid() {
        return new Amount(depositMinor, amount.currency());
    }

    /** What the renter pays: the claim less what the security deposit paid. */
    public Amount amountDue() {
        return new Amount(amount.minor() - depositMinor, amount.currency());
    }

    /** Only the renter who owes it sees or pays it. */
    public void ensureOwedBy(RenterId renter) {
        if (!renterId.equals(renter)) {
            throw new ForbiddenOperationException("This payment isn't yours");
        }
    }

    /**
     * The renter pays with {@code card} (theirs, usable: checked by their {@link PaymentProfile}). Starts a new
     * attempt.
     *
     * @return the unfinished attempt's charge request to cancel first, if one waits for 3-D Secure
     */
    public Optional<GatewayReference> startAttempt(RenterId renter, SavedCard card, Instant now) {
        ensureOwedBy(renter);
        return begin(card, false);
    }

    /**
     * Claims v3: the overdue claim is charged to the renter's saved card without them, as they agreed at checkout.
     * Only when {@link #collectionStep} says so. The next automatic try is planned at once (a failure keeps it).
     *
     * @return the unfinished attempt's charge request to cancel first, if one waits for 3-D Secure
     */
    public Optional<GatewayReference> startAutomaticAttempt(SavedCard card, Instant now,
                                                            ClaimCollectionPolicy policy) {
        Guard.isTrue(collectionStep(now, policy).filter(ClaimCollectionStep.CHARGE_AUTOMATICALLY::equals).isPresent(),
                "no automatic charge is due");
        Guard.isTrue(card.getRenterId().equals(renterId), "only the renter's own card is charged");
        Optional<GatewayReference> unfinished = begin(card, true);
        this.autoAttempts++;
        this.nextAutoChargeAt = autoAttempts < policy.maxAutoAttempts() ? now.plus(policy.retryAfter()) : null;
        return unfinished;
    }

    /**
     * Claims v3: an automatic charge was due, but the renter has no card it could go to (all removed or expired). It
     * counts as a failed try.
     */
    public void noCardToChargeAutomatically(Instant now, ClaimCollectionPolicy policy) {
        Guard.isTrue(collectionStep(now, policy).filter(ClaimCollectionStep.CHARGE_AUTOMATICALLY::equals).isPresent(),
                "no automatic charge is due");
        this.autoAttempts++;
        this.nextAutoChargeAt = autoAttempts < policy.maxAutoAttempts() ? now.plus(policy.retryAfter()) : null;
        this.lastFailure = "You have no saved card we could charge. Add one and pay in the Resolution centre.";
        registerEvent(ClaimAutoChargeFailed.of(id.value(), bookingId.value(), renterId.value(), hostId.value(),
                carName, amountDue().minor(), amount.currency(), lastFailure, nextAutoChargeAt));
    }

    private Optional<GatewayReference> begin(SavedCard card, boolean automatic) {
        Guard.notNull(card, "card");
        switch (status) {
            case PAID -> throw new BusinessRuleViolationException("This claim is already paid");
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
        Optional<GatewayReference> unfinished = status == ClaimChargeStatus.ACTION_REQUIRED
                ? Optional.ofNullable(intent) : Optional.empty();
        this.attempts++;
        this.cardId = card.getId();
        this.cardBrand = card.getDetails().brand();
        this.cardLast4 = card.getDetails().last4();
        this.intent = null;
        this.lastFailure = null;
        this.lastAttemptAutomatic = automatic;
        this.status = ClaimChargeStatus.PAYING;
        return unfinished;
    }

    /** The idempotency key of the current attempt: the same attempt sent again is the same charge. */
    public String attemptKey() {
        return "claim-charge:%s:%d".formatted(id, attempts);
    }

    /** An attempt whose answer never came back (the provider was unreachable): it can be sent again as it was. */
    public boolean isInterrupted() {
        return status == ClaimChargeStatus.PAYING && Objects.isNull(intent);
    }

    // --- What the provider answered (read from the provider, never from the browser) -------------------------------

    /** The bank wants the renter to confirm with 3-D Secure. */
    public void actionRequired(GatewayReference intent) {
        if (isCurrent(intent) && status != ClaimChargeStatus.PAID) {
            this.intent = intent;
            this.status = ClaimChargeStatus.ACTION_REQUIRED;
        }
    }

    /** The provider is still settling the payment. */
    public void processing(GatewayReference intent) {
        if (isCurrent(intent) && status != ClaimChargeStatus.PAID) {
            this.intent = intent;
            this.status = ClaimChargeStatus.PROCESSING;
        }
    }

    /**
     * The card was charged. Any attempt's charge counts (an old one confirmed late is still the renter's money);
     * once paid, nothing changes.
     *
     * @return whether this answer paid the claim now
     */
    public boolean paid(GatewayReference intent, GatewayReference charge, Instant now) {
        if (status == ClaimChargeStatus.PAID) {
            return false;
        }
        this.intent = Guard.notNull(intent, "intent");
        this.charge = charge;
        this.status = ClaimChargeStatus.PAID;
        this.paidAt = Guard.notNull(now, "now");
        this.lastFailure = null;
        this.nextAutoChargeAt = null;
        registerEvent(ClaimChargePaid.of(id.value(), bookingId.value(), renterId.value(), hostId.value(), carName,
                amountDue().minor(), amount.currency(), Objects.isNull(charge) ? null : charge.value(), now,
                lastAttemptAutomatic, Objects.nonNull(coveredAt), depositMinor));
        return true;
    }

    /** The bank refused, or the attempt was cancelled: the amount is due again. */
    public void failed(GatewayReference intent, String reason) {
        if (status == ClaimChargeStatus.PAID || !isCurrent(intent)) {
            return;
        }
        this.intent = Objects.requireNonNullElse(intent, this.intent);
        this.status = ClaimChargeStatus.DUE;
        String why = Objects.requireNonNullElse(reason, "Your bank didn't confirm this payment");
        this.lastFailure = why.length() > 300 ? why.substring(0, 300) : why;
        if (lastAttemptAutomatic) {
            registerEvent(ClaimAutoChargeFailed.of(id.value(), bookingId.value(), renterId.value(), hostId.value(),
                    carName, amountDue().minor(), amount.currency(), lastFailure, nextAutoChargeAt));
            this.lastAttemptAutomatic = false;
        }
    }

    // --- Collection (claims v3) ------------------------------------------------------------------------------------

    public boolean isPaid() {
        return status == ClaimChargeStatus.PAID;
    }

    /** Past the day to pay by and still unpaid: the renter can't book. */
    public boolean isOverdue(Instant now, ClaimCollectionPolicy policy) {
        return !isPaid() && !now.isBefore(policy.payBy(dueSince));
    }

    /**
     * What to do next about this claim, if anything is due now. The steps come in this order, each once: remind,
     * mark overdue, charge automatically (with consent, up to the policy's tries, not while a payment is under way),
     * escalate, cover by the platform. A step whose time passed while an earlier one was due follows on the next
     * call; a reminder is skipped once the claim is overdue.
     */
    public Optional<ClaimCollectionStep> collectionStep(Instant now, ClaimCollectionPolicy policy) {
        if (isPaid()) {
            return Optional.empty();
        }
        boolean overdue = !now.isBefore(policy.payBy(dueSince));
        if (Objects.isNull(remindedAt) && !overdue && !now.isBefore(policy.remindAt(dueSince))) {
            return Optional.of(ClaimCollectionStep.REMIND);
        }
        if (Objects.isNull(overdueAt) && overdue) {
            return Optional.of(ClaimCollectionStep.MARK_OVERDUE);
        }
        if (Objects.nonNull(overdueAt) && autoChargeAllowed && autoAttempts < policy.maxAutoAttempts()
                && attempts < MAX_ATTEMPTS
                && (status == ClaimChargeStatus.DUE || status == ClaimChargeStatus.ACTION_REQUIRED)
                && (Objects.isNull(nextAutoChargeAt) || !now.isBefore(nextAutoChargeAt))) {
            return Optional.of(ClaimCollectionStep.CHARGE_AUTOMATICALLY);
        }
        if (Objects.isNull(escalatedAt) && !now.isBefore(policy.escalateAt(dueSince))) {
            return Optional.of(ClaimCollectionStep.ESCALATE);
        }
        if (Objects.isNull(coveredAt) && !now.isBefore(policy.coverAt(dueSince))) {
            return Optional.of(ClaimCollectionStep.COVER_BY_PLATFORM);
        }
        return Optional.empty();
    }

    /** When the card will be charged automatically next; {@code null} when no automatic charge is planned. */
    public Instant nextAutomaticChargeAt(ClaimCollectionPolicy policy) {
        if (isPaid() || !autoChargeAllowed || autoAttempts >= policy.maxAutoAttempts() || attempts >= MAX_ATTEMPTS) {
            return null;
        }
        return Objects.isNull(overdueAt) ? policy.payBy(dueSince) : nextAutoChargeAt;
    }

    /**
     * Reminds the renter to pay before the claim is overdue.
     *
     * @param cardLast4 the card that will be charged automatically, when one will be
     */
    public void remind(Instant now, ClaimCollectionPolicy policy, String cardLast4) {
        ensureStep(ClaimCollectionStep.REMIND, now, policy);
        this.remindedAt = now;
        registerEvent(ClaimChargeReminderIssued.of(id.value(), renterId.value(), carName, amountDue().minor(),
                amount.currency(), policy.payBy(dueSince), autoChargeAllowed ? cardLast4 : null));
    }

    /** Not paid in time: the renter can't book until they pay; with consent, the card is charged next. */
    public void markOverdue(Instant now, ClaimCollectionPolicy policy) {
        ensureStep(ClaimCollectionStep.MARK_OVERDUE, now, policy);
        this.overdueAt = now;
        registerEvent(ClaimChargeOverdue.of(id.value(), bookingId.value(), renterId.value(), hostId.value(), carName,
                amountDue().minor(), amount.currency(), autoChargeAllowed && attempts < MAX_ATTEMPTS));
    }

    /** Still unpaid long after it was due: our team should consider suspending the renter. */
    public void escalate(Instant now, ClaimCollectionPolicy policy) {
        ensureStep(ClaimCollectionStep.ESCALATE, now, policy);
        this.escalatedAt = now;
        registerEvent(ClaimChargeEscalated.of(id.value(), bookingId.value(), renterId.value(), hostId.value(),
                carName, amountDue().minor(), amount.currency(), dueSince));
    }

    /** The platform pays the host from its protection fund; the renter still owes the money. */
    public void coverByPlatform(Instant now, ClaimCollectionPolicy policy) {
        ensureStep(ClaimCollectionStep.COVER_BY_PLATFORM, now, policy);
        this.coveredAt = now;
        registerEvent(ClaimChargeCoveredByPlatform.of(id.value(), bookingId.value(), renterId.value(), hostId.value(),
                carName, amountDue().minor(), amount.currency(), now));
    }

    private void ensureStep(ClaimCollectionStep step, Instant now, ClaimCollectionPolicy policy) {
        if (collectionStep(now, policy).filter(step::equals).isEmpty()) {
            throw new BusinessRuleViolationException("It isn't time to " + step.name().toLowerCase().replace('_', ' ')
                    + " for claim " + id);
        }
    }

    /** Whether an answer is about the current attempt (its first answer, or the request it already has). */
    private boolean isCurrent(GatewayReference answered) {
        return Objects.isNull(intent) || Objects.isNull(answered) || intent.equals(answered);
    }
}
