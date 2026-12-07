package com.carsharing.payments.application.dto;

/**
 * A card setup was started. {@code clientToken} is opaque for the frontend's components: only its payment provider
 * folder uses it to confirm the card with the bank. Sent with {@code Cache-Control: no-store}.
 */
public record CardSetupResponse(String setupId, String clientToken) {
}
