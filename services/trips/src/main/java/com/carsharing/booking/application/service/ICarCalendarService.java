package com.carsharing.booking.application.service;

import com.carsharing.booking.domain.model.AirportTerms;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.DeliveryTerms;
import com.carsharing.booking.domain.model.BookingTerms;
import com.carsharing.booking.domain.model.CarSummary;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.MileageTerms;
import com.carsharing.shared.domain.Money;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps each car's calendar in step with Listing and with cancelled or shortened bookings, and answers the catalog's availability questions
 * (over {@code /internal/v1/car-availability} since migration step 9).
 * All operations are idempotent, because events can be delivered more than once.
 */
public interface ICarCalendarService {

    /**
     * The cars among {@code listingIds} that can't be booked for these dates (reserved, blocked, closed or unknown).
     * Answered from Booking's own calendars only (one hop).
     */
    Set<UUID> unavailableListingIds(Collection<UUID> listingIds, LocalDate startDate, LocalDate endDate);

    void carListed(ListingId listingId, HostId hostId, Money dailyPrice, BookingTerms terms, CarSummary summary);

    void bookingTermsChanged(ListingId listingId, BookingTerms terms);

    /** Delivery v1: the host changed how they deliver the car. */
    void deliveryChanged(ListingId listingId, DeliveryTerms addressDelivery, List<AirportTerms> airports);

    /** Security deposit v1: the host changed what renters leave on their card ({@code null} for none). */
    void securityDepositChanged(ListingId listingId, Money deposit);

    /** Extra mileage v1: the car's kilometres a day and fee per extra km; {@code null} terms for unlimited. */
    void mileageChanged(ListingId listingId, MileageTerms terms);

    void summaryChanged(ListingId listingId, CarSummary summary);

    void priceChanged(ListingId listingId, Money dailyPrice);

    void carDelisted(ListingId listingId);

    /**
     * A booking was cancelled: its dates on the car's calendar are free again.
     */
    void bookingCancelled(ListingId listingId, BookingId bookingId);

    /**
     * A trip ends early: its reservation now ends on {@code returnDate}, the days after it are free again.
     */
    void tripShortened(ListingId listingId, BookingId bookingId, LocalDate returnDate);
}
