package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.ParticipantImageStatus;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.event.ParticipantImageChanged;
import com.carsharing.shared.domain.BaseAggregateRoot;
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
 * Messaging's local copy of what Media answered about an image a renter or host uploaded: processed
 * ({@code ImageProcessed}, public images only: size and permanent URLs) or rejected ({@code ImageRejected}). Used to
 * check that a sender attaches only their own images and, every time a message is read, to show its photos without
 * calling Media. Persisted in {@code messaging.participant_images}.
 * <p>
 * Media's events can arrive more than once and out of order: an older or repeated version changes nothing, and a
 * rejection is final. Every change publishes {@link ParticipantImageChanged}.
 */
@Entity
@Table(name = "participant_images", schema = "messaging")
@Audited
@AuditTable(value = "participant_images_aud", schema = "messaging")
@SQLDelete(sql = "UPDATE messaging.participant_images SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class ParticipantImage extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ImageId id;

    @Enumerated(EnumType.STRING)
    private ParticipantRole uploaderRole;

    private UUID uploaderId;

    @Enumerated(EnumType.STRING)
    private ParticipantImageStatus status;

    /** Media's variant specification the URLs were made with; 0 for a rejected image. */
    private int specVersion;

    private int width;

    private int height;

    /** {@code null} for a rejected image. */
    @Embedded
    private ImageUrls urls;

    private ParticipantImage(ImageId id, Actor uploader, ParticipantImageStatus status) {
        this.id = Guard.notNull(id, "id");
        Guard.notNull(uploader, "uploader");
        this.uploaderRole = uploader.role();
        this.uploaderId = uploader.accountId();
        this.status = status;
    }

    public static ParticipantImage processed(ImageId id, Actor uploader, int specVersion, int width, int height,
                                             ImageUrls urls, Instant now) {
        ParticipantImage image = new ParticipantImage(id, uploader, ParticipantImageStatus.READY);
        image.specVersion = specVersion;
        image.width = width;
        image.height = height;
        image.urls = Guard.notNull(urls, "urls");
        image.changed(now);
        return image;
    }

    public static ParticipantImage rejected(ImageId id, Actor uploader, Instant now) {
        ParticipantImage image = new ParticipantImage(id, uploader, ParticipantImageStatus.REJECTED);
        image.changed(now);
        return image;
    }

    /**
     * Media reprocessed the image (new URLs). Ignored for an older or repeated version and for a rejected image.
     */
    public void reprocessed(int newSpecVersion, int newWidth, int newHeight, ImageUrls newUrls, Instant now) {
        if (isRejected() || newSpecVersion <= specVersion) {
            return;
        }
        this.specVersion = newSpecVersion;
        this.width = newWidth;
        this.height = newHeight;
        this.urls = Guard.notNull(newUrls, "urls");
        changed(now);
    }

    public boolean isRejected() {
        return status == ParticipantImageStatus.REJECTED;
    }

    public boolean uploadedBy(Actor actor) {
        return uploaderRole == actor.role() && uploaderId.equals(actor.accountId());
    }

    public Actor uploader() {
        return new Actor(uploaderRole, uploaderId);
    }

    private void changed(Instant now) {
        registerEvent(ParticipantImageChanged.of(id.value(), uploaderRole.name(), uploaderId, now));
    }
}
