package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Balances' local copy of what it needs to know about a host (context map decisions v1): the email the payout
 * provider writes to when it opens the host's payout account. Filled only from Hosts' events ({@code HostRegistered},
 * {@code HostEmailChanged}); Hosts is upstream, so Balances never asks it. Persisted in {@code balances.payout_hosts}.
 */
@Entity
@Table(name = "payout_hosts", schema = "balances")
@Audited
@AuditTable(value = "payout_hosts_aud", schema = "balances")
@SQLDelete(sql = "UPDATE balances.payout_hosts SET deleted = true, deleted_at = now() WHERE host_id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class PayoutHost extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId id;

    private String email;

    /** When Hosts reported this email; an older event never replaces a newer email. */
    private Instant emailAsOf;

    private PayoutHost(HostId id, String email, Instant asOf) {
        this.id = Guard.notNull(id, "id");
        this.email = Guard.notBlank(email, "email");
        this.emailAsOf = Guard.notNull(asOf, "asOf");
    }

    /** The first event about a host opens its copy. */
    public static PayoutHost reachableAt(HostId id, String email, Instant asOf) {
        return new PayoutHost(id, email, asOf);
    }

    /** The host's email as of {@code asOf}; ignored when an equal or newer one is already known (repeated events). */
    public void emailIs(String newEmail, Instant asOf) {
        Guard.notBlank(newEmail, "email");
        Guard.notNull(asOf, "asOf");
        if (asOf.isAfter(emailAsOf)) {
            this.email = newEmail;
            this.emailAsOf = asOf;
        }
    }

    @Override
    public HostId getId() {
        return id;
    }
}
