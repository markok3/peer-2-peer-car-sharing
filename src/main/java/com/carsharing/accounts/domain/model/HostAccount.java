package com.carsharing.accounts.domain.model;

import com.carsharing.accounts.events.HostDeactivated;
import com.carsharing.accounts.events.HostRegistered;
import com.carsharing.shared.domain.AggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Guard;
import lombok.Getter;

/**
 * Aggregate root: the account of a person who lists cars for rent.
 * Renter and host are separate accounts: a host account can never book cars.
 */
@Getter
public class HostAccount extends AggregateRoot<HostId> {

    private final HostId id;
    private PersonName name;
    private final Email email;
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

    /**
     * Rebuilds a host account from storage. Raises no events.
     */
    public static HostAccount rehydrate(HostId id, PersonName name, Email email, AccountStatus status) {
        return new HostAccount(id, name, email, status);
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
