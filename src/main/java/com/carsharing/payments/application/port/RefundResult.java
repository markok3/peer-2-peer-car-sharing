package com.carsharing.payments.application.port;

import com.carsharing.payments.application.enums.RefundOutcome;
import com.carsharing.payments.domain.model.GatewayReference;

/**
 * What the provider says about a refund, read from the provider itself.
 *
 * @param refund        the refund at the provider; {@code null} only when it failed before one existed
 * @param failureReason for {@code FAILED}: the provider's reason
 */
public record RefundResult(GatewayReference refund, RefundOutcome outcome, String failureReason) {
}
