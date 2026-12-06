package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.model.Feature;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

public record CreateListingRequest(
        @NotNull @Valid CarDto car,
        Set<Feature> features,
        @NotNull @Valid RentalTermsDto rentalTerms,
        @NotNull @Valid LocationDto location,
        @NotNull @Valid MoneyDto dailyPrice,
        @Size(max = 20) List<String> photoUrls
) {
}
