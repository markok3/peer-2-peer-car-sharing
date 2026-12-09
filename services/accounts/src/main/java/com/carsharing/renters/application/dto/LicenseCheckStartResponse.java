package com.carsharing.renters.application.dto;

/**
 * @param url where to send the renter: the ID verification provider's capture flow
 */
public record LicenseCheckStartResponse(String checkId, String url) {
}
