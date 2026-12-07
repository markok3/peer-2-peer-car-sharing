package com.carsharing.payments.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The renter wants to pay for this car on these dates with this saved card. No amount: the price comes from Booking.
 *
 * @param endDate  the return day
 * @param delivery delivery v1: where the host brings the car; {@code null} for picking it up
 */
public record TripAuthorizationRequest(
        @NotNull UUID listingId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull UUID paymentMethodId,
        @Valid DeliveryPlaceDto delivery
) {
}
