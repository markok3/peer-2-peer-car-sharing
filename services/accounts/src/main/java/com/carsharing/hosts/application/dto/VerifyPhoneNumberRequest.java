package com.carsharing.hosts.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param phoneNumber the number the code was sent to, in international format ({@code +38970123456})
 * @param code        the code sent by SMS (four to ten digits; Twilio Verify sends six by default)
 */
public record VerifyPhoneNumberRequest(
        @NotBlank @Size(max = 20) String phoneNumber,
        @NotBlank @Pattern(regexp = "^[0-9]{4,10}$", message = "Enter the code from the text message") String code
) {
}
