package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.Audited;
import org.jmolecules.ddd.types.AggregateRoot;

/**
 * Listing's own view of a host account: who may list cars. Created when Accounts reports HostRegistered.
 * Persisted in {@code listing.hosts} (made a JPA entity by jMolecules).
 */
@Table(name = "hosts", schema = "listing")
@Audited
@SQLDelete(sql = "UPDATE listing.hosts SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
public class Host extends BaseAggregateRoot implements AggregateRoot<Host, HostId> {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private HostId id;

    private boolean active;

    private Host(HostId id, boolean active) {
        this.id = Guard.notNull(id, "id");
        this.active = active;
    }

    public static Host enroll(HostId id) {
        return new Host(id, true);
    }

    public void reactivate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }
}
