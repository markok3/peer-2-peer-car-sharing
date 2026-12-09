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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Messaging's local copy of a participant's profile photo (the thumbnail's permanent URL), shown next to their name
 * in the inbox and the chat. One per account, whatever conversations it is in. Filled from the owning module's events
 * (hosts: {@code HostPublicProfileChanged}); renters have no profile photos yet. Persisted in
 * {@code messaging.participant_photos}.
 */
@Entity
@Table(name = "participant_photos", schema = "messaging")
@Audited
@AuditTable(value = "participant_photos_aud", schema = "messaging")
@SQLDelete(sql = "UPDATE messaging.participant_photos SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class ParticipantPhoto extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ParticipantPhotoId id;

    @Enumerated(EnumType.STRING)
    private ParticipantRole role;

    /** {@code null} when the participant removed or never had a photo. */
    private String thumbnailUrl;

    /** When the owning module published the photo kept here; older events are ignored. */
    private Instant changedAt;

    private ParticipantPhoto(ParticipantPhotoId id, ParticipantRole role, String thumbnailUrl, Instant changedAt) {
        this.id = Guard.notNull(id, "id");
        this.role = Guard.notNull(role, "role");
        this.thumbnailUrl = thumbnailUrl;
        this.changedAt = Guard.notNull(changedAt, "changedAt");
    }

    public static ParticipantPhoto of(ParticipantRole role, ParticipantPhotoId accountId, String thumbnailUrl,
                                      Instant changedAt) {
        return new ParticipantPhoto(accountId, role, thumbnailUrl, changedAt);
    }

    /** A newer photo was published. Idempotent; an older or repeated one changes nothing. */
    public void changed(String newThumbnailUrl, Instant at) {
        if (!at.isAfter(changedAt)) {
            return;
        }
        this.thumbnailUrl = newThumbnailUrl;
        this.changedAt = at;
    }

    public boolean belongsTo(ParticipantRole participantRole) {
        return role == participantRole;
    }
}
