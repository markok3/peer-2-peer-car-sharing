package com.carsharing.favourites.domain.model;

import com.carsharing.favourites.domain.enums.FavouriteStatus;
import com.carsharing.favourites.events.CarFavourited;
import com.carsharing.favourites.events.CarUnfavourited;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: a car a renter saved with the heart. One per renter and car (constraint
 * {@code favourites_one_per_renter_and_car}); removing it is a state change ({@code REMOVED}), never a delete, and
 * saving the car again brings the same favourite back. Both are idempotent, so a double click or a retried request
 * changes nothing.
 * <p>
 * Only a car that is listed right now can be saved ({@link Car#ensureCanBeSaved()}); a saved car stays a favourite when
 * its host pauses or delists it. Also the persisted model (table {@code favourites.favourites}).
 */
@Entity
@Table(name = "favourites", schema = "favourites")
@Audited
@AuditTable(value = "favourites_aud", schema = "favourites")
@SQLDelete(sql = "UPDATE favourites.favourites SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Favourite extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private FavouriteId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id"))
    private RenterId renterId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "listing_id"))
    private ListingId listingId;

    @Enumerated(EnumType.STRING)
    private FavouriteStatus status;

    /** When the renter last saved the car; favourites are listed newest first. */
    private Instant savedAt;

    /** When the renter last removed it; {@code null} while saved. */
    private Instant removedAt;

    private Favourite(FavouriteId id, RenterId renterId, ListingId listingId) {
        this.id = Guard.notNull(id, "id");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.listingId = Guard.notNull(listingId, "listingId");
    }

    /** The renter saves a car for the first time. */
    public static Favourite save(FavouriteId id, RenterId renter, Car car, Instant now) {
        Guard.notNull(car, "car");
        Favourite favourite = new Favourite(id, renter, car.getListingId());
        favourite.markSaved(car, now);
        return favourite;
    }

    /** The renter saves the car again after removing it. Nothing changes when it is still saved. */
    public void saveAgain(Car car, Instant now) {
        Guard.notNull(car, "car");
        Guard.isTrue(car.getListingId().equals(listingId), "the favourite is for another car");
        if (isSaved()) {
            return;
        }
        markSaved(car, now);
    }

    /** The renter removes the car from their favourites. Nothing changes when it is already removed. */
    public void remove(Instant now) {
        if (!isSaved()) {
            return;
        }
        this.status = FavouriteStatus.REMOVED;
        this.removedAt = Guard.notNull(now, "now");
        registerEvent(CarUnfavourited.of(renterId.value(), listingId.value()));
    }

    public boolean isSaved() {
        return status == FavouriteStatus.SAVED;
    }

    private void markSaved(Car car, Instant now) {
        car.ensureCanBeSaved();
        this.status = FavouriteStatus.SAVED;
        this.savedAt = Guard.notNull(now, "now");
        this.removedAt = null;
        registerEvent(CarFavourited.of(renterId.value(), listingId.value()));
    }
}
