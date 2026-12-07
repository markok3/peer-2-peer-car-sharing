package com.carsharing.listing.events;

import com.carsharing.shared.domain.Money;
import java.util.List;

/**
 * Published language (delivery v1): how the host delivers a car. The address fields are {@code null} when the host
 * does not deliver to addresses; {@code airports} is empty when they hand over at no airport.
 *
 * @param radiusKm     how far from the car's pick-up spot the host delivers, straight line
 * @param baseFee      zero for free delivery
 * @param feePerKm     per started kilometre, {@code null} for none
 * @param freeFromDays address delivery is free for trips of this many days or more, {@code null} for never
 */
public record DeliveryOptions(Integer radiusKm, Money baseFee, Money feePerKm, Integer freeFromDays,
                              List<AirportDeliveryOption> airports) {
}
