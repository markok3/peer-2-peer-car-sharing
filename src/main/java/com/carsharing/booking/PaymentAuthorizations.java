package com.carsharing.booking;

import java.util.Optional;
import java.util.UUID;

/**
 * Port owned by Booking, implemented by Payments (dependency inversion: Booking never depends on Payments): the
 * payment hold a renter wants to book with. Booking places a booking only with a hold that is authorized, the
 * renter's own, for this car and these dates, and covers the price ({@code Booking.placeInstant/placeRequest}).
 * Query only. After a split this becomes a REST call to the Payments service.
 */
public interface PaymentAuthorizations {

    /** @return empty when there is no such hold */
    Optional<PaymentAuthorization> authorizationOf(UUID authorizationId);
}
