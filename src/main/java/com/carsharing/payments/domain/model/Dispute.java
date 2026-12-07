package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.enums.DisputeStatus;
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
 * Entity inside the {@link TripPayment} aggregate: the renter asked their bank to take back (part of) a charged trip
 * payment. Only the trip payment creates and changes disputes, from what the provider says. The amount is in the trip
 * payment's currency.
 * <p>
 * Persisted in {@code payments.disputes}.
 */
@Entity
@Table(name = "disputes", schema = "payments")
@Audited
@AuditTable(value = "disputes_aud", schema = "payments")
@SQLDelete(sql = "UPDATE payments.disputes SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Dispute extends BaseEntity {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private DisputeId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "trip_payment_id", updatable = false))
    private TripPaymentId tripPaymentId;

    /** The dispute at the payment provider (opaque). */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "gateway_ref", updatable = false))
    private GatewayReference gatewayReference;

    /** What the bank holds back while the dispute is open. */
    @Column(name = "amount_minor", updatable = false)
    private long amountMinor;

    /** The bank's reason code, as the provider gives it (for example {@code fraudulent}); for staff. */
    private String reason;

    @Enumerated(EnumType.STRING)
    private DisputeStatus status;

    private Instant openedAt;

    /** Until when evidence can be sent to the bank; may be {@code null}. */
    private Instant respondBy;

    private Instant closedAt;

    private Dispute(DisputeId id, TripPaymentId tripPaymentId, GatewayReference gatewayReference, long amountMinor,
                    String reason, Instant respondBy, Instant openedAt) {
        this.id = Guard.notNull(id, "id");
        this.tripPaymentId = Guard.notNull(tripPaymentId, "tripPaymentId");
        this.gatewayReference = Guard.notNull(gatewayReference, "dispute");
        Guard.isTrue(amountMinor > 0, "a dispute must be about some money");
        this.amountMinor = amountMinor;
        this.reason = Objects.isNull(reason) ? null : reason.strip().substring(0, Math.min(reason.strip().length(), 60));
        this.respondBy = respondBy;
        this.openedAt = Guard.notNull(openedAt, "openedAt");
        this.status = DisputeStatus.OPEN;
    }

    static Dispute open(DisputeId id, TripPaymentId tripPaymentId, GatewayReference dispute, long amountMinor,
                        String reason, Instant respondBy, Instant now) {
        return new Dispute(id, tripPaymentId, dispute, amountMinor, reason, respondBy, now);
    }

    boolean isAbout(GatewayReference dispute) {
        return gatewayReference.equals(dispute);
    }

    void respondBy(Instant deadline) {
        if (Objects.nonNull(deadline)) {
            this.respondBy = deadline;
        }
    }

    /** The bank decided; only an open dispute closes, and only once. */
    boolean close(DisputeStatus outcome, Instant now) {
        Guard.isTrue(outcome.isClosed(), "a dispute closes as won or lost");
        if (status.isClosed()) {
            return false;
        }
        this.status = outcome;
        this.closedAt = Guard.notNull(now, "now");
        return true;
    }

    public boolean isOpen() {
        return status == DisputeStatus.OPEN;
    }

    @Override
    public DisputeId getId() {
        return id;
    }
}
