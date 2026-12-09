package com.carsharing.balances.application.port;

/**
 * The payout provider refused to open a host's payout account or start its onboarding because of how the platform is
 * set up (for example a payout country the platform account cannot open accounts in). Retrying does not help, so it
 * is answered with 422, not 503. The message names the provider's error code and request id, never secrets.
 */
public class PayoutAccountRefusedException extends RuntimeException {

    public PayoutAccountRefusedException(String message, Throwable cause) {
        super(message, cause);
    }
}
