package com.carsharing.favourites.domain.repository;

import com.carsharing.favourites.domain.enums.FavouriteStatus;
import com.carsharing.favourites.domain.model.Favourite;
import com.carsharing.favourites.domain.model.FavouriteId;
import com.carsharing.favourites.domain.model.ListingId;
import com.carsharing.favourites.domain.model.RenterId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Favourites are never deleted: removed ones are kept as {@code REMOVED}.
 * <p>
 * Spring Data repository of the {@link Favourite} aggregate. Saving publishes its domain events.
 */
public interface FavouriteRepository extends Repository<Favourite, FavouriteId> {

    Favourite save(Favourite favourite);

    /** At most one per renter and car, saved or removed (constraint {@code favourites_one_per_renter_and_car}). */
    Optional<Favourite> findByRenterIdAndListingId(RenterId renterId, ListingId listingId);

    List<Favourite> findByRenterIdAndStatusOrderBySavedAtDesc(RenterId renterId, FavouriteStatus status);

    /** The renter's saved cars, the one saved last first. */
    default List<Favourite> findSavedBy(RenterId renterId) {
        return findByRenterIdAndStatusOrderBySavedAtDesc(renterId, FavouriteStatus.SAVED);
    }
}
