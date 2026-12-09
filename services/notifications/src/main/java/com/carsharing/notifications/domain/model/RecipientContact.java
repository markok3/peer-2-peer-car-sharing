package com.carsharing.notifications.domain.model;

import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.PhoneNumber;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Notifications' own copy of how to reach a renter or a host (migration step 0b,
 * docs/architecture/migration-step-0b-contact-copies-v1.md). Filled only from the owners' snapshot events
 * ({@code RenterContactDetailsChanged}, {@code HostContactDetailsChanged}); the latest snapshot wins. Notifications no
 * longer asks Renters or Hosts when it sends. Persisted in {@code notifications.recipient_contacts}.
 */
@Entity
@Table(name = "recipient_contacts", schema = "notifications")
@Audited
@AuditTable(value = "recipient_contacts_aud", schema = "notifications")
@SQLDelete(sql = "UPDATE notifications.recipient_contacts SET deleted = true, deleted_at = now() "
        + "WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class RecipientContact extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private RecipientContactId id;

    @Enumerated(EnumType.STRING)
    private RecipientKind kind;

    private UUID accountId;

    private String email;

    private String firstName;

    private boolean tripUpdateEmails;

    private boolean tipsAndOfferEmails;

    /** The verified mobile number in international format; {@code null} when none (always for renters). */
    private String mobileNumber;

    private boolean tripUpdateTexts;

    /** The owner closed the account. Kept for the record; emails still go out as before step 0b. */
    private boolean closed;

    /** When the owning module published the contact kept here; older snapshots are ignored. */
    private Instant changedAt;

    private RecipientContact(RecipientKind kind, UUID accountId, Snapshot snapshot) {
        this.id = RecipientContactId.of(kind, accountId);
        this.kind = kind;
        this.accountId = accountId;
        apply(snapshot);
    }

    /** The first snapshot of an account Notifications did not know. */
    public static RecipientContact copied(RecipientKind kind, UUID accountId, Snapshot snapshot) {
        return new RecipientContact(kind, accountId, snapshot);
    }

    /** A newer snapshot of the account. Idempotent; an older or repeated one changes nothing. */
    public void changed(Snapshot snapshot) {
        if (!Guard.notNull(snapshot, "snapshot").changedAt().isAfter(changedAt)) {
            return;
        }
        apply(snapshot);
    }

    /** What a message needs: where to send it, the greeting's name and what the person turned off. */
    public Recipient toRecipient() {
        return new Recipient(new Email(email), firstName, Recipient.declinedFrom(tripUpdateEmails, tipsAndOfferEmails),
                Objects.isNull(mobileNumber) ? null : new PhoneNumber(mobileNumber), tripUpdateTexts);
    }

    private void apply(Snapshot snapshot) {
        Guard.notNull(snapshot, "snapshot");
        this.email = Guard.notBlank(snapshot.email(), "email");
        this.firstName = snapshot.firstName();
        this.tripUpdateEmails = snapshot.tripUpdateEmails();
        this.tipsAndOfferEmails = snapshot.tipsAndOfferEmails();
        this.mobileNumber = snapshot.mobileNumber();
        this.tripUpdateTexts = snapshot.tripUpdateTexts();
        this.closed = snapshot.closed();
        this.changedAt = Guard.notNull(snapshot.changedAt(), "changedAt");
    }

    /** One snapshot of an account's contact, as its owner published it. */
    public record Snapshot(String email, String firstName, boolean tripUpdateEmails, boolean tipsAndOfferEmails,
                           String mobileNumber, boolean tripUpdateTexts, boolean closed, Instant changedAt) {
    }
}
