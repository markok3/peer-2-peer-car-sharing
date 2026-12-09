package com.carsharing.payments.application.port;

import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.HostId;
import com.carsharing.payments.domain.model.ListingId;
import com.carsharing.shared.domain.DateRange;

/**
 * Booking's quote, in Payments' words.
 *
 * @param price             the total to pay: the trip's days plus the delivery fee
 * @param deliveryFee       the delivery fee (delivery v1); {@code null} without delivery
 * @param notBookableReason why the renter can't book it now (for the renter); {@code null} when bookable
 * @param carName           may be {@code null}
 */
public record TripPriceQuote(ListingId listingId, HostId hostId, DateRange period, Amount price, Amount deliveryFee, boolean bookable,
                             String notBookableReason, String carName) {
}
