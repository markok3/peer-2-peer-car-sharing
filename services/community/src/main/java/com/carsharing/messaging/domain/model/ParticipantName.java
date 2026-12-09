package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Local copy of a participant's name, shown in the inbox and the chat ("Ana P."). Filled only from the account owners' snapshot events ({@code RenterContactDetailsChanged},
 * {@code HostContactDetailsChanged}, migration step 0b) so this module never asks Renters or Hosts; the latest
 * snapshot wins. Only the name is kept. Persisted in {@code messaging.participant_names}.
 */
@Entity
@Table(name = "participant_names", schema = "messaging")
@Audited
@AuditTable(value = "participant_names_aud", schema = "messaging")
@SQLDelete(sql = "UPDATE messaging.participant_names SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class ParticipantName extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ParticipantNameId id;

    @Enumerated(EnumType.STRING)
    private ParticipantRole role;

    private UUID accountId;

    private String firstName;

    /** {@code null} when the account has none. */
    private String lastName;

    /** When the owning module published the name kept here; older snapshots are ignored. */
    private Instant changedAt;

    private ParticipantName(ParticipantRole role, UUID accountId, String firstName, String lastName, Instant changedAt) {
        this.id = ParticipantNameId.of(role, accountId);
        this.role = role;
        this.accountId = accountId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.changedAt = Guard.notNull(changedAt, "changedAt");
    }

    public static ParticipantName copied(ParticipantRole role, UUID accountId, String firstName, String lastName, Instant changedAt) {
        return new ParticipantName(role, accountId, firstName, lastName, changedAt);
    }

    /** A newer snapshot of the account. Idempotent; an older or repeated one changes nothing. */
    public void changed(String newFirstName, String newLastName, Instant at) {
        if (!Guard.notNull(at, "at").isAfter(changedAt)) {
            return;
        }
        this.firstName = newFirstName;
        this.lastName = newLastName;
        this.changedAt = at;
    }
}
