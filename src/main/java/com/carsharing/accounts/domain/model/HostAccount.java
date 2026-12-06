package com.carsharing.accounts.domain.model;

import com.carsharing.accounts.events.HostDeactivated;
import com.carsharing.accounts.events.HostRegistered;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: the account of a person who lists cars for rent.
 * Renter and host are separate accounts: a host account can never book cars.
 * <p>
 * Also the persisted model (table {@code accounts.host_accounts}), like {@link RenterAccount}.
 */
@Entity
@Table(name = "host_accounts", schema = "accounts")
@Audited
@SQLDelete(sql = "UPDATE accounts.host_accounts SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class HostAccount extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private HostId id;

    @Embedded
    private PersonName name;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "email"))
    private Email email;

    @Enumerated(EnumType.STRING)
    private AccountStatus status;

    private HostAccount(HostId id, PersonName name, Email email, AccountStatus status) {
        this.id = Guard.notNull(id, "id");
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
        this.status = Guard.notNull(status, "status");
    }

    public static HostAccount register(PersonName name, Email email) {
        HostAccount host = new HostAccount(HostId.newId(), name, email, AccountStatus.ACTIVE);
        host.registerEvent(HostRegistered.of(host.id.value(), email.value()));
        return host;
    }


    public void rename(PersonName newName) {
        ensureActive();
        this.name = Guard.notNull(newName, "name");
    }

    /**
     * Listing reacts to this by delisting the host's cars.
     */
    public void deactivate() {
        ensureActive();
        this.status = AccountStatus.DEACTIVATED;
        registerEvent(HostDeactivated.of(id.value()));
    }

    private void ensureActive() {
        if (status != AccountStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Host account %s is deactivated".formatted(id));
        }
    }
}
