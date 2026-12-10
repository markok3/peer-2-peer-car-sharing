package com.carsharing.booking.application.listener;

import com.carsharing.booking.application.service.ICarCalendarService;
import com.carsharing.booking.domain.enums.BookingMode;
import com.carsharing.booking.domain.model.BookingTerms;
import com.carsharing.booking.domain.model.CarSummary;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.MileageTerms;
import com.carsharing.booking.domain.model.AirportTerms;
import com.carsharing.booking.domain.model.DeliveryTerms;
import com.carsharing.listing.events.CarListed;
import com.carsharing.listing.events.DeliveryOptions;
import com.carsharing.listing.events.ListingDeliveryChanged;
import com.carsharing.listing.events.ListingMileageChanged;
import com.carsharing.listing.events.ListingSecurityDepositChanged;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import com.carsharing.listing.events.ListingBookingTermsChanged;
import com.carsharing.listing.events.ListingDelisted;
import com.carsharing.listing.events.ListingPaused;
import com.carsharing.listing.events.ListingPriceChanged;
import com.carsharing.listing.events.ListingSummaryChanged;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Listing events: opens, reprices and closes car calendars, and keeps Booking's copy of the host's booking
 * terms and of the car's summary. A paused listing closes its calendar like a delisted one (no new bookings, existing
 * ones stay); resuming it publishes {@code CarListed}, which reopens it. What a delisted or removed car's upcoming
 * trips become is {@link RemovedCarsListener}'s (car removal v1).
 */
@Component
@RequiredArgsConstructor
public class ListingEventsListener {

    private final ICarCalendarService calendarService;

    @ApplicationModuleListener
    void on(CarListed event) {
        calendarService.carListed(new ListingId(event.listingId()), new HostId(event.hostId()), event.dailyPrice(),
                terms(event.bookingMode(), event.advanceNoticeHours(), event.minTripDays(), event.maxTripDays()),
                new CarSummary(event.carName(), event.thumbnailUrl(), event.city(), event.pickupAddress(),
                        event.pickupLatitude(), event.pickupLongitude(), event.pickupInstructions()));
        deliveryChanged(event.listingId(), event.delivery());
        calendarService.securityDepositChanged(new ListingId(event.listingId()), event.securityDeposit());
        calendarService.mileageChanged(new ListingId(event.listingId()),
                MileageTerms.ofOrUnlimited(event.dailyMileageLimit(), event.extraKmFee()));
    }

    /** Extra mileage v1: new bookings take the car's new kilometres a day and fee per extra km. */
    @ApplicationModuleListener
    void on(ListingMileageChanged event) {
        calendarService.mileageChanged(new ListingId(event.listingId()),
                MileageTerms.ofOrUnlimited(event.dailyMileageLimit(), event.extraKmFee()));
    }

    @ApplicationModuleListener
    void on(ListingSecurityDepositChanged event) {
        calendarService.securityDepositChanged(new ListingId(event.listingId()), event.securityDeposit());
    }

    @ApplicationModuleListener
    void on(ListingDeliveryChanged event) {
        deliveryChanged(event.listingId(), event.delivery());
    }

    /** Events from before delivery v1, and cars not delivered, carry no options: no delivery. */
    private void deliveryChanged(UUID listingId, DeliveryOptions options) {
        DeliveryTerms address = Objects.isNull(options) || Objects.isNull(options.radiusKm()) ? null
                : new DeliveryTerms(options.radiusKm(), options.baseFee(), options.feePerKm(), options.freeFromDays());
        List<AirportTerms> airports = Objects.isNull(options) || Objects.isNull(options.airports()) ? List.of()
                : options.airports().stream()
                        .map(airport -> AirportTerms.of(airport.code(), airport.name(), airport.latitude(),
                                airport.longitude(), airport.fee(), airport.handover(), airport.instructions()))
                        .toList();
        calendarService.deliveryChanged(new ListingId(listingId), address, airports);
    }

    @ApplicationModuleListener
    void on(ListingPriceChanged event) {
        calendarService.priceChanged(new ListingId(event.listingId()), event.dailyPrice());
    }

    @ApplicationModuleListener
    void on(ListingBookingTermsChanged event) {
        calendarService.bookingTermsChanged(new ListingId(event.listingId()),
                terms(event.bookingMode(), event.advanceNoticeHours(), event.minTripDays(), event.maxTripDays()));
    }

    @ApplicationModuleListener
    void on(ListingSummaryChanged event) {
        calendarService.summaryChanged(new ListingId(event.listingId()),
                new CarSummary(event.carName(), event.thumbnailUrl(), event.city(), event.pickupAddress(),
                        event.pickupLatitude(), event.pickupLongitude(), event.pickupInstructions()));
    }

    @ApplicationModuleListener
    void on(ListingDelisted event) {
        calendarService.carDelisted(new ListingId(event.listingId()));
    }

    @ApplicationModuleListener
    void on(ListingPaused event) {
        calendarService.carDelisted(new ListingId(event.listingId()));
    }

    /**
     * Events published before booking plan v5 carry no terms (their fields are null or 0): the standard terms apply.
     */
    private static BookingTerms terms(String bookingMode, long advanceNoticeHours, int minTripDays, int maxTripDays) {
        if (bookingMode == null || minTripDays < 1) {
            return BookingTerms.standard();
        }
        return new BookingTerms(BookingMode.valueOf(bookingMode), advanceNoticeHours, minTripDays, maxTripDays);
    }
}
