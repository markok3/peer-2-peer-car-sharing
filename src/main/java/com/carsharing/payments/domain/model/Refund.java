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
