package com.carsharing.booking.application.dto;

import java.math.BigDecimal;

/**
 * Extra mileage v1: how far the trip may go and, once it ended, how far it went, as both sides see it. Amounts are in
 * the booking's currency. {@code null} on a booking for a car with unlimited kilometres that has not ended yet.
 *
 * @param dailyLimitKm        kilometres included per trip day; {@code null} for unlimited
 * @param includedKm          kilometres the trip includes (daily limit × days); {@code null} for unlimited
 * @param extraKmFeeAmount    the fee per extra kilometre; {@code null} for unlimited
 * @param pickUpOdometerKm    the odometer at the check-in; {@code null} until the trip ended
 * @param returnOdometerKm    the odometer at the check-out; {@code null} until the trip ended
 * @param drivenKm            kilometres driven; {@code null} until the trip ended
 * @param extraKm             kilometres over the allowance; {@code null} until the trip ended
 * @param extraChargeAmount   what the extra kilometres cost (Payments charges it); {@code null} when nothing
 */
public record MileageResponse(
        Integer dailyLimitKm,
        Integer includedKm,
        BigDecimal extraKmFeeAmount,
        Integer pickUpOdometerKm,
        Integer returnOdometerKm,
        Integer drivenKm,
        Integer extraKm,
        BigDecimal extraChargeAmount
) {
}
