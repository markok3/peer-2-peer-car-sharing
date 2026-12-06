package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.Feature;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

/**
 * Replaces the descriptive details of a listing. The price has its own endpoint.
 */
public record ReviseListingRequest(
        @NotNull @Valid CarDto car,
        Set<Feature> features,
        @NotNull @Valid RentalTermsDto rentalTerms,
        @NotNull @Valid LocationDto location,
        @Size(max = 20) List<String> photoUrls
) {
}
