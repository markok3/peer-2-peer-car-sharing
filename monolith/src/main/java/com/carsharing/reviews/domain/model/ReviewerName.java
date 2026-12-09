package com.carsharing.reviews.domain.model;

import com.carsharing.reviews.domain.enums.Party;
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
 * Local copy of a reviewer's name, shown on reviews. Filled only from the account owners' snapshot events ({@code RenterContactDetailsChanged},
 * {@code HostContactDetailsChanged}, migration step 0b) so this module never asks Renters or Hosts; the latest
 * snapshot wins. Only the name is kept. Persisted in {@code reviews.reviewer_names}.
 */
@Entity
@Table(name = "reviewer_names", schema = "reviews")
@Audited
@AuditTable(value = "reviewer_names_aud", schema = "reviews")
@SQLDelete(sql = "UPDATE reviews.reviewer_names SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class ReviewerName extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ReviewerNameId id;

    @Enumerated(EnumType.STRING)
    private Party party;

    private UUID accountId;

    private String firstName;

    /** {@code null} when the account has none. */
    private String lastName;

    /** When the owning module published the name kept here; older snapshots are ignored. */
    private Instant changedAt;

    private ReviewerName(Party party, UUID accountId, String firstName, String lastName, Instant changedAt) {
        this.id = ReviewerNameId.of(party, accountId);
        this.party = party;
        this.accountId = accountId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.changedAt = Guard.notNull(changedAt, "changedAt");
    }

    public static ReviewerName copied(Party party, UUID accountId, String firstName, String lastName, Instant changedAt) {
        return new ReviewerName(party, accountId, firstName, lastName, changedAt);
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
