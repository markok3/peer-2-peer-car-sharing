package com.carsharing.payments.application.port;

import com.carsharing.payments.domain.model.DeliveryPlace;
import com.carsharing.payments.domain.model.ListingId;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.shared.domain.DateRange;
import java.util.Optional;

/**
 * Port owned by Payments: what a trip costs and whether this renter may book it now, answered by Booking (one hop,
 * read only; a REST call after a split). The amount to hold always comes from here, never from the browser.
 * Adapter: {@code BookingTripQuotes}.
 */
public interface ITripQuotes {

    /**
     * @param delivery where the host should deliver the car; {@code null} for picking it up
     * @return empty when Booking does not know the car
     */
    Optional<TripPriceQuote> quote(RenterId renterId, ListingId listingId, DateRange period, DeliveryPlace delivery);
}
