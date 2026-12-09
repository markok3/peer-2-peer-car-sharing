package com.carsharing.claims.domain.model;

import com.carsharing.claims.domain.enums.EntryAuthor;
import com.carsharing.claims.domain.enums.EntryKind;
import com.carsharing.shared.domain.BaseEntity;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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
 * Entity inside the {@link DamageClaim} aggregate: one entry of the claim's timeline (filed, answered, a comment, a
 * staff note, the decision...), numbered per claim. Created only by its claim and never changed. Staff notes are
 * {@code internal}: never shown to the host or the renter. Persisted in {@code claims.claim_entries}.
 */
@Entity
@Table(name = "claim_entries", schema = "claims")
@Audited
@AuditTable(value = "claim_entries_aud", schema = "claims")
@SQLDelete(sql = "UPDATE claims.claim_entries SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class ClaimEntry extends BaseEntity {

    public static final int MAX_TEXT = 2000;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ClaimEntryId id;

    /** The claim, by id (the {@code claim_id} column), never by object. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "claim_id", updatable = false))
    private ClaimId claimId;

    private int sequence;

    @Enumerated(EnumType.STRING)
    private EntryAuthor author;

    /** The host's, renter's or staff member's account id; {@code null} for the system. */
    private UUID authorId;

    private String authorName;

    @Enumerated(EnumType.STRING)
    private EntryKind kind;

    private String text;

    private boolean internal;

    private Instant postedAt;

    ClaimEntry(ClaimId claimId, int sequence, EntryAuthor author, UUID authorId, String authorName, EntryKind kind,
               String text, boolean internal, Instant postedAt) {
        this.id = new ClaimEntryId(UUID.randomUUID());
        this.claimId = Guard.notNull(claimId, "claimId");
        Guard.isTrue(sequence > 0, "sequence must be positive");
        this.sequence = sequence;
        this.author = Guard.notNull(author, "author");
        this.authorId = authorId;
        this.authorName = authorName;
        this.kind = Guard.notNull(kind, "kind");
        this.text = text;
        this.internal = internal;
        this.postedAt = Guard.notNull(postedAt, "postedAt");
    }
}
