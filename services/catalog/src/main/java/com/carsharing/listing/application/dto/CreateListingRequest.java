package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.Feature;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * {@code POST /listings}: a listing in one go (API clients, demo data).
 *
 * @param photoIds ids of images uploaded through the Media module, in display order (cover photo first)
 */
public record CreateListingRequest(
        @NotNull @Valid CarDto car,
        Set<Feature> features,
        @NotNull @Valid RentalTermsDto rentalTerms,
        @NotNull @Valid LocationDto location,
        @NotNull @Valid MoneyDto dailyPrice,
        @Size(max = 20) List<@NotNull UUID> photoIds
) {
}
