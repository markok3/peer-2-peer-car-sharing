package com.carsharing.favourites.domain.model;

import jakarta.persistence.Embeddable;

/**
 * What a favourite's card shows about the car: its name ("Volkswagen Golf 2019"), the cover photo's thumbnail and the
 * city. Copied from Listing.
 *
 * @param thumbnailUrl {@code null} while the cover photo is processing
 * @param city         {@code null} when Listing did not send one
 */
@Embeddable
public record CarDetails(String carName, String thumbnailUrl, String city) {
}
