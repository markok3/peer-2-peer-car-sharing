package com.carsharing.payments.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The renter wants to pay for this car on these dates with this saved card. No amount: the price comes from Booking.
 *
 * @param endDate  the return day
 * @param delivery            delivery v1: where the host brings the car; {@code null} for picking it up
 * @param claimChargesConsent claims v3: the renter agrees that this card may be charged for a damage claim they
 *                            accept or our team decides, if they leave it unpaid (required, like the big platforms'
 *                            terms at checkout)
 */
public record TripAuthorizationRequest(
        @NotNull UUID listingId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull UUID paymentMethodId,
        @Valid DeliveryPlaceDto delivery,
        @NotNull(message = "Agree to the damage claim terms to book")
        @AssertTrue(message = "Agree to the damage claim terms to book") Boolean claimChargesConsent
) {
}
