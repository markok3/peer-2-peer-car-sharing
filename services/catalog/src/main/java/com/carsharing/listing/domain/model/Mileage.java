package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Money;

/**
 * How far renters may drive the car (extra mileage v1): unlimited, or a daily limit with a fee per kilometre over the
 * trip's allowance. Only carries the host's choice; {@link RentalTerms} keeps it and checks it.
 *
 * @param dailyLimit kilometres a day, {@code null} for unlimited
 * @param extraKmFee the fee per extra kilometre, {@code null} for unlimited
 */
public record Mileage(Integer dailyLimit, Money extraKmFee) {
}
