package com.carsharing.hosts.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param code the six-digit code sent by SMS; leave it out while phone verification is turned off
 *             ({@code app.hosts.phone-verification-required=false}, the default for now)
 */
public record VerifyPhoneNumberRequest(
        @NotBlank @Size(max = 20) String phoneNumber,
        @Pattern(regexp = "^[0-9]{6}$") String code
) {
}
