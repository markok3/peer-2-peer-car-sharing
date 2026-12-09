package com.carsharing.notifications.domain.model;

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
 * Notifications' own copy of how to reach a support agent (migration step 0b), from Support's
 * {@code AgentContactDetailsChanged}; the latest snapshot wins. Used to alert the assignee of a late case.
 * Persisted in {@code notifications.agent_contacts}.
 */
@Entity
@Table(name = "agent_contacts", schema = "notifications")
@Audited
@AuditTable(value = "agent_contacts_aud", schema = "notifications")
@SQLDelete(sql = "UPDATE notifications.agent_contacts SET deleted = true, deleted_at = now() "
        + "WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class AgentContact extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private AgentId id;

    private String name;

    /** {@code null} when the staff login has no email. */
    private String email;

    /** When Support published the contact kept here; older snapshots are ignored. */
    private Instant changedAt;

    private AgentContact(AgentId id, String name, String email, Instant changedAt) {
        this.id = Guard.notNull(id, "id");
        this.name = name;
        this.email = email;
        this.changedAt = Guard.notNull(changedAt, "changedAt");
    }

    public static AgentContact copied(AgentId id, String name, String email, Instant changedAt) {
        return new AgentContact(id, name, email, changedAt);
    }

    /** A newer snapshot of the agent. Idempotent; an older or repeated one changes nothing. */
    public void changed(String newName, String newEmail, Instant at) {
        if (!Guard.notNull(at, "at").isAfter(changedAt)) {
            return;
        }
        this.name = newName;
        this.email = newEmail;
        this.changedAt = at;
    }
}
