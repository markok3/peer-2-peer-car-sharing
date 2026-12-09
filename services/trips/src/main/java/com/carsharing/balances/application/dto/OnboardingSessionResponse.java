package com.carsharing.balances.application.dto;

/**
 * Lets the provider's onboarding component in the browser work on the host's payout account, for one page load.
 * Never stored or logged; sent with {@code Cache-Control: no-store}.
 *
 * @param provider    {@code fake} or {@code stripe}
 * @param clientToken the provider's short-lived session secret
 */
public record OnboardingSessionResponse(String provider, String clientToken) {

    @Override
    public String toString() {
        return "OnboardingSessionResponse[provider=" + provider + ", clientToken=***]";
    }
}
