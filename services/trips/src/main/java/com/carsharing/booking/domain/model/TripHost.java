package com.carsharing.booking.domain.model;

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
 * Booking's local copy of what a renter may see of the host of their trip: the first name and the profile photo's
 * thumbnail. Filled only from Hosts' {@code HostPublicProfileChanged} and looked up by the booking's host id when a
 * booking is shown; never copied onto a booking (a new photo shows on old trips too).
 * Persisted in {@code booking.trip_hosts}.
 */
@Entity
@Table(name = "trip_hosts", schema = "booking")
@Audited
@AuditTable(value = "trip_hosts_aud", schema = "booking")
@SQLDelete(sql = "UPDATE booking.trip_hosts SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class TripHost extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private HostId id;

    private String firstName;

    /** {@code null} while the host has no profile photo. */
    private String photoThumbnailUrl;

    /** When Hosts published the values kept here; older events are ignored. */
    private Instant changedAt;

    private TripHost(HostId id, String firstName, String photoThumbnailUrl, Instant changedAt) {
        this.id = Guard.notNull(id, "id");
        this.firstName = Guard.notBlank(firstName, "firstName");
        this.photoThumbnailUrl = photoThumbnailUrl;
        this.changedAt = Guard.notNull(changedAt, "changedAt");
    }

    public static TripHost shared(HostId id, String firstName, String photoThumbnailUrl, Instant changedAt) {
        return new TripHost(id, firstName, photoThumbnailUrl, changedAt);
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
