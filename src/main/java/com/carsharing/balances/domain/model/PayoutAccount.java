package com.carsharing.balances.domain.model;

import com.carsharing.balances.domain.enums.PayoutAccountStatus;
import com.carsharing.balances.events.PayoutAccountReady;
import com.carsharing.balances.events.PayoutAccountRestricted;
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
 * Aggregate root: where a host is paid (payments plan v3, section 4.4). One per host (id = the host's id), opened at
 * the payout provider; the host gives their bank and identity details to the provider directly (embedded onboarding),
 * never to us. Its state only ever comes from the provider ({@link #update}); ready means the provider accepts
 * transfers to it, re-checked before every payout.
 */
@Entity
@Table(name = "payout_accounts", schema = "balances")
@Audited
@AuditTable(value = "payout_accounts_aud", schema = "balances")
@SQLDelete(sql = "UPDATE balances.payout_accounts SET deleted = true, deleted_at = now() WHERE host_id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class PayoutAccount extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId id;

    /** The account at the provider. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "provider_ref", updatable = false))
    private GatewayReference reference;

    @Enumerated(EnumType.STRING)
    private PayoutAccountStatus status;

    /** How many things the provider still needs from the host (count only; the provider shows them). */
    private int requirementsDue;

    private Instant openedAt;

    /** When it first became ready. */
    private Instant readySince;

    /** When the provider was last asked. */
    private Instant checkedAt;

    /** The provider opened {@code reference} for this host. */
    public static PayoutAccount open(HostId host, GatewayReference reference, Instant now) {
        PayoutAccount account = new PayoutAccount();
        account.id = Guard.notNull(host, "host");
        account.reference = Guard.notNull(reference, "reference");
        account.status = PayoutAccountStatus.ONBOARDING;
        account.openedAt = Guard.notNull(now, "now");
        account.checkedAt = now;
        return account;
    }

    /**
     * What the provider says now. Ready when it accepts transfers; an account that was ready and no longer is, is
     * restricted. Announces the change, never a repeat.
     */
    public void update(boolean transfersActive, int requirementsDue, Instant now) {
        Guard.isTrue(requirementsDue >= 0, "requirementsDue must not be negative");
        PayoutAccountStatus before = status;
        this.requirementsDue = requirementsDue;
        this.checkedAt = Guard.notNull(now, "now");
        if (transfersActive) {
            this.status = PayoutAccountStatus.READY;
            if (Objects.isNull(readySince)) {
                this.readySince = now;
            }
            if (before != PayoutAccountStatus.READY) {
                registerEvent(PayoutAccountReady.of(id.value()));
            }
        } else if (Objects.nonNull(readySince)) {
            this.status = PayoutAccountStatus.RESTRICTED;
            if (before != PayoutAccountStatus.RESTRICTED) {
                registerEvent(PayoutAccountRestricted.of(id.value(), requirementsDue));
            }
        } else {
            this.status = PayoutAccountStatus.ONBOARDING;
        }
    }

    public boolean isReady() {
        return status == PayoutAccountStatus.READY;
    }

    /** Throws unless money may be sent to it now. */
    public void ensureCanReceivePayouts() {
        if (!isReady()) {
            throw new BusinessRuleViolationException("Payout account of host " + id + " can't receive money ("
                    + status + ")");
        }
    }

    @Override
    public HostId getId() {
        return id;
    }
}
