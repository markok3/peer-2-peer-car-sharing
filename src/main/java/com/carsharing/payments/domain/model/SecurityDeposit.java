package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.enums.RefundStatus;
import com.carsharing.payments.domain.enums.SecurityDepositStatus;
import com.carsharing.payments.events.SecurityDepositApplied;
import com.carsharing.payments.events.SecurityDepositCaptured;
import com.carsharing.payments.events.SecurityDepositHeld;
import com.carsharing.payments.events.SecurityDepositKeptForClaim;
import com.carsharing.payments.events.SecurityDepositLapsed;
import com.carsharing.payments.events.SecurityDepositRefunded;
import com.carsharing.payments.events.SecurityDepositReleased;
import com.carsharing.payments.events.SecurityDepositRenewalFailed;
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
import java.time.LocalDate;
import java.time.ZoneId;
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
 * Aggregate root: a trip's security deposit (security deposit v1, {@code docs/payments/security-deposit-v1-plan.md}).
 * Opened when a booking whose car asks for a deposit is confirmed. Its rules:
 * <ul>
 *   <li>The renter leaves it on their card themselves (3-D Secure if the bank asks), from the day before the pick-up
 *       day; the trip can't start without it (Booking asks {@code booking.TripDeposits}).</li>
 *   <li>A card hold lasts only so long ({@link #holdExpiresAt}, the card network's limit): while the deposit is
 *       needed it is renewed without the renter shortly before that, as they agreed at checkout
 *       ({@link #renewalAllowed}); if the bank refuses, the renter renews it in the app, otherwise it lapses.</li>
 *   <li>It is let go a day after the return ({@link #releaseAt}) unless the host filed a damage claim before that;
 *       then it waits for the claim and pays it first ({@link #claimOwed}): at most the deposit is taken, the rest of
 *       the claim the renter pays in the Resolution centre. A claim that ends without money owed lets it go.</li>
 *   <li>While a claim is open and the hold would run out, the claimed amount (at most the deposit) is taken from it
 *       and kept ({@code CHARGED}); when the claim is settled, what it doesn't need goes back to the card.</li>
 * </ul>
 * After a capture {@link #hold} stays: it is the payment the money was taken by, and what goes back is refunded on it.
 * Every call to the provider happens outside a transaction, after the decision is stored here: a hold attempt
 * ({@link #attemptKey}), the capture ({@link #captureKey}), letting go of a hold ({@link #releasePending}) and the
 * refund ({@link #refundKey}). Their answers come back through the methods below, which ignore answers about attempts
 * that are no longer current.
 * <p>
 * Also the persisted model (table {@code payments.security_deposits}).
 */
@Entity
@Table(name = "security_deposits", schema = "payments")
@Audited
@AuditTable(value = "security_deposits_aud", schema = "payments")
@SQLDelete(sql = "UPDATE payments.security_deposits SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class SecurityDeposit extends BaseAggregateRoot {

    /** Holds asked for per deposit (the renter's tries and the renewals together). */
    public static final int MAX_ATTEMPTS = 20;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private SecurityDepositId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id", updatable = false))
    private RenterId renterId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id", updatable = false))
    private HostId hostId;

    private String carName;

    @Embedded
    private Amount amount;

    /** The booked pick-up day: the hold can be placed from the day before. */
    private LocalDate pickUpDate;

    @Enumerated(EnumType.STRING)
    private SecurityDepositStatus status;

    /** The renter agreed at checkout that the hold may be renewed without them (claims terms version 2). */
    private boolean renewalAllowed;

    /** The card the deposit is (or will be) held on. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "card_id"))
    private SavedCardId cardId;

    private String cardBrand;

    @Column(name = "card_last4")
    private String cardLast4;

    // --- Holds ----------------------------------------------------------------------------------------------------

    /** Holds asked for so far; the one in flight is number {@code attempts}. */
    private int attempts;

    /** A hold was asked for and its final answer hasn't come back yet. */
    private boolean attemptInFlight;

    /** Whether the hold in flight was asked for without the renter (a renewal). */
    private boolean lastAttemptAutomatic;

    /** The hold request in flight at the provider, once it answered (waiting for 3-D Secure, for example). */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "attempt_ref"))
    private GatewayReference attemptIntent;

    /** The hold that holds the deposit now. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "hold_ref"))
    private GatewayReference hold;

    /** Until when the card network keeps {@link #hold} ({@code capture_before} at Stripe). */
    private Instant holdExpiresAt;

    private Instant heldAt;

    /** A renewal of the current hold was refused by the bank; the renter is asked to renew it. */
    private Instant renewalFailedAt;

    /** A hold to let go of at the provider (an older one after a renewal, or the deposit's when released). */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "release_pending_ref"))
    private GatewayReference releasePending;

    /** Why the last hold or refund failed, in the bank's words for the renter. */
    private String lastFailure;

    // --- Trip and claim -------------------------------------------------------------------------------------------

    private Instant tripEndedAt;

    /** When it is let go unless a claim was filed before: a day after the return. */
    private Instant releaseAt;

    /** The damage claim it is kept for. */
    private UUID claimId;

    /** What the host claimed. */
    private long claimedMinor;

    /** What the renter owes for the claim, once settled ({@code null} before). */
    private Long claimOwedMinor;

    // --- Money taken ----------------------------------------------------------------------------------------------

    /** What is being taken from the hold ({@code CAPTURING}). */
    private long captureMinor;

    /** The money taken at the provider. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "charge_ref"))
    private GatewayReference charge;

    private long capturedMinor;

    /** What went to the claim. */
    private long appliedMinor;

    /** What goes back to the renter's card from {@link #capturedMinor}. */
    private long refundDueMinor;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "refund_ref"))
    private GatewayReference refund;

    @Enumerated(EnumType.STRING)
    private RefundStatus refundStatus;

    private long refundedMinor;

    /** When it reached a final status. */
    private Instant closedAt;

    /** Final, no hold left to let go and nothing left to give back: the job no longer looks at it. */
    private boolean done;

    private SecurityDeposit(SecurityDepositId id, RenterId renterId, HostId hostId, String carName, Amount amount,
                            LocalDate pickUpDate, SavedCardId tripCard, boolean renewalAllowed) {
        this.id = Guard.notNull(id, "id");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.carName = carName;
        this.amount = Guard.notNull(amount, "amount");
        Guard.isTrue(amount.isPositive(), "A security deposit must be above zero");
        this.pickUpDate = Guard.notNull(pickUpDate, "pickUpDate");
        this.cardId = tripCard;
        this.renewalAllowed = renewalAllowed;
        this.status = SecurityDepositStatus.AWAITING_HOLD;
    }

    /**
     * A booking with a deposit was confirmed.
     *
     * @param tripCard       the card that paid for the trip (offered first), if known
     * @param renewalAllowed the renter agreed at checkout that the hold may be renewed without them
     */
    public static SecurityDeposit open(SecurityDepositId id, RenterId renterId, HostId hostId, String carName,
                                       Amount amount, LocalDate pickUpDate, SavedCardId tripCard,
                                       boolean renewalAllowed) {
        return new SecurityDeposit(id, renterId, hostId, carName, amount, pickUpDate, tripCard, renewalAllowed);
    }

    /** Only the trip's renter and host see it. */
    public void ensureVisibleTo(UUID actor) {
        if (!renterId.value().equals(actor) && !hostId.value().equals(actor)) {
            throw new ForbiddenOperationException("This deposit isn't about your trip");
        }
    }

    /** Only the trip's renter places, renews or confirms the hold. */
    public void ensureRenter(RenterId renter) {
        if (!renterId.equals(renter)) {
            throw new ForbiddenOperationException("This deposit isn't yours");
        }
    }

    /** From when the renter may place the hold: the start of the day before the pick-up day. */
    public Instant holdFrom(ZoneId zone) {
        return pickUpDate.minusDays(1).atStartOfDay(zone).toInstant();
    }

    /** Held on the renter's card right now: the trip may start. */
    public boolean isSecured(Instant now) {
        return status == SecurityDepositStatus.HELD && Objects.nonNull(hold) && now.isBefore(holdExpiresAt);
    }

    /**
     * The hold runs out within {@code renewBefore} while the deposit is still needed after it: no claim yet (a claim's
     * money is secured instead) and not let go before the hold ends.
     */
    public boolean needsRenewal(Instant now, Duration renewBefore) {
        return status == SecurityDepositStatus.HELD && Objects.isNull(claimId) && Objects.nonNull(holdExpiresAt)
                && !now.isBefore(holdExpiresAt.minus(renewBefore))
                && (Objects.isNull(releaseAt) || releaseAt.isAfter(holdExpiresAt));
    }

    /** The renter should renew the hold themselves: the bank refused to renew it without them. */
    public boolean isRenewalUpToRenter(Instant now, Duration renewBefore) {
        return needsRenewal(now, renewBefore) && (Objects.nonNull(renewalFailedAt) || !renewalAllowed);
    }

    // --- Placing and renewing the hold ------------------------------------------------------------------------------

    /**
     * The renter places the hold with {@code card} (theirs and usable: checked by their {@link PaymentProfile}), or
     * renews it when it runs out soon. Starts a new attempt.
     *
     * @return an unfinished attempt (waiting for 3-D Secure) to cancel first
     */
    public Optional<GatewayReference> startHold(RenterId renter, SavedCard card, Instant now, ZoneId zone,
                                                Duration renewBefore) {
        ensureRenter(renter);
        switch (status) {
            case AWAITING_HOLD, ACTION_REQUIRED -> {
                if (now.isBefore(holdFrom(zone))) {
                    throw new BusinessRuleViolationException("You can hold the deposit from %s, the day before "
                            .formatted(pickUpDate.minusDays(1)) + "pick-up");
                }
            }
            case HELD -> {
                if (!needsRenewal(now, renewBefore)) {
                    throw new BusinessRuleViolationException("The deposit is already held on your card");
                }
            }
            default -> throw new BusinessRuleViolationException("This deposit can't be held any more");
        }
        if (isInterrupted()) {
            throw new BusinessRuleViolationException("Your bank is still processing the last hold. Check again in a "
                    + "moment.");
        }
        Optional<GatewayReference> unfinished = attemptInFlight ? Optional.ofNullable(attemptIntent)
                : Optional.empty();
        begin(card, false);
        return unfinished;
    }

    /**
     * Renews the hold without the renter, as they agreed at checkout: only when it runs out soon, once per hold (a
     * refusal leaves it to the renter).
     */
    public void startRenewal(SavedCard card, Instant now, Duration renewBefore) {
        Guard.isTrue(renewalAllowed && needsRenewal(now, renewBefore) && Objects.isNull(renewalFailedAt)
                && !attemptInFlight, "no renewal is due");
        Guard.isTrue(card.getRenterId().equals(renterId), "only the renter's own card is held");
        begin(card, true);
    }

    /** Whether a renewal without the renter is due now. */
    public boolean isRenewalDue(Instant now, Duration renewBefore) {
        return renewalAllowed && needsRenewal(now, renewBefore) && Objects.isNull(renewalFailedAt)
                && !attemptInFlight && attempts < MAX_ATTEMPTS;
    }

    private void begin(SavedCard card, boolean automatic) {
        Guard.notNull(card, "card");
        if (attempts >= MAX_ATTEMPTS) {
            throw new BusinessRuleViolationException(
                    "This deposit was tried too often. Contact support and we'll help you.");
        }
        this.attempts++;
        this.attemptInFlight = true;
        this.attemptIntent = null;
        this.lastAttemptAutomatic = automatic;
        this.cardId = card.getId();
        this.cardBrand = card.getDetails().brand();
        this.cardLast4 = card.getDetails().last4();
        this.lastFailure = null;
    }

    /** The idempotency key of the hold attempt in flight: the same attempt sent again is the same hold. */
    public String attemptKey() {
        return "deposit:%s:hold:%d".formatted(id, attempts);
    }

    /** A hold attempt whose answer never came back (the provider was unreachable): send it again as it was. */
    public boolean isInterrupted() {
        return attemptInFlight && Objects.isNull(attemptIntent);
    }

    /** The bank wants the renter to confirm the hold (3-D Secure). */
    public void holdActionRequired(GatewayReference intent) {
        if (!isCurrentAttempt(intent)) {
            return;
        }
        this.attemptIntent = intent;
        if (status == SecurityDepositStatus.AWAITING_HOLD) {
            this.status = SecurityDepositStatus.ACTION_REQUIRED;
        }
    }

    /** The provider is still working on the hold (rare for cards): ask again later. */
    public void holdPending(GatewayReference intent) {
        if (isCurrentAttempt(intent) && Objects.nonNull(intent)) {
            this.attemptIntent = intent;
        }
    }

    /** A renewal was due, but the renter has no usable card left: it is up to them to add one and renew. */
    public void noCardToRenew(Instant now, Duration renewBefore) {
        Guard.isTrue(isRenewalDue(now, renewBefore), "no renewal is due");
        this.renewalFailedAt = now;
        this.lastFailure = "You have no saved card we could hold the deposit on. Add one and renew it.";
        registerEvent(SecurityDepositRenewalFailed.of(id.value(), renterId.value(), hostId.value(), carName,
                amount.minor(), amount.currency(), lastFailure, holdExpiresAt));
    }

    /**
     * The provider holds the deposit with {@code intent} until {@code expiresAt}. A renewal's older hold is let go.
     *
     * @return {@code false} when this hold isn't wanted (an old attempt, or the deposit is no longer held): let it go
     */
    public boolean holdAuthorized(GatewayReference intent, Instant expiresAt, Instant now) {
        Guard.notNull(intent, "intent");
        if (intent.equals(hold)) {
            return true;
        }
        if (!isCurrentAttempt(intent) || !(status == SecurityDepositStatus.AWAITING_HOLD
                || status == SecurityDepositStatus.ACTION_REQUIRED || status == SecurityDepositStatus.HELD)) {
            return false;
        }
        GatewayReference previous = hold;
        this.hold = intent;
        this.holdExpiresAt = Guard.notNull(expiresAt, "expiresAt");
        this.attemptInFlight = false;
        this.attemptIntent = null;
        this.renewalFailedAt = null;
        this.lastFailure = null;
        if (Objects.nonNull(previous)) {
            this.releasePending = previous;
        }
        if (status != SecurityDepositStatus.HELD) {
            this.status = SecurityDepositStatus.HELD;
            this.heldAt = Guard.notNull(now, "now");
            registerEvent(SecurityDepositHeld.of(id.value(), renterId.value(), hostId.value(), carName,
                    amount.minor(), amount.currency(), cardLast4, holdExpiresAt));
        }
        updateDone();
        return true;
    }

    /** The bank refused the hold, or the renter didn't confirm it. A refused renewal is left to the renter. */
    public void holdFailed(GatewayReference intent, String reason, Instant now) {
        if (!isCurrentAttempt(intent) || !attemptInFlight) {
            return;
        }
        this.attemptInFlight = false;
        this.attemptIntent = null;
        String why = Objects.requireNonNullElse(reason, "Your bank didn't confirm this hold");
        this.lastFailure = why.length() > 300 ? why.substring(0, 300) : why;
        if (status == SecurityDepositStatus.ACTION_REQUIRED) {
            this.status = SecurityDepositStatus.AWAITING_HOLD;
        }
        if (lastAttemptAutomatic && status == SecurityDepositStatus.HELD) {
            this.renewalFailedAt = Guard.notNull(now, "now");
            registerEvent(SecurityDepositRenewalFailed.of(id.value(), renterId.value(), hostId.value(), carName,
                    amount.minor(), amount.currency(), lastFailure, holdExpiresAt));
        }
    }

    /** Whether an answer is about the attempt in flight (its first answer, or the request it already has). */
    private boolean isCurrentAttempt(GatewayReference answered) {
        return attemptInFlight && (Objects.isNull(attemptIntent) || Objects.isNull(answered)
                || attemptIntent.equals(answered));
    }

    // --- The trip -------------------------------------------------------------------------------------------------

    /** The booking was cancelled: nothing is held any more. */
    public void bookingCancelled(Instant now) {
        switch (status) {
            case AWAITING_HOLD, ACTION_REQUIRED -> {
                this.status = SecurityDepositStatus.CANCELLED;
                this.closedAt = now;
                if (Objects.nonNull(attemptIntent)) {
                    this.releasePending = attemptIntent;
                }
                this.attemptInFlight = false;
                this.attemptIntent = null;
            }
            case HELD -> letGo(now, "BOOKING_CANCELLED");
            default -> {
                // already taken for a claim, or over
            }
        }
        updateDone();
    }

    /** The renter returned the car: it is let go {@code releaseAfter} later unless the host files a claim first. */
    public void tripEnded(Instant endedAt, Duration releaseAfter) {
        if (Objects.isNull(tripEndedAt)) {
            this.tripEndedAt = Guard.notNull(endedAt, "endedAt");
            this.releaseAt = endedAt.plus(releaseAfter);
        }
    }

    /** No claim came in time: it is let go now. */
    public boolean isReleaseDue(Instant now) {
        return status == SecurityDepositStatus.HELD && Objects.isNull(claimId) && Objects.nonNull(releaseAt)
                && !now.isBefore(releaseAt) && !attemptInFlight;
    }

    public void release(Instant now) {
        Guard.isTrue(isReleaseDue(now), "the deposit isn't due to be released");
        letGo(now, "NO_CLAIM");
        updateDone();
    }

    /** The hold ran out at the card network (its renewal failed and the renter didn't renew it). */
    public boolean isExpired(Instant now) {
        return status == SecurityDepositStatus.HELD && Objects.nonNull(holdExpiresAt) && !now.isBefore(holdExpiresAt)
                && !attemptInFlight;
    }

    public void lapse(Instant now) {
        Guard.isTrue(isExpired(now), "the hold hasn't run out");
        markLapsed(now);
    }

    private void markLapsed(Instant now) {
        this.status = SecurityDepositStatus.LAPSED;
        this.closedAt = now;
        this.hold = null;
        registerEvent(SecurityDepositLapsed.of(id.value(), renterId.value(), hostId.value(), carName, amount.minor(),
                amount.currency(), claimId, claimOwedMinor));
        updateDone();
    }

    private void letGo(Instant now, String reason) {
        this.status = SecurityDepositStatus.RELEASED;
        this.closedAt = now;
        this.releasePending = hold;
        registerEvent(SecurityDepositReleased.of(id.value(), renterId.value(), hostId.value(), carName,
                amount.minor(), amount.currency(), 0, reason));
    }

    /** The hold {@link #releasePending} was let go at the provider (or had already gone). */
    public void releasedAtProvider(GatewayReference released) {
        if (Objects.nonNull(released) && released.equals(releasePending)) {
            this.releasePending = null;
            updateDone();
        }
    }

    // --- Damage claims --------------------------------------------------------------------------------------------

    /**
     * The host filed a damage claim. Before the deposit is let go, it is kept for the claim; afterwards the claim is
     * collected the usual way.
     *
     * @return whether the deposit is kept for this claim
     */
    public boolean claimFiled(UUID claim, long claimed, Instant now) {
        Guard.notNull(claim, "claim");
        if (claim.equals(claimId)) {
            return true;
        }
        if (status != SecurityDepositStatus.HELD || Objects.nonNull(claimId)
                || (Objects.nonNull(releaseAt) && !now.isBefore(releaseAt))) {
            return false;
        }
        this.claimId = claim;
        this.claimedMinor = Math.max(claimed, 0);
        registerEvent(SecurityDepositKeptForClaim.of(id.value(), renterId.value(), hostId.value(), claim, carName,
                amount.minor(), amount.currency()));
        return true;
    }

    /**
     * The claim was settled: the renter owes {@code owed} (0 when it was denied or withdrawn). The deposit pays it
     * first: from the hold ({@code CAPTURING}: at most the deposit is taken, the rest of the hold goes), or from the
     * money already taken (what isn't needed goes back to the card).
     *
     * @return whether the deposit takes part: {@code false} when it isn't kept for this claim (or is gone), so the
     *         whole claim is collected the usual way
     */
    public boolean claimOwed(UUID claim, long owed, Instant now) {
        if (Objects.isNull(claimId) || !claimId.equals(claim)) {
            return false;
        }
        if (Objects.nonNull(claimOwedMinor)) {
            return status != SecurityDepositStatus.LAPSED;
        }
        long owes = Math.max(owed, 0);
        switch (status) {
            case HELD -> {
                this.claimOwedMinor = owes;
                if (owes == 0) {
                    letGo(now, "CLAIM_CLOSED");
                } else {
                    this.status = SecurityDepositStatus.CAPTURING;
                    this.captureMinor = Math.min(owes, amount.minor());
                }
            }
            case CAPTURING -> this.claimOwedMinor = owes;
            case CHARGED -> {
                this.claimOwedMinor = owes;
                settle(now);
            }
            default -> {
                return false;
            }
        }
        updateDone();
        return true;
    }

    /** A claim is open and the hold runs out within {@code secureBefore}: its money is taken now and kept. */
    public boolean isSecuringDue(Instant now, Duration secureBefore) {
        return status == SecurityDepositStatus.HELD && Objects.nonNull(claimId) && Objects.isNull(claimOwedMinor)
                && Objects.nonNull(holdExpiresAt) && !now.isBefore(holdExpiresAt.minus(secureBefore))
                && !attemptInFlight;
    }

    public void startSecuring(Instant now, Duration secureBefore) {
        Guard.isTrue(isSecuringDue(now, secureBefore), "no securing is due");
        this.status = SecurityDepositStatus.CAPTURING;
        this.captureMinor = Math.min(Math.max(claimedMinor, 1), amount.minor());
    }

    /** The idempotency key of the capture: the deposit's hold is captured once. */
    public String captureKey() {
        return "deposit:%s:capture".formatted(id);
    }

    /** {@code taken} was taken from the hold ({@code charge} at the provider). */
    public void captured(GatewayReference takenCharge, long taken, Instant now) {
        if (status != SecurityDepositStatus.CAPTURING) {
            return;
        }
        Guard.isTrue(taken > 0 && taken <= amount.minor(), "more was taken than the deposit");
        this.charge = takenCharge;
        this.capturedMinor = taken;
        registerEvent(SecurityDepositCaptured.of(id.value(), renterId.value(), hostId.value(), claimId, taken,
                amount.currency(), Objects.isNull(takenCharge) ? null : takenCharge.value(), now));
        if (Objects.nonNull(claimOwedMinor)) {
            settle(now);
        } else {
            this.status = SecurityDepositStatus.CHARGED;
        }
        updateDone();
    }

    /** Nothing could be taken: the hold was already gone at the provider. */
    public void captureFailed(Instant now) {
        if (status == SecurityDepositStatus.CAPTURING) {
            markLapsed(now);
        }
    }

    private void settle(Instant now) {
        long applied = Math.min(claimOwedMinor, capturedMinor);
        this.appliedMinor = applied;
        this.refundDueMinor = capturedMinor - applied;
        this.closedAt = now;
        String chargeRef = Objects.isNull(charge) ? null : charge.value();
        if (applied > 0) {
            this.status = SecurityDepositStatus.APPLIED;
            registerEvent(SecurityDepositApplied.of(id.value(), renterId.value(), hostId.value(), claimId, carName,
                    claimOwedMinor, applied, amount.currency(), chargeRef, now));
        } else {
            this.status = SecurityDepositStatus.RELEASED;
            registerEvent(SecurityDepositReleased.of(id.value(), renterId.value(), hostId.value(), carName,
                    amount.minor(), amount.currency(), refundDueMinor, "CLAIM_CLOSED"));
        }
    }

    // --- Giving money back ----------------------------------------------------------------------------------------

    /** Money taken that the claim didn't need, not sent back yet. */
    public boolean isRefundDue() {
        return refundDueMinor > refundedMinor && Objects.isNull(refundStatus) && Objects.nonNull(hold);
    }

    public Amount refundAmount() {
        return new Amount(refundDueMinor - refundedMinor, amount.currency());
    }

    /** The idempotency key of the refund: one refund per deposit. */
    public String refundKey() {
        return "deposit:%s:refund".formatted(id);
    }

    public void refundSent(GatewayReference sent) {
        this.refund = Guard.notNull(sent, "refund");
        this.refundStatus = RefundStatus.PENDING;
    }

    public void refundSucceeded(GatewayReference done, Instant now) {
        if (refundStatus == RefundStatus.SUCCEEDED) {
            return;
        }
        this.refund = Guard.notNull(done, "refund");
        long back = refundDueMinor - refundedMinor;
        this.refundStatus = RefundStatus.SUCCEEDED;
        this.refundedMinor = refundDueMinor;
        registerEvent(SecurityDepositRefunded.of(id.value(), renterId.value(), hostId.value(), claimId, back,
                amount.currency(), done.value(), now));
        updateDone();
    }

    /** The bank refused the refund: our team pays it back another way (it stays on the staff page). */
    public void refundFailed(GatewayReference failed, String reason) {
        this.refund = Objects.requireNonNullElse(failed, refund);
        this.refundStatus = RefundStatus.FAILED;
        this.lastFailure = Objects.requireNonNullElse(reason, "The refund failed");
        updateDone();
    }

    private void updateDone() {
        this.done = status.isFinal() && Objects.isNull(releasePending)
                && (refundDueMinor <= refundedMinor || refundStatus == RefundStatus.FAILED);
    }
}
