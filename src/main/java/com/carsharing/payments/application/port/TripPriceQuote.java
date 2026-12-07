package com.carsharing.payments.application.port;

import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.HostId;
import com.carsharing.payments.domain.model.ListingId;
import com.carsharing.shared.domain.DateRange;

/**
 * Booking's quote, in Payments' words.
 *
 * @param price             the trip's total price
 * @param notBookableReason why the renter can't book it now (for the renter); {@code null} when bookable
 * @param carName           may be {@code null}
 */
public record TripPriceQuote(ListingId listingId, HostId hostId, DateRange period, Amount price, boolean bookable,
                             String notBookableReason, String carName) {
}
