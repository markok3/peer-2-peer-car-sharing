package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.Airport;
import com.carsharing.listing.domain.enums.AirportHandover;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Handing the car over at an airport.
 *
 * @param airport      IATA code from {@code GET /api/v1/listings/airports}
 * @param fee          covers the airport's parking and the host's time; 0 for free
 * @param instructions where to meet, or where the car is parked and how to get the key; shown once booked
 */
public record AirportDeliveryDto(
        @NotNull Airport airport,
        @NotNull @Valid FeeDto fee,
        @NotNull AirportHandover handover,
        @Size(max = 500) String instructions
) {
}
