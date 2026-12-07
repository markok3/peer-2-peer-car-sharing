package com.carsharing.payments.application.port;

import com.carsharing.payments.domain.enums.DisputeStatus;
import com.carsharing.payments.domain.model.GatewayReference;
import java.time.Instant;

/**
 * What the provider says about a dispute, read from the provider itself.
 *
 * @param dispute   the dispute at the provider
 * @param charge    the charged money it is about (the trip payment's charge)
 * @param reason    the bank's reason code
 * @param respondBy until when evidence can be sent; may be {@code null}
 */
public record DisputeResult(GatewayReference dispute, GatewayReference charge, long amountMinor, String currency,
                            DisputeStatus status, String reason, Instant respondBy) {
}
