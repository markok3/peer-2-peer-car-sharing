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
 * @param photos    in display order, cover photo first, with their permanent URLs
 * @param photoUrls plain photo URLs of listings created without the Media module
 */
public record PublicListingResponse(
        UUID id,
        PublicCarResponse car,
        PublicSpecsResponse specs,
        PublicLocationResponse location,
        MoneyDto dailyPrice,
        AvailabilityDto availability,
        RentalTermsDto rentalTerms,
        Set<Feature> features,
        String description,
        List<CarPhotoDto> photos,
        List<String> photoUrls
) {
}
