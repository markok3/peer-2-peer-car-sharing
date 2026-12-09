package com.carsharing.claims.domain.model;

import com.carsharing.claims.domain.enums.ClaimPhotoStatus;
import com.carsharing.claims.domain.enums.PhotoStatus;
import com.carsharing.claims.domain.enums.UploaderKind;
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
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Damage claims' local copy of Media's answer about a public image ({@code ImageProcessed} or {@code ImageRejected}):
 * who uploaded it and, once processed, its permanent URLs. Kept for every uploader, so an image someone else uploaded
 * is recognised and refused. A claim keeps only image ids; how each photo shows is worked out from this copy when the
 * claim is read ({@link #shownFor}). Persisted in {@code claims.claim_photos}.
 */
@Entity
@Table(name = "claim_photos", schema = "claims")
@Audited
@AuditTable(value = "claim_photos_aud", schema = "claims")
@SQLDelete(sql = "UPDATE claims.claim_photos SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class ClaimPhoto extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ImageId id;

    @Enumerated(EnumType.STRING)
    private UploaderKind uploaderKind;

    private UUID uploaderId;

    @Enumerated(EnumType.STRING)
    private ClaimPhotoStatus status;

    private int specVersion;

    /** {@code null} for a rejected image. */
    @Embedded
    private ImageUrls urls;

    private ClaimPhoto(ImageId id, UploaderKind uploaderKind, UUID uploaderId, ClaimPhotoStatus status,
                       int specVersion, ImageUrls urls) {
        this.id = Guard.notNull(id, "id");
        this.uploaderKind = Guard.notNull(uploaderKind, "uploaderKind");
        this.uploaderId = Guard.notNull(uploaderId, "uploaderId");
        this.status = Guard.notNull(status, "status");
        this.specVersion = specVersion;
        this.urls = urls;
    }

    public static ClaimPhoto processed(ImageId id, UploaderKind uploaderKind, UUID uploaderId, int specVersion,
                                       ImageUrls urls) {
        return new ClaimPhoto(id, uploaderKind, uploaderId, ClaimPhotoStatus.READY, specVersion,
                Guard.notNull(urls, "urls"));
    }

    public static ClaimPhoto rejected(ImageId id, UploaderKind uploaderKind, UUID uploaderId) {
        return new ClaimPhoto(id, uploaderKind, uploaderId, ClaimPhotoStatus.REJECTED, 0, null);
    }

    /**
     * Media (re)processed the image. An older or repeated version changes nothing, because events can arrive more
     * than once and out of order; a rejected image stays rejected.
     */
    public void reprocessed(int newSpecVersion, ImageUrls newUrls) {
        if (status == ClaimPhotoStatus.REJECTED || newSpecVersion <= specVersion) {
            return;
        }
        this.specVersion = newSpecVersion;
        this.urls = Guard.notNull(newUrls, "urls");
    }

    public boolean uploadedBy(HostId host) {
        return uploaderKind == UploaderKind.HOST && uploaderId.equals(host.value());
    }

    /** May the host attach this image to a claim: their own, and not refused by Media. */
    public boolean usableBy(HostId host) {
        return uploadedBy(host) && status == ClaimPhotoStatus.READY;
    }

    /** How the image shows on a claim filed by {@code host}: never a picture someone else uploaded. */
    public ShownPhoto shownFor(HostId host) {
        UUID imageId = id.value();
        return usableBy(host)
                ? new ShownPhoto(imageId, PhotoStatus.READY, urls.thumbnailUrl(), urls.largeUrl())
                : ShownPhoto.rejected(imageId);
    }
}
