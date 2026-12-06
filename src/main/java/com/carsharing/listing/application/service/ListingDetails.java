package com.carsharing.listing.application.service;

import com.carsharing.listing.domain.enums.Feature;
import com.carsharing.listing.domain.model.Car;
import com.carsharing.listing.domain.model.CarSpecs;
import com.carsharing.listing.domain.model.Location;
import com.carsharing.listing.domain.model.RentalTerms;
import java.util.List;
import java.util.Set;

/**
 * The descriptive part of a listing created in one go, as domain values.
 */
public record ListingDetails(
        Car car,
        CarSpecs specs,
        Set<Feature> features,
        RentalTerms rentalTerms,
        Location location,
        List<String> photoUrls
) {
}
