package com.carsharing.renters.application.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param returnPath the app page the renter comes back to after the check (for example {@code /checkout/...});
 *                   {@code null} for the verification page
 */
public record StartLicenseCheckRequest(
        @Pattern(regexp = "^/(?!/).*", message = "must be a path of the web app") @Size(max = 500) String returnPath
) {
}
