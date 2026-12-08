package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.enums.ClaimChargeStatus;
import com.carsharing.payments.events.ClaimChargePaid;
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
 * our team approves an amount; the renter pays it themselves with a saved card, like Airbnb's Resolution Center (we
 * never charge the card without them).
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

    private ClaimCharge(ClaimChargeId id, RenterId renterId, HostId hostId, BookingId bookingId, String carName,
                        Amount amount, Instant now) {
        this.id = Guard.notNull(id, "id");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.bookingId = Guard.notNull(bookingId, "bookingId");
        this.carName = carName;
        this.amount = Guard.notNull(amount, "amount");
        Guard.isTrue(amount.isPositive(), "A claim charge must be above zero");
        this.status = ClaimChargeStatus.DUE;
        this.dueSince = Guard.notNull(now, "now");
    }

    /** The renter owes {@code amount} for the claim: accepted by them, or approved by our team. */
    public static ClaimCharge open(ClaimChargeId id, RenterId renterId, HostId hostId, BookingId bookingId,
                                   String carName, Amount amount, Instant now) {
        return new ClaimCharge(id, renterId, hostId, bookingId, carName, amount, now);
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
        registerEvent(ClaimChargePaid.of(id.value(), bookingId.value(), renterId.value(), hostId.value(), carName,
                amount.minor(), amount.currency(), Objects.isNull(charge) ? null : charge.value(), now));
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
    }

    /** Whether an answer is about the current attempt (its first answer, or the request it already has). */
    private boolean isCurrent(GatewayReference answered) {
        return Objects.isNull(intent) || Objects.isNull(answered) || intent.equals(answered);
    }
}
