package com.carsharing.balances.domain.model;

import com.carsharing.balances.domain.enums.PayoutStatus;
import com.carsharing.balances.events.PayoutFailed;
import com.carsharing.balances.events.PayoutSent;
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
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: sending one released earning to the host's payout account (payments plan v3, section 4.4). One
 * per earning. The amount is fixed when it is requested: the earning's remaining share minus what the host owes
 * (never more than the host's available balance). Sent with an idempotency key per attempt
 * ({@link #idempotencyKey()}), stored before the provider is called, so a crash in between repeats the same transfer
 * instead of sending the money twice; a refused attempt is tried again with a new key, at most
 * {@link #MAX_ATTEMPTS} times.
 */
@Entity
@Table(name = "payouts", schema = "balances")
@Audited
@AuditTable(value = "payouts_aud", schema = "balances")
@SQLDelete(sql = "UPDATE balances.payouts SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Payout extends BaseAggregateRoot {

    /** One run a day: a payout the provider keeps refusing is given to staff after five days. */
    public static final int MAX_ATTEMPTS = 5;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private PayoutId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id", updatable = false))
    private HostId hostId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "earning_id", updatable = false))
    private HostEarningId earningId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "booking_id", updatable = false))
    private BookingId bookingId;

    @Column(updatable = false)
    private long amountMinor;

    @Column(updatable = false)
    private String currency;

    /** The host's payout account at the provider. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "destination_ref", updatable = false))
    private GatewayReference destination;

    /** The renter's charged money the transfer is taken from; {@code null} for trips charged before slice 5. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "source_ref", updatable = false))
    private GatewayReference source;

    @Enumerated(EnumType.STRING)
    private PayoutStatus status;

    private int attempts;

    /** The transfer at the provider, once sent. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "transfer_ref"))
    private GatewayReference transfer;

    private Instant requestedAt;

    private Instant sentAt;

    private Instant failedAt;

    private String failureReason;

    /** Pays out the earning's share {@code amountMinor} (positive) to {@code destination}. */
    public static Payout request(PayoutId id, HostEarning earning, GatewayReference destination, long amountMinor,
                                 Instant now) {
        Guard.isTrue(amountMinor > 0, "a payout must send money");
        Guard.isTrue(amountMinor <= earning.remainingNetMinor(), "a payout can't send more than the host earned");
        Payout payout = start(id, earning, amountMinor, now);
        payout.destination = Guard.notNull(destination, "destination");
        payout.source = earning.getSourceCharge();
        payout.status = PayoutStatus.REQUESTED;
        return payout;
    }

    /** The earning only paid back what the host owed: nothing is sent. */
    public static Payout offset(PayoutId id, HostEarning earning, Instant now) {
        Payout payout = start(id, earning, 0, now);
        payout.status = PayoutStatus.OFFSET;
        return payout;
    }

    private static Payout start(PayoutId id, HostEarning earning, long amountMinor, Instant now) {
        Payout payout = new Payout();
        payout.id = Guard.notNull(id, "id");
        payout.hostId = earning.getHostId();
        payout.earningId = earning.getId();
        payout.bookingId = earning.getBookingId();
        payout.amountMinor = amountMinor;
        payout.currency = earning.getCurrency();
        payout.requestedAt = Guard.notNull(now, "now");
        return payout;
    }

    /** Whether it can be sent (again) now. */
    public boolean canBeSent() {
        return status == PayoutStatus.REQUESTED || (status == PayoutStatus.FAILED && attempts < MAX_ATTEMPTS);
    }

    /**
     * Starts an attempt: the key the provider sees. Stored before calling the provider. A requested payout that was
     * already tried (a crash before the answer was stored) keeps its key, so the provider answers with the same
     * transfer.
     */
    public String startAttempt() {
        if (!canBeSent()) {
            throw new BusinessRuleViolationException("Payout " + id + " can't be sent (" + status + ", " + attempts
                    + " attempts)");
        }
        if (status == PayoutStatus.FAILED || attempts == 0) {
            this.attempts++;
            this.status = PayoutStatus.REQUESTED;
        }
        return idempotencyKey();
    }

    /** The key of the current attempt. */
    public String idempotencyKey() {
        return "payout:" + id + ":" + attempts;
    }

    /** The provider took it. Repeated news changes nothing. */
    public void sent(GatewayReference transferAtProvider, Instant now) {
        if (status == PayoutStatus.SENT) {
            return;
        }
        if (status != PayoutStatus.REQUESTED) {
            throw new IllegalStateException("Payout " + id + " was sent while " + status);
        }
        this.status = PayoutStatus.SENT;
        this.transfer = Guard.notNull(transferAtProvider, "transfer");
        this.sentAt = Guard.notNull(now, "now");
        this.failureReason = null;
        registerEvent(PayoutSent.of(id.value(), hostId.value(), bookingId.value(), amountMinor, currency));
    }

    /** The provider refused this attempt; the last allowed attempt hands it to staff. */
    public void failed(String reason, Instant now) {
        if (status != PayoutStatus.REQUESTED) {
            return;
        }
        this.status = PayoutStatus.FAILED;
        this.failedAt = Guard.notNull(now, "now");
        String why = Objects.requireNonNullElse(reason, "refused");
        this.failureReason = why.length() > 300 ? why.substring(0, 300) : why;
        if (attempts >= MAX_ATTEMPTS) {
            registerEvent(PayoutFailed.of(id.value(), hostId.value(), bookingId.value(), amountMinor, currency,
                    attempts, failureReason));
        }
    }

    @Override
    public PayoutId getId() {
        return id;
    }
}
