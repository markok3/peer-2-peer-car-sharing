package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.Feature;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record ListingResponse(
        UUID id,
        UUID hostId,
        CarDto car,
        Set<Feature> features,
        RentalTermsDto rentalTerms,
        LocationDto location,
        MoneyDto dailyPrice,
        List<String> photoUrls,
        String status
) {
}
