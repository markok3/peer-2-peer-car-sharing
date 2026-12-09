package com.carsharing.payments.application.dto;

/**
 * What the frontend needs to show the right card fields. No keys: the provider's publishable key lives in the
 * frontend's own environment.
 *
 * @param provider {@code fake} or {@code stripe}
 */
public record PaymentsConfigResponse(String provider, String settlementCurrency) {
}
