package com.carsharing.balances.application.port;

import com.carsharing.balances.domain.model.GatewayReference;

/**
 * The provider's answer to a transfer.
 *
 * @param transfer      the transfer at the provider, when {@code sent}
 * @param failureReason why it was refused, when not {@code sent}
 */
public record TransferResult(boolean sent, GatewayReference transfer, String failureReason) {

    public static TransferResult sent(GatewayReference transfer) {
        return new TransferResult(true, transfer, null);
    }

    public static TransferResult refused(String reason) {
        return new TransferResult(false, null, reason);
    }
}
