package com.carsharing.inspections.domain.repository;

import com.carsharing.inspections.domain.enums.CarDamageStatus;
import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.CarDamage;
import com.carsharing.inspections.domain.model.CarDamageId;
import com.carsharing.inspections.domain.model.ListingId;
import com.carsharing.inspections.domain.model.RenterId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * A car's damage register. Damage is never deleted: repaired damage keeps its row ({@code REPAIRED}).
 * <p>
 * Spring Data repository of the {@link CarDamage} aggregate. Saving publishes its domain events.
 */
public interface CarDamageRepository extends Repository<CarDamage, CarDamageId> {

    CarDamage save(CarDamage damage);

    Optional<CarDamage> findById(CarDamageId id);

    boolean existsById(CarDamageId id);

    /** A car's damage in one status, newest first (index {@code car_damages_listing_idx}). */
    List<CarDamage> findByListingIdAndStatusOrderByReportedAtDesc(ListingId listingId, CarDamageStatus status);

    /** A car's whole register, newest first. */
    List<CarDamage> findByListingIdOrderByReportedAtDesc(ListingId listingId);

    /** Damage reported in one trip's inspections, oldest first (Trip inspections' open host service TripDamages). */
    List<CarDamage> findByBookingIdOrderByReportedAtAsc(BookingId bookingId);

    /** Damage a renter reported, to fill in photos when Media processes one of their images. */
    List<CarDamage> findByReportedBy(RenterId renterId);

    default List<CarDamage> activeOf(ListingId listingId) {
        return findByListingIdAndStatusOrderByReportedAtDesc(listingId, CarDamageStatus.ACTIVE);
    }
}
