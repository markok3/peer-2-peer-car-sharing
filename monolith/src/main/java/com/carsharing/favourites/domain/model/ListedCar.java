package com.carsharing.favourites.domain.model;

import com.carsharing.favourites.domain.enums.CarStatus;
import com.carsharing.shared.domain.Money;

/**
 * A car as Listing reports it right now, translated into Favourites' language (see
 * {@code application.port.ICarDirectory}). Used to make the local {@link Car} copy of a car listed before
 * Favourites existed.
 */
public record ListedCar(ListingId listingId, CarDetails details, Money dailyPrice, CarStatus status) {
}
