package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import com.carsharing.support.events.AgentContactDetailsChanged;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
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
 * Aggregate root: a staff member who works support cases, known from their first visit to the console (id = the
 * staff login's {@code sub}). Keeps the name and email of their login, so cases can be assigned to them.
 * <p>
 * Also the persisted model (table {@code support.agents}).
 */
@Entity
@Table(name = "agents", schema = "support")
@Audited
@AuditTable(value = "agents_aud", schema = "support")
@SQLDelete(sql = "UPDATE support.agents SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class SupportAgent extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private AgentId id;

    private String displayName;

    private String email;

    private Instant lastSeenAt;

    private SupportAgent(AgentId id, String displayName, String email, Instant now) {
        this.id = Guard.notNull(id, "id");
        this.displayName = Guard.notBlank(displayName, "displayName");
        this.email = email;
        this.lastSeenAt = Guard.notNull(now, "now");
    }

    public static SupportAgent link(AgentId id, String displayName, String email, Instant now) {
        SupportAgent agent = new SupportAgent(id, displayName, email, now);
        agent.shareContactDetails();
        return agent;
    }

    /** The agent signed in again: their login's current name and email. */
    public void seen(String newDisplayName, String newEmail, Instant now) {
        boolean changed = !Objects.equals(displayName, newDisplayName) || !Objects.equals(email, newEmail);
        this.displayName = Guard.notBlank(newDisplayName, "displayName");
        this.email = newEmail;
        this.lastSeenAt = Guard.notNull(now, "now");
        if (changed) {
            shareContactDetails();
        }
    }

    /**
     * Publishes how to reach this agent ({@link AgentContactDetailsChanged}), so Notifications keeps its own copy
     * instead of asking Support.
     */
    private void shareContactDetails() {
        registerEvent(AgentContactDetailsChanged.of(id.value(), displayName, email));
    }

    public Assignee asAssignee() {
        return new Assignee(id.value(), displayName);
    }
}
