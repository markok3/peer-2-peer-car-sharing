package com.carsharing.renters.domain.enums;

/**
 * Where a renter's automatic driver's license check stands.
 * <ul>
 *   <li>{@code STARTED}: the renter was sent to the ID verification provider;</li>
 *   <li>{@code IN_REVIEW}: the provider's own reviewers are looking at it; their next decision settles it;</li>
 *   <li>{@code APPROVED}: the license is verified;</li>
 *   <li>{@code RETRY_NEEDED}: not verified; the renter checks again, with the hint.</li>
 * </ul>
 */
public enum LicenseCheckStatus {
    STARTED,
    IN_REVIEW,
    APPROVED,
    RETRY_NEEDED
}
