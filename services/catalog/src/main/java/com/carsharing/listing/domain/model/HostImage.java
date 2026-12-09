package com.carsharing.listing.domain.model;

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
 * Listing's local copy of a public image a host uploaded and Media processed ({@code ImageProcessed}): whose it is
 * and its permanent URLs. A photo attached to a listing before the event arrives is filled in from it when it does.
 * Persisted in {@code listing.host_images}.
 */
@Entity
@Table(name = "host_images", schema = "listing")
@Audited
@AuditTable(value = "host_images_aud", schema = "listing")
@SQLDelete(sql = "UPDATE listing.host_images SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class HostImage extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ImageId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    private int specVersion;

    @Embedded
    private ImageUrls urls;

    private HostImage(ImageId id, HostId hostId, int specVersion, ImageUrls urls) {
        this.id = Guard.notNull(id, "id");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.specVersion = specVersion;
        this.urls = Guard.notNull(urls, "urls");
    }

    public static HostImage processed(ImageId id, HostId uploadedBy, int specVersion, ImageUrls urls) {
        return new HostImage(id, uploadedBy, specVersion, urls);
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

    public boolean uploadedBy(HostId host) {
        return hostId.equals(host);
    }
}
