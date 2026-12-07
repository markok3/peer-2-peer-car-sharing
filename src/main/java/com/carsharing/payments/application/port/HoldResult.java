package com.carsharing.payments.application.port;

import com.carsharing.payments.application.enums.HoldStatus;
import com.carsharing.payments.domain.model.GatewayReference;
import java.time.Instant;

/**
 * What the provider says about a hold, read from the provider itself (never from the browser or a webhook body).
 *
 * @param hold          the hold at the provider; may be {@code null} only when {@code FAILED} before one existed
 * @param clientToken   for {@code ACTION_REQUIRED}: lets the provider's script in the browser run 3-D Secure; never
 *                      stored or logged
 * @param expiresAt     for {@code AUTHORIZED}: until when the hold can be charged
 * @param failureReason for {@code FAILED}: the bank's reason in words for the renter
 */
public record HoldResult(GatewayReference hold, HoldStatus status, String clientToken, Instant expiresAt,
                         String failureReason) {

    public static HoldResult failed(GatewayReference hold, String reason) {
        return new HoldResult(hold, HoldStatus.FAILED, null, null, reason);
    }

    @Override
    public String toString() {
        return "HoldResult[hold=" + hold + ", status=" + status + ", clientToken=***, expiresAt=" + expiresAt
                + ", failureReason=" + failureReason + "]";
    }
}
