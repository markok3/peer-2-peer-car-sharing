package com.carsharing.payments.application.dto;

import java.util.UUID;

/**
 * The renter leaves the trip's security deposit on one of their saved cards (security deposit v1).
 *
 * @param paymentMethodId the saved card; {@code null} for the card that paid for the trip (or the default card)
 */
public record HoldDepositRequest(UUID paymentMethodId) {
}
