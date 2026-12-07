package com.carsharing.payments.application.dto;

import java.util.UUID;

/**
 * Where the renter's payment for a trip is.
 *
 * @param authorizationId send it as {@code paymentAuthorizationId} when booking
 * @param status          {@code AUTHORIZED} (book now), {@code ACTION_REQUIRED} (run 3-D Secure with
 *                        {@code clientToken}, then confirm), {@code PENDING} (ask again), {@code FAILED}
 *                        ({@code failureReason} says why) or {@code VOIDED}
 * @param clientToken     only for {@code ACTION_REQUIRED}; for the provider's script in the browser. Sent with
 *                        {@code Cache-Control: no-store}
 */
public record TripAuthorizationResponse(UUID authorizationId, String status, String clientToken,
                                        AmountResponse amount, String failureReason) {

    @Override
    public String toString() {
        return "TripAuthorizationResponse[authorizationId=" + authorizationId + ", status=" + status
                + ", clientToken=***, amount=" + amount + ", failureReason=" + failureReason + "]";
    }
}
