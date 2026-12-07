package com.carsharing.listing.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * {@code PUT /api/v1/listings/{id}/delivery}: how the host delivers the car, replacing what was set before.
 *
 * @param address  delivery to the renter's address; {@code null} for none
 * @param airports airport handovers; empty or {@code null} for none
 */
public record ChangeDeliveryRequest(
        @Valid DeliveryOfferDto address,
        @Size(max = 10) List<@Valid AirportDeliveryDto> airports
) {
}
