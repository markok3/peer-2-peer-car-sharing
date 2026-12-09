package com.carsharing.booking;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Open host service of Booking: what a trip would cost and whether this renter may book it now, before any booking
 * exists. Payments asks it before it places a hold on the renter's card, so the amount always comes from Booking and
 * never from the browser. Read-only, answered from Booking's own data (the car's calendar and the local renter copy).
 * In-process today; a REST endpoint when Booking becomes its own service.
 */
public interface TripQuotes {

    /**
     * @param renterId the renter who wants to book
     * @param endDate  the return day
     * @param delivery where the host should deliver the car; {@code null} for picking it up at its spot
     * @return empty when Booking does not know the car
     */
    Optional<TripQuote> quote(UUID renterId, UUID listingId, LocalDate startDate, LocalDate endDate,
                              TripDelivery delivery);
}
