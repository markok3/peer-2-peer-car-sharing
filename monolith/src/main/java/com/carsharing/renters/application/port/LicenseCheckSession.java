package com.carsharing.renters.application.port;

/**
 * A check opened at the ID verification provider.
 *
 * @param checkId the provider's id of the check
 * @param url     where the renter goes to photograph their license and take a selfie
 */
public record LicenseCheckSession(String checkId, String url) {
}
