package com.carsharing.hosts.domain.model;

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
 * Hosts' local copy of a public image a host uploaded and Media processed ({@code ImageProcessed}): whose it is and
 * its permanent URLs. Lets a host account check its profile photo without calling Media.
 * Persisted in {@code hosts.uploaded_images}.
 */
@Entity
@Table(name = "uploaded_images", schema = "hosts")
@Audited
@AuditTable(value = "uploaded_images_aud", schema = "hosts")
@SQLDelete(sql = "UPDATE hosts.uploaded_images SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class UploadedImage extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ImageId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    private int specVersion;

    @Embedded
    private ImageUrls urls;

    private UploadedImage(ImageId id, HostId hostId, int specVersion, ImageUrls urls) {
        this.id = Guard.notNull(id, "id");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.specVersion = specVersion;
        this.urls = Guard.notNull(urls, "urls");
    }

    public static UploadedImage processed(ImageId id, HostId uploadedBy, int specVersion, ImageUrls urls) {
        return new UploadedImage(id, uploadedBy, specVersion, urls);
    }

    /**
     * Media reprocessed the image (new URLs). An older or repeated version is ignored, because events can arrive
     * more than once and out of order.
     */
    public void reprocessed(int newSpecVersion, ImageUrls newUrls) {
        if (newSpecVersion > specVersion) {
            this.specVersion = newSpecVersion;
            this.urls = Guard.notNull(newUrls, "urls");
        }
    }

    public boolean uploadedBy(HostId host) {
        return hostId.equals(host);
    }
}
