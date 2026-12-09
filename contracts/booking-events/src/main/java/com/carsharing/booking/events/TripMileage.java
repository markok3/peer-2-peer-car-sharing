package com.carsharing.booking.events;

import com.carsharing.shared.domain.Money;

/**
 * How far a completed trip went (extra mileage v1), part of {@link BookingCompleted}: the odometer at pick-up and
 * return, the kilometres driven, the trip's allowance and what driving over it costs the renter.
 *
 * @param includedKm  {@code null} for unlimited kilometres
 * @param extraKmFee  the fee per extra kilometre the renter booked with; {@code null} for unlimited kilometres
 * @param extraCharge what the renter owes for {@code extraKm}; {@code null} when nothing
 */
public record TripMileage(int pickUpOdometerKm, int returnOdometerKm, int drivenKm, Integer includedKm, int extraKm,
                          Money extraKmFee, Money extraCharge) {
}
