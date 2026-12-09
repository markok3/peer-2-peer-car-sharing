package com.carsharing.balances.domain.model;

import com.carsharing.balances.domain.enums.EarningKind;
import com.carsharing.balances.domain.enums.EarningStatus;
import com.carsharing.balances.events.HostEarningAvailable;
import com.carsharing.balances.events.HostEarningRecorded;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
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
import java.util.Currency;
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
 * Aggregate root: the host's share of one charged trip (payments plan v3, section 4.3): gross (what the renter
 * paid), the platform fee by the {@link FeePolicy} it was made under, and net = gross − fee.
 * <p>
 * Rules: pending until the trip ends or is cancelled, then released after the dispute window ({@code releaseOn});
 * refunds take back from the fee and the host's share by the same rule as the fee, never more than charged, from
 * the pending share or (once released) the available one; everything refunded reverses the earning.
 */
@Entity
@Table(name = "host_earnings", schema = "balances")
@Audited
@AuditTable(value = "host_earnings_aud", schema = "balances")
@SQLDelete(sql = "UPDATE balances.host_earnings SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class HostEarning extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private HostEarningId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id", updatable = false))
    private HostId hostId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "booking_id", updatable = false))
    private BookingId bookingId;

    /** The renter's payment (Payments) this earning comes from. */
    @Column(updatable = false)
    private UUID tripPaymentId;

    @Column(updatable = false)
    private UUID listingId;

    private String carName;

    private LocalDate tripStart;

    private LocalDate tripEnd;

    private String currency;

    private long grossMinor;

    private long feeMinor;

    private long netMinor;

    private int feePolicyVersion;

    private int feeBasisPoints;

    private long refundedGrossMinor;

    private long refundedFeeMinor;

    private long refundedNetMinor;

    @Enumerated(EnumType.STRING)
    private EarningStatus status;

    private Instant chargedAt;

    /** When the trip ended or was cancelled. */
    private Instant settledAt;

    /** From when the earning is released. */
    private Instant releaseOn;

    private Instant releasedAt;

    /** When it was paid out (sent, or used to pay back what the host owed). */
    private Instant paidOutAt;

    /**
     * The renter's charged money at the payout provider (opaque): the source of the host's payout, so it never
     * waits for the platform's own balance. {@code null} for trips charged before payouts.
     */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "source_charge_ref", updatable = false))
    private GatewayReference sourceCharge;

    /** A renter's bank is disputing the trip's payment right now (counted by its open disputes). */
    private int openDisputes;

    /** A trip's share, or what a renter paid for a damage claim (claims v2). */
    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private EarningKind kind;

    /**
     * Extra mileage v1: the renter disputes the mileage charge this earning comes from; it isn't released until our
     * team decided.
     */
    private boolean heldForReview;

    /** The damage claim a {@code CLAIM} earning pays; {@code null} for trips. */
    @Column(updatable = false)
    private UUID claimId;

    /** The host's and the platform's share of one refund. */
    public record RefundShare(long feePart, long netPart, boolean fromAvailable) {
    }

    /** The renter paid {@code grossMinor} for the trip: the host earns it minus the platform fee. */
    public static HostEarning record(HostEarningId id, HostId host, BookingId booking, UUID tripPaymentId,
                                     UUID listingId, String carName, LocalDate tripStart, LocalDate tripEnd,
                                     long grossMinor, String currency, FeePolicy policy, Instant chargedAt,
                                     GatewayReference sourceCharge) {
        Guard.isTrue(grossMinor > 0, "a trip earning needs a positive amount");
        HostEarning earning = new HostEarning();
        earning.id = Guard.notNull(id, "id");
        earning.hostId = Guard.notNull(host, "hostId");
        earning.bookingId = Guard.notNull(booking, "bookingId");
        earning.tripPaymentId = Guard.notNull(tripPaymentId, "tripPaymentId");
        earning.listingId = listingId;
        earning.carName = carName;
        earning.tripStart = tripStart;
        earning.tripEnd = tripEnd;
        earning.currency = Currency.getInstance(Guard.notBlank(currency, "currency")).getCurrencyCode();
        earning.grossMinor = grossMinor;
        earning.feeMinor = policy.feeOf(grossMinor);
        earning.netMinor = grossMinor - earning.feeMinor;
        earning.feePolicyVersion = policy.version();
        earning.feeBasisPoints = policy.basisPoints();
        earning.kind = EarningKind.TRIP;
        earning.status = EarningStatus.PENDING_TRIP;
        earning.chargedAt = Guard.notNull(chargedAt, "chargedAt");
        earning.sourceCharge = sourceCharge;
        earning.registerEvent(HostEarningRecorded.of(id.value(), host.value(), booking.value(), grossMinor,
                earning.feeMinor, earning.netMinor, earning.currency));
        return earning;
    }

    /**
     * The trip ended, or the booking was cancelled (a late cancellation keeps part of the price): the dispute window
     * starts. Repeated news changes nothing.
     */
    /**
     * A renter paid {@code amountMinor} for a damage claim about the host's car (claims v2): all of it is the host's
     * ({@link FeePolicy#DAMAGE_CLAIMS}). The trip is over, so it waits only for the dispute window and is then
     * released and paid out like a trip's share.
     */
    public static HostEarning recordClaim(HostEarningId id, HostId host, BookingId booking, UUID claimId,
                                          String carName, long amountMinor, String currency, Instant paidAt,
                                          GatewayReference sourceCharge, Duration disputeWindow) {
        return recordForClaim(EarningKind.CLAIM, id, host, booking, claimId, carName, amountMinor, currency, paidAt,
                sourceCharge, disputeWindow);
    }

    /**
     * {@code amountMinor} of the renter's security deposit, taken from their card, paid a damage claim about the
     * host's car (security deposit v1): all of it is the host's, paid out from the deposit's charge like a claim.
     */
    public static HostEarning recordDeposit(HostEarningId id, HostId host, BookingId booking, UUID claimId,
                                            String carName, long amountMinor, String currency, Instant appliedAt,
                                            GatewayReference depositCharge, Duration disputeWindow) {
        return recordForClaim(EarningKind.DEPOSIT, id, host, booking, claimId, carName, amountMinor, currency,
                appliedAt, depositCharge, disputeWindow);
    }

    private static HostEarning recordForClaim(EarningKind kind, HostEarningId id, HostId host, BookingId booking,
                                              UUID claimId, String carName, long amountMinor, String currency,
                                              Instant paidAt, GatewayReference sourceCharge, Duration disputeWindow) {
        Guard.isTrue(amountMinor > 0, "a claim earning needs a positive amount");
        FeePolicy policy = FeePolicy.DAMAGE_CLAIMS;
        HostEarning earning = new HostEarning();
        earning.id = Guard.notNull(id, "id");
        earning.hostId = Guard.notNull(host, "hostId");
        earning.bookingId = Guard.notNull(booking, "bookingId");
        earning.kind = kind;
        earning.claimId = Guard.notNull(claimId, "claimId");
        earning.carName = carName;
        earning.currency = Currency.getInstance(Guard.notBlank(currency, "currency")).getCurrencyCode();
        earning.grossMinor = amountMinor;
        earning.feeMinor = policy.feeOf(amountMinor);
        earning.netMinor = amountMinor - earning.feeMinor;
        earning.feePolicyVersion = policy.version();
        earning.feeBasisPoints = policy.basisPoints();
        earning.status = EarningStatus.IN_DISPUTE_WINDOW;
        earning.chargedAt = Guard.notNull(paidAt, "paidAt");
        earning.settledAt = paidAt;
        earning.releaseOn = paidAt.plus(Guard.notNull(disputeWindow, "disputeWindow"));
        earning.sourceCharge = sourceCharge;
        earning.registerEvent(HostEarningRecorded.of(id.value(), host.value(), booking.value(), amountMinor,
                earning.feeMinor, earning.netMinor, earning.currency));
        return earning;
    }

    /**
     * A renter paid {@code grossMinor} for the kilometres a trip of the host's car went over its allowance (extra
     * mileage v1): the host earns it like the trip's price, minus the platform fee of {@code policy}. The trip is
     * over, so it waits only for the dispute window (and for our team, while the renter disputes it).
     */
    public static HostEarning recordMileage(HostEarningId id, HostId host, BookingId booking, String carName,
                                            long grossMinor, String currency, FeePolicy policy, Instant paidAt,
                                            GatewayReference sourceCharge, Duration disputeWindow) {
        Guard.isTrue(grossMinor > 0, "a mileage earning needs a positive amount");
        HostEarning earning = new HostEarning();
        earning.id = Guard.notNull(id, "id");
        earning.hostId = Guard.notNull(host, "hostId");
        earning.bookingId = Guard.notNull(booking, "bookingId");
        earning.kind = EarningKind.MILEAGE;
        earning.carName = carName;
        earning.currency = Currency.getInstance(Guard.notBlank(currency, "currency")).getCurrencyCode();
        earning.grossMinor = grossMinor;
        earning.feeMinor = policy.feeOf(grossMinor);
        earning.netMinor = grossMinor - earning.feeMinor;
        earning.feePolicyVersion = policy.version();
        earning.feeBasisPoints = policy.basisPoints();
        earning.status = EarningStatus.IN_DISPUTE_WINDOW;
        earning.chargedAt = Guard.notNull(paidAt, "paidAt");
        earning.settledAt = paidAt;
        earning.releaseOn = paidAt.plus(Guard.notNull(disputeWindow, "disputeWindow"));
        earning.sourceCharge = sourceCharge;
        earning.registerEvent(HostEarningRecorded.of(id.value(), host.value(), booking.value(), grossMinor,
                earning.feeMinor, earning.netMinor, earning.currency));
        return earning;
    }

    /** Extra mileage v1: the renter disputes the mileage charge; the earning waits for our team's decision. */
    public void holdForReview() {
        Guard.isTrue(kind == EarningKind.MILEAGE, "only a mileage earning waits for a dispute decision");
        this.heldForReview = true;
    }

    /** Extra mileage v1: our team decided; the earning is released as usual (after any refund was taken from it). */
    public void reviewEnded() {
        this.heldForReview = false;
    }

    /** The group the host's transfer joins at the provider: the renter's payment it comes from. */
    public String transferGroup() {
        return switch (kind) {
            case TRIP -> "trip_payment_" + tripPaymentId;
            case MILEAGE -> "mileage_" + bookingId.value();
            case CLAIM, DEPOSIT -> "claim_" + claimId;
        };
    }

    public void settle(Instant at, Duration disputeWindow) {
        if (status != EarningStatus.PENDING_TRIP) {
            return;
        }
        this.status = EarningStatus.IN_DISPUTE_WINDOW;
        this.settledAt = Guard.notNull(at, "at");
        this.releaseOn = at.plus(Guard.notNull(disputeWindow, "disputeWindow"));
    }

    public boolean isDueForRelease(Instant now) {
        return status == EarningStatus.IN_DISPUTE_WINDOW && !now.isBefore(releaseOn) && !heldForReview;
    }

    /**
     * The dispute window is over: the host's remaining share becomes available.
     *
     * @return the amount released (net minus what was refunded)
     */
    public long release(Instant now) {
        if (!isDueForRelease(now)) {
            throw new BusinessRuleViolationException("This earning can't be released yet (" + status + ")");
        }
        this.status = EarningStatus.AVAILABLE;
        this.releasedAt = now;
        long released = remainingNetMinor();
        registerEvent(HostEarningAvailable.of(id.value(), hostId.value(), bookingId.value(), released, currency));
        return released;
    }

    /**
     * {@code refundGross} of the trip went back to the renter. Split like the fee; the last refund takes exactly
     * what is left, so fee and net are paid back in full when everything is refunded.
     */
    public RefundShare refund(long refundGross) {
        Guard.isTrue(refundGross > 0, "a refund must pay something back");
        if (status == EarningStatus.REVERSED || refundGross > grossMinor - refundedGrossMinor) {
            throw new BusinessRuleViolationException("More was refunded than was charged for booking " + bookingId);
        }
        boolean last = refundedGrossMinor + refundGross == grossMinor;
        long feePart = last ? feeMinor - refundedFeeMinor
                : Math.min(feeMinor - refundedFeeMinor, new FeePolicy(feePolicyVersion, feeBasisPoints).feeOf(refundGross));
        long netPart = refundGross - feePart;
        boolean fromAvailable = status.isReleased();
        this.refundedGrossMinor += refundGross;
        this.refundedFeeMinor += feePart;
        this.refundedNetMinor += netPart;
        if (last) {
            this.status = EarningStatus.REVERSED;
        }
        return new RefundShare(feePart, netPart, fromAvailable);
    }

    /** A renter's bank disputes the trip's payment: the host's payouts stop until it decides (see HostBalance). */
    public void disputeOpened() {
        this.openDisputes++;
    }

    /** The bank decided for us: nothing changes for the host. */
    public void disputeWon() {
        this.openDisputes = Math.max(0, openDisputes - 1);
    }

    /**
     * The bank gave the disputed money back to the renter. The platform bears the whole loss (business rule, decided
     * 2026-12-07): the host keeps what the trip earned them, and their payouts go on.
     */
    public void disputeLost() {
        this.openDisputes = Math.max(0, openDisputes - 1);
    }

    public boolean isUnderDispute() {
        return openDisputes > 0;
    }

    /** Released and not paid out yet: the payout job may send it. */
    public boolean isPayable() {
        return status == EarningStatus.AVAILABLE && remainingNetMinor() > 0;
    }

    /** It was sent to the host, or used to pay back what they owed. Repeated news changes nothing. */
    public void paidOut(Instant now) {
        if (status == EarningStatus.PAID_OUT) {
            return;
        }
        if (status != EarningStatus.AVAILABLE) {
            throw new BusinessRuleViolationException("Only an available earning can be paid out (" + status + ")");
        }
        this.status = EarningStatus.PAID_OUT;
        this.paidOutAt = Guard.notNull(now, "now");
    }

    /** The host's share still earned: net minus what was refunded. */
    public long remainingNetMinor() {
        return netMinor - refundedNetMinor;
    }

    public boolean isFor(UUID tripPayment) {
        return Objects.equals(tripPaymentId, tripPayment);
    }

    @Override
    public HostEarningId getId() {
        return id;
    }
}
