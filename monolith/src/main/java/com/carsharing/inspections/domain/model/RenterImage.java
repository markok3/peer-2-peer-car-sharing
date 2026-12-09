package com.carsharing.inspections.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Trip inspections' local copy of a public image a renter uploaded and Media processed ({@code ImageProcessed}): whose
 * it is and its permanent URLs. A photo attached to an inspection before the event arrives is filled in from it when
 * it does. Persisted in {@code inspections.renter_images}.
 */
@Entity
@Table(name = "renter_images", schema = "inspections")
@Audited
@AuditTable(value = "renter_images_aud", schema = "inspections")
@SQLDelete(sql = "UPDATE inspections.renter_images SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class RenterImage extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ImageId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id"))
    private RenterId renterId;

    private int specVersion;

    @Embedded
    private ImageUrls urls;

    private RenterImage(ImageId id, RenterId renterId, int specVersion, ImageUrls urls) {
        this.id = Guard.notNull(id, "id");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.specVersion = specVersion;
        this.urls = Guard.notNull(urls, "urls");
    }

    public static RenterImage processed(ImageId id, RenterId uploadedBy, int specVersion, ImageUrls urls) {
        return new RenterImage(id, uploadedBy, specVersion, urls);
    }

    /**
     * Media reprocessed the image (new URLs). An older or repeated version is ignored, because events can arrive
     * more than once and out of order.
     *
     * @return whether the URLs changed
     */
    public boolean reprocessed(int newSpecVersion, ImageUrls newUrls) {
        if (newSpecVersion <= specVersion) {
            return false;
        }
        this.specVersion = newSpecVersion;
        this.urls = Guard.notNull(newUrls, "urls");
        return true;
    }

    public boolean uploadedBy(RenterId renter) {
        return renterId.equals(renter);
    }
}
