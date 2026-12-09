package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.Feature;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * An active listing as anyone may see it (car page, search, home page rows). Leaves out what only the host and the
 * platform need: the host's id, plate, VIN, street address, condition, goals and the listing steps. Renters see the
 * city and the map position; the exact address comes with a booking.
 *
 * @param delivery how the host delivers the car (radius, fees, airports); never {@code null}
 * @param securityDeposit what renters leave on their card while they have the car (security deposit v1); {@code null}
 *                        for none
 * @param photos in display order, cover photo first, with their permanent URLs
 * @param host   first name and profile photo of the host; only on the car page ({@code GET /listings/{id}}), {@code null}
 *               in lists and search results, and until Listing has heard of the host's profile
 */
public record PublicListingResponse(
        UUID id,
        PublicCarResponse car,
        PublicSpecsResponse specs,
        PublicLocationResponse location,
        MoneyDto dailyPrice,
        AvailabilityDto availability,
        RentalTermsDto rentalTerms,
        PublicDeliveryResponse delivery,
        MoneyDto securityDeposit,
        Set<Feature> features,
        String description,
        List<CarPhotoDto> photos,
        PublicHostResponse host
) {
}
