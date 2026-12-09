package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.exception.NotAHostException;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Listing's own view of a host account: who may list cars. Created when Hosts reports HostActivated.
 * Persisted in {@code listing.hosts}.
 */
@Entity
@Table(name = "hosts", schema = "listing")
@Audited
@AuditTable(value = "hosts_aud", schema = "listing")
@SQLDelete(sql = "UPDATE listing.hosts SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Host extends BaseAggregateRoot {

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

    /**
     * Only an active host account may list cars.
     */
    public void ensureCanList() {
        if (!active) {
            throw new NotAHostException(id);
        }
    }

    /**
     * Idempotent: reactivating an active host changes nothing.
     */
    public void reactivate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }
}
