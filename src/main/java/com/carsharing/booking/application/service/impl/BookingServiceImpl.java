package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.config.BookingProperties;
import com.carsharing.booking.application.dto.BookingResponse;
import com.carsharing.booking.application.enums.BookingRole;
import com.carsharing.booking.application.dto.CreateBookingRequest;
import com.carsharing.booking.application.mapper.BookingDtoMapper;
import com.carsharing.booking.application.service.IBookingService;
import com.carsharing.booking.domain.exception.BookingNotFoundException;
import com.carsharing.booking.domain.exception.CarNotBookableException;
import com.carsharing.booking.domain.exception.RenterCannotBookException;
import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.CarCalendar;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.Renter;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.domain.repository.BookingRepository;
import com.carsharing.booking.domain.repository.CarCalendarRepository;
import com.carsharing.booking.domain.repository.RenterRepository;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Money;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of the Booking module. Takes request records, returns response records; mapping to and from the
 * domain happens here (MapStruct), so controllers never see aggregates.
 * Orchestrates; the rules live in {@link CarCalendar} and {@link Booking}.
 * <p>
 * Booking a car changes the car's calendar and creates the booking in one transaction. This is the one deliberate
 * exception to "one aggregate per transaction": the calendar guards the no-overlap invariant and the booking is a new
 * aggregate created from its result, so both must commit together.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class BookingServiceImpl implements IBookingService {

    private final CarCalendarRepository calendars;
    private final BookingRepository bookings;
    private final RenterRepository renters;
    private final BookingDtoMapper mapper;
    private final Clock clock;
    private final BookingProperties properties;

    @Override
    public BookingResponse book(UUID actor, CreateBookingRequest request) {
        RenterId renterId = mapper.toRenterId(actor);
        ListingId listingId = mapper.toListingId(request.listingId());
        DateRange period = mapper.toPeriod(request);
        Renter renter = renters.findById(renterId).orElseThrow(() -> new RenterCannotBookException(renterId));
        renter.ensureCanRent(period);
        CarCalendar calendar = calendars.findById(listingId)
                .orElseThrow(() -> new CarNotBookableException(listingId));

        BookingId bookingId = BookingId.newId();
        Money totalPrice = calendar.reserve(bookingId, period, clock.instant(), properties.zone());
        Booking booking = Booking.confirm(bookingId, listingId, renterId, calendar.getHostId(), period, totalPrice);

        calendars.save(calendar);
        return mapper.toResponse(bookings.save(booking));
    }

    @Override
    public BookingResponse cancel(UUID actor, UUID id) {
        BookingId bookingId = mapper.toBookingId(id);
        Booking booking = load(bookingId);
        booking.cancel(actor, today());
        calendars.findById(booking.getListingId()).ifPresent(calendar -> {
            calendar.release(bookingId);
            calendars.save(calendar);
        });
        return mapper.toResponse(bookings.save(booking));
    }

    @Override
    public BookingResponse complete(UUID actor, UUID id) {
        Booking booking = load(mapper.toBookingId(id));
        booking.complete(actor, today());
        return mapper.toResponse(bookings.save(booking));
    }

    @Transactional(readOnly = true)
    @Override
    public BookingResponse getBooking(UUID actor, UUID id) {
        Booking booking = load(mapper.toBookingId(id));
        booking.ensureVisibleTo(actor);
        return mapper.toResponse(booking);
    }

    /**
     * The acting account's bookings, as renter or as host.
     */
    @Transactional(readOnly = true)
    @Override
    public List<BookingResponse> bookingsOf(UUID actor, BookingRole role) {
        List<Booking> result = role == BookingRole.HOST
                ? bookings.findByHostId(mapper.toHostId(actor))
                : bookings.findByRenterId(mapper.toRenterId(actor));
        return mapper.toResponses(result);
    }

    private Booking load(BookingId id) {
        return bookings.findById(id).orElseThrow(() -> new BookingNotFoundException(id));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(properties.zone()));
    }
}
