package com.carsharing.booking.application.service;

import com.carsharing.booking.application.dto.BookingResponse;
import com.carsharing.booking.application.enums.BookingRole;
import com.carsharing.booking.application.dto.CreateBookingRequest;
import java.util.List;
import java.util.UUID;

/**
 * Use cases of the Booking module. Takes request records, returns response records; mapping to and from the
 * domain happens here (MapStruct), so controllers never see aggregates.
 * Orchestrates; the rules live in {@code CarCalendar} and {@code Booking}.
 * <p>
 * Booking a car changes the car's calendar and creates the booking in one transaction. This is the one deliberate
 * exception to "one aggregate per transaction": the calendar guards the no-overlap invariant and the booking is a new
 * aggregate created from its result, so both must commit together.
 */
public interface IBookingService {

    /**
     * @param firstName the renter's first name from the login, shown to the host
     */
    BookingResponse book(UUID actor, String firstName, CreateBookingRequest request);

    BookingResponse cancel(UUID actor, UUID id);

    BookingResponse complete(UUID actor, UUID id);

    BookingResponse getBooking(UUID actor, UUID id);

    /**
     * The acting account's bookings, as renter or as host.
     */
    List<BookingResponse> bookingsOf(UUID actor, BookingRole role);
}
