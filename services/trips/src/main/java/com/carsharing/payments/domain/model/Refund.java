package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.enums.RefundStatus;
import com.carsharing.shared.domain.BaseEntity;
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
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Entity inside the {@link TripPayment} aggregate: money paid back to the renter's card. Only the trip payment creates
 * and changes refunds. The amount is in the trip payment's currency.
 * <p>
 * Persisted in {@code payments.refunds}.
 */
@Entity
@Table(name = "refunds", schema = "payments")
@Audited
@AuditTable(value = "refunds_aud", schema = "payments")
@SQLDelete(sql = "UPDATE payments.refunds SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Refund extends BaseEntity {

    /** Why money is paid back: a cancelled booking. */
    public static final String BOOKING_CANCELLED = "BOOKING_CANCELLED";

    /** Why money is paid back: the host gave back part of the unused days when the renter returned the car early. */
    public static final String EARLY_RETURN = "EARLY_RETURN";

    /** Why money is paid back: our support team gave it back as a gesture (support v6); the platform bears it. */
    public static final String GOODWILL = "GOODWILL";

    public static final int MAX_NOTE = 500;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private RefundId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "trip_payment_id", updatable = false))
    private TripPaymentId tripPaymentId;

    @Column(name = "amount_minor", updatable = false)
    private long amountMinor;

    private String reason;

    @Enumerated(EnumType.STRING)
    private RefundStatus status;

    /** The refund at the payment provider; {@code null} until the provider answered. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "gateway_ref"))
    private GatewayReference gatewayReference;

    private Instant requestedAt;

    private Instant completedAt;

    private String failureReason;

    /** Goodwill refunds only (support v6): the staff member who gave it, why, and the support case it belongs to. */
    private UUID requestedBy;

    private String note;

    private UUID caseId;

    private Refund(RefundId id, TripPaymentId tripPaymentId, long amountMinor, String reason, Instant requestedAt) {
        this.id = Guard.notNull(id, "id");
        this.tripPaymentId = Guard.notNull(tripPaymentId, "tripPaymentId");
        Guard.isTrue(amountMinor > 0, "a refund must pay something back");
        this.amountMinor = amountMinor;
        this.reason = Guard.notBlank(reason, "reason");
        this.requestedAt = Guard.notNull(requestedAt, "requestedAt");
        this.status = RefundStatus.PENDING;
    }

    static Refund request(RefundId id, TripPaymentId tripPaymentId, long amountMinor, String reason, Instant now) {
        return new Refund(id, tripPaymentId, amountMinor, reason, now);
    }

    static Refund goodwill(RefundId id, TripPaymentId tripPaymentId, long amountMinor, UUID staffId, String note,
                           UUID caseId, Instant now) {
        Refund refund = new Refund(id, tripPaymentId, amountMinor, GOODWILL, now);
        refund.requestedBy = Guard.notNull(staffId, "staffId");
        refund.note = Guard.notBlank(note, "note").strip();
        Guard.isTrue(refund.note.length() <= MAX_NOTE, "the note is at most " + MAX_NOTE + " characters");
        refund.caseId = caseId;
        return refund;
    }

    public boolean isGoodwill() {
        return GOODWILL.equals(reason);
    }

    public boolean isFailed() {
        return status == RefundStatus.FAILED;
    }

    void recordAtProvider(GatewayReference refundAtProvider) {
        Guard.notNull(refundAtProvider, "refund");
        if (Objects.nonNull(gatewayReference) && !gatewayReference.equals(refundAtProvider)) {
            throw new IllegalStateException("Refund " + id + " already has another refund at the provider");
        }
        this.gatewayReference = refundAtProvider;
    }

    void succeeded(Instant now) {
        this.status = RefundStatus.SUCCEEDED;
        this.completedAt = now;
    }

    void failed(String why, Instant now) {
        this.status = RefundStatus.FAILED;
        this.completedAt = now;
        this.failureReason = Objects.isNull(why) || why.isBlank() ? "The bank refused the refund"
                : why.strip().substring(0, Math.min(why.strip().length(), 300));
    }

    public boolean isPending() {
        return status == RefundStatus.PENDING;
    }

    @Override
    public RefundId getId() {
        return id;
    }
}
