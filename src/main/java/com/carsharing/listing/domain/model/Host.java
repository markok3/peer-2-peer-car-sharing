package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.AggregateRoot;
import com.carsharing.shared.domain.Guard;
import lombok.Getter;

/**
 * Listing's own view of a host account: who may list cars. Created when Accounts reports HostRegistered.
 */
@Getter
public class Host extends AggregateRoot<HostId> {

    private final HostId id;
    private boolean active;

    private Host(HostId id, boolean active) {
        this.id = Guard.notNull(id, "id");
        this.active = active;
    }

    public static Host enroll(HostId id) {
        return new Host(id, true);
    }

    public static Host rehydrate(HostId id, boolean active) {
        return new Host(id, active);
    }

    public void reactivate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }
}
