package com.carsharing.listing.application.dto;

/**
 * The host of a car as anyone may see it on the car page: first name and profile photo only, never the host's id,
 * last name or contact details.
 *
 * @param photoUrl the profile photo's thumbnail (320 px), {@code null} when the host has none
 */
public record PublicHostResponse(String firstName, String photoUrl) {
}
