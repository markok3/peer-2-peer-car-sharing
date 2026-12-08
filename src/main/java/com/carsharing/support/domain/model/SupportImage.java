package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import com.carsharing.support.domain.enums.ImageUploaderKind;
import com.carsharing.support.domain.enums.PhotoStatus;
import com.carsharing.support.domain.enums.SupportImageStatus;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Support's local copy of Media's answer about a public image ({@code ImageProcessed} or {@code ImageRejected}): who
 * uploaded it and, once processed, its permanent URLs. Kept for every uploader (renters, hosts and staff), so a
 * photo someone else uploaded is recognised and never shown. Case entries keep only image ids; how each photo shows
 * is worked out from this copy when the thread is read ({@link #shownFor}). Persisted in {@code support.images}.
 */
@Entity
@Table(name = "images", schema = "support")
@Audited
@AuditTable(value = "images_aud", schema = "support")
@SQLDelete(sql = "UPDATE support.images SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class SupportImage extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private SupportImageId id;

    @Enumerated(EnumType.STRING)
    private ImageUploaderKind uploaderKind;

    private UUID uploaderId;

    @Enumerated(EnumType.STRING)
    private SupportImageStatus status;

    private int specVersion;

    /** {@code null} for a rejected image. */
    @Embedded
    private ImageUrls urls;

    private SupportImage(SupportImageId id, ImageUploaderKind uploaderKind, UUID uploaderId,
                         SupportImageStatus status, int specVersion, ImageUrls urls) {
        this.id = Guard.notNull(id, "id");
        this.uploaderKind = Guard.notNull(uploaderKind, "uploaderKind");
        this.uploaderId = Guard.notNull(uploaderId, "uploaderId");
        this.status = Guard.notNull(status, "status");
        this.specVersion = specVersion;
        this.urls = urls;
    }

    public static SupportImage processed(SupportImageId id, ImageUploaderKind uploaderKind, UUID uploaderId,
                                         int specVersion, ImageUrls urls) {
        return new SupportImage(id, uploaderKind, uploaderId, SupportImageStatus.READY, specVersion,
                Guard.notNull(urls, "urls"));
    }

    public static SupportImage rejected(SupportImageId id, ImageUploaderKind uploaderKind, UUID uploaderId) {
        return new SupportImage(id, uploaderKind, uploaderId, SupportImageStatus.REJECTED, 0, null);
    }

    /**
     * Media (re)processed the image. An older or repeated version changes nothing, because events can arrive more
     * than once and out of order; a rejected image stays rejected.
     */
    public void reprocessed(int newSpecVersion, ImageUrls newUrls) {
        if (status == SupportImageStatus.REJECTED || newSpecVersion <= specVersion) {
            return;
        }
        this.specVersion = newSpecVersion;
        this.urls = Guard.notNull(newUrls, "urls");
    }

    /** How the image shows in an entry written by this uploader: never a picture someone else uploaded. */
    public ShownPhoto shownFor(ImageUploaderKind authorKind, UUID authorId) {
        UUID imageId = id.value();
        boolean own = uploaderKind == authorKind && uploaderId.equals(authorId);
        return own && status == SupportImageStatus.READY
                ? new ShownPhoto(imageId, PhotoStatus.READY, urls.thumbnailUrl(),
                urls.largeUrl())
                : ShownPhoto.rejected(imageId);
    }
}
