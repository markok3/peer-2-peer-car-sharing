package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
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
 * Listing's local copy of what renters may see of a host on a car page: the first name and the profile photo's
 * thumbnail. Filled only from Hosts' {@code HostPublicProfileChanged}; kept apart from {@link Host} (who may list),
 * because a host shares a profile while still onboarding. Never copied onto a listing.
 * Persisted in {@code listing.host_profiles}.
 */
@Entity
@Table(name = "host_profiles", schema = "listing")
@Audited
@AuditTable(value = "host_profiles_aud", schema = "listing")
@SQLDelete(sql = "UPDATE listing.host_profiles SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class HostProfile extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private HostId id;

    private String firstName;

    /** {@code null} while the host has no profile photo. */
    private String photoThumbnailUrl;

    /** When Hosts published the values kept here; older events are ignored. */
    private Instant changedAt;

    private HostProfile(HostId id, String firstName, String photoThumbnailUrl, Instant changedAt) {
        this.id = Guard.notNull(id, "id");
        this.firstName = Guard.notBlank(firstName, "firstName");
        this.photoThumbnailUrl = photoThumbnailUrl;
        this.changedAt = Guard.notNull(changedAt, "changedAt");
    }

    public static HostProfile shared(HostId id, String firstName, String photoThumbnailUrl, Instant changedAt) {
        return new HostProfile(id, firstName, photoThumbnailUrl, changedAt);
    }

    /** Hosts published a newer profile. Idempotent; an older or repeated one changes nothing. */
    public void changed(String newFirstName, String newPhotoThumbnailUrl, Instant at) {
        if (!at.isAfter(changedAt)) {
            return;
        }
        this.firstName = Guard.notBlank(newFirstName, "firstName");
        this.photoThumbnailUrl = newPhotoThumbnailUrl;
        this.changedAt = at;
    }
}
