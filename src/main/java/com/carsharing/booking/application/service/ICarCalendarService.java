package com.carsharing.booking.application.service;

import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.BookingTerms;
import com.carsharing.booking.domain.model.CarSummary;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.listing.ListingAvailability;
import com.carsharing.shared.domain.Money;
import java.util.List;

/**
 * Keeps each car's calendar in step with Listing and with cancelled bookings, and answers Listing's availability questions.
 * All operations are idempotent, because events can be delivered more than once.
 */
public interface ICarCalendarService extends ListingAvailability {

    void carListed(ListingId listingId, HostId hostId, Money dailyPrice, BookingTerms terms, CarSummary summary);

    void bookingTermsChanged(ListingId listingId, BookingTerms terms);

    void summaryChanged(ListingId listingId, CarSummary summary);

    void priceChanged(ListingId listingId, Money dailyPrice);

    void carDelisted(ListingId listingId);

    /**
     * A booking was cancelled: its dates on the car's calendar are free again.
     */
    void bookingCancelled(ListingId listingId, BookingId bookingId);
}
