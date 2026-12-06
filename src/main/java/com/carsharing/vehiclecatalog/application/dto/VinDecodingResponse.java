package com.carsharing.vehiclecatalog.application.dto;

/**
 * What the catalog could read from a VIN, to prefill the "Your car" step. Every field except {@code vin} may be
 * {@code null}; the host checks and completes it.
 *
 * @param year             only when it is a model year the catalog offers
 * @param yearOutOfRange   the VIN's model year is older than the cars that can be listed
 * @param source           {@code VPIC}, {@code WMI} (make only) or {@code NONE}
 */
public record VinDecodingResponse(
        String vin,
        String make,
        String model,
        Integer year,
        boolean yearOutOfRange,
        String bodyClass,
        String fuelType,
        String transmission,
        Integer doors,
        Integer seats,
        String source
) {
}
