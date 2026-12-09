package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.service.ICarCalendarService;
import com.carsharing.booking.domain.model.AirportTerms;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.DeliveryTerms;
import com.carsharing.booking.domain.model.BookingTerms;
import com.carsharing.booking.domain.model.CarCalendar;
import com.carsharing.booking.domain.model.CarSummary;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.MileageTerms;
import com.carsharing.booking.domain.repository.CarCalendarRepository;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Money;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps each car's calendar in step with Listing and with cancelled or shortened bookings, and answers Listing's availability questions.
 * All operations are idempotent, because events can be delivered more than once.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class CarCalendarServiceImpl implements ICarCalendarService {

    private final CarCalendarRepository calendars;

    @Override
    public void carListed(ListingId listingId, HostId hostId, Money dailyPrice, BookingTerms terms,
                          CarSummary summary) {
        CarCalendar calendar = calendars.findById(listingId)
                .map(existing -> {
                    existing.reopen(hostId, dailyPrice, terms, summary);
                    return existing;
                })
                .orElseGet(() -> CarCalendar.open(listingId, hostId, dailyPrice, terms, summary));
        calendars.save(calendar);
    }

    @Override
    public void bookingTermsChanged(ListingId listingId, BookingTerms terms) {
        calendars.findById(listingId).ifPresent(calendar -> {
            calendar.changeBookingTerms(terms);
            calendars.save(calendar);
        });
    }

    @Override
    public void deliveryChanged(ListingId listingId, DeliveryTerms addressDelivery, List<AirportTerms> airports) {
        calendars.findById(listingId).ifPresent(calendar -> {
            calendar.changeDelivery(addressDelivery, airports);
            calendars.save(calendar);
        });
    }

    @Override
    public void securityDepositChanged(ListingId listingId, Money deposit) {
        calendars.findById(listingId).ifPresent(calendar -> {
            calendar.changeSecurityDeposit(deposit);
            calendars.save(calendar);
        });
    }

    @Override
    public void mileageChanged(ListingId listingId, MileageTerms terms) {
        calendars.findById(listingId).ifPresent(calendar -> {
            calendar.changeMileageTerms(terms);
            calendars.save(calendar);
        });
    }

    @Override
    public void summaryChanged(ListingId listingId, CarSummary summary) {
        calendars.findById(listingId).ifPresent(calendar -> {
            calendar.changeSummary(summary);
            calendars.save(calendar);
        });
    }

    @Override
    public void priceChanged(ListingId listingId, Money dailyPrice) {
        calendars.findById(listingId).ifPresent(calendar -> {
            calendar.changeDailyPrice(dailyPrice);
            calendars.save(calendar);
        });
    }

    @Override
    public void carDelisted(ListingId listingId) {
        calendars.findById(listingId).ifPresent(calendar -> {
            calendar.close();
            calendars.save(calendar);
        });
    }

    @Override
    public void bookingCancelled(ListingId listingId, BookingId bookingId) {
        calendars.findById(listingId).ifPresent(calendar -> {
            calendar.release(bookingId);
            calendars.save(calendar);
        });
    }

    @Override
    public void tripShortened(ListingId listingId, BookingId bookingId, LocalDate returnDate) {
        calendars.findById(listingId).ifPresent(calendar -> {
            calendar.shortenReservation(bookingId, returnDate);
            calendars.save(calendar);
        });
    }

    /**
     * A listing without a calendar (not yet listed, or its event not processed yet) counts as unavailable.
     */
    @Override
    @Transactional(readOnly = true)
    public Set<UUID> unavailableListingIds(Collection<UUID> listingIds, LocalDate startDate, LocalDate endDate) {
        DateRange period = DateRange.of(startDate, endDate);
        Set<UUID> unavailable = new HashSet<>(listingIds);
        List<ListingId> ids = listingIds.stream().map(ListingId::new).toList();
        calendars.findAllById(ids).stream()
                .filter(calendar -> calendar.isAvailable(period))
                .forEach(calendar -> unavailable.remove(calendar.getListingId().value()));
        return unavailable;
    }
}
