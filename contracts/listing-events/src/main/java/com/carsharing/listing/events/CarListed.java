package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A listing became active and can be booked (first publication, relisting or resuming).
 * <p>
 * Carries the booking terms and the car summary too (added in booking plan v5), so Booking can open the car's
 * calendar without asking Listing. The pick-up pin and instructions were added in map location v1, the delivery
 * options in delivery v1; events stored before that read them as {@code null}.
 *
 * @param bookingMode        INSTANT or REQUEST
 * @param advanceNoticeHours how much notice the host needs before a trip starts
 * @param carName            make, model and year, for trip pages and emails
 * @param thumbnailUrl       the cover photo's thumbnail, {@code null} when it has none
 * @param pickupAddress      the street address, shown to the renter once booked
 * @param pickupLatitude     the host's pin at the pick-up spot, shown to the renter once booked
 * @param pickupLongitude    the host's pin at the pick-up spot, shown to the renter once booked
 * @param pickupInstructions how to find the car there, {@code null} when the host gave none
 * @param delivery           how the host delivers the car (delivery v1), {@code null} when not at all
 * @param securityDeposit    what renters leave on their card (security deposit v1), {@code null} for none
 * @param dailyMileageLimit  kilometres included per trip day (extra mileage v1), {@code null} for unlimited and in
 *                           events from before
 * @param extraKmFee         the fee per kilometre over the trip's allowance, {@code null} for unlimited
 */
@Externalized("carsharing.listing.listings::#{listingId()}")
public record CarListed(
        UUID eventId,
        Instant occurredAt,
        UUID listingId,
        UUID hostId,
        Money dailyPrice,
        String bookingMode,
        long advanceNoticeHours,
        int minTripDays,
        int maxTripDays,
        String carName,
        String thumbnailUrl,
        String city,
        String pickupAddress,
        Double pickupLatitude,
        Double pickupLongitude,
        String pickupInstructions,
        DeliveryOptions delivery,
        Money securityDeposit,
        Integer dailyMileageLimit,
        Money extraKmFee
) implements DomainEvent {

    public static CarListed of(UUID listingId, UUID hostId, Money dailyPrice, String bookingMode,
                               long advanceNoticeHours, int minTripDays, int maxTripDays, String carName,
                               String thumbnailUrl, String city, String pickupAddress, Double pickupLatitude,
                               Double pickupLongitude, String pickupInstructions,
                               DeliveryOptions delivery, Money securityDeposit, Integer dailyMileageLimit,
                               Money extraKmFee) {
        return new CarListed(UUID.randomUUID(), Instant.now(), listingId, hostId, dailyPrice, bookingMode,
                advanceNoticeHours, minTripDays, maxTripDays, carName, thumbnailUrl, city, pickupAddress,
                pickupLatitude, pickupLongitude, pickupInstructions, delivery, securityDeposit, dailyMileageLimit,
                extraKmFee);
    }
}
