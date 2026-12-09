package com.carsharing.booking.application.service;

import com.carsharing.booking.application.dto.AcceptEarlyReturnRequest;
import com.carsharing.booking.application.dto.BookingResponse;
import com.carsharing.booking.application.dto.DeclineEarlyReturnRequest;
import com.carsharing.booking.application.dto.RequestEarlyReturnRequest;
import com.carsharing.booking.application.dto.CancelBookingRequest;
import com.carsharing.booking.application.dto.CreateBookingRequest;
import com.carsharing.booking.application.dto.DeclineBookingRequest;
import com.carsharing.booking.application.enums.BookingRole;
import java.util.List;
import java.util.UUID;

/**
 * Use cases of the Booking module. Takes request records, returns response records; mapping to and from the
 * domain happens here (MapStruct), so controllers never see aggregates.
 * Orchestrates; the rules live in {@code CarCalendar} and {@code Booking}.
 * <p>
 * Two use cases change the car's calendar and a booking in one transaction: booking instantly, and the host
 * accepting a request. These are the deliberate exceptions to "one aggregate per transaction": the calendar guards
 * the no-overlap invariant and the booking's state follows from its result, so both must commit together.
 */
public interface IBookingService {

    /**
     * Books instantly or sends a request, as the car's host chose.
     *
     * @param firstName the renter's first name from the login, shown to the host
     */
    BookingResponse book(UUID actor, String firstName, CreateBookingRequest request);

    /** The host accepts a request: the calendar reserves the dates and the booking is confirmed. */
    BookingResponse accept(UUID actor, UUID id);

    BookingResponse decline(UUID actor, UUID id, DeclineBookingRequest request);

    /** The renter or the host cancels a confirmed booking before pick-up; the host must give a reason. */
    BookingResponse cancel(UUID actor, UUID id, CancelBookingRequest request);

    /** The renter picks up the car and starts the trip. */
    BookingResponse startTrip(UUID actor, UUID id);

    /** The renter returns the car and ends the trip. */
    BookingResponse complete(UUID actor, UUID id);

    /** The renter of a trip under way asks to return the car on an earlier day. */
    BookingResponse requestEarlyReturn(UUID actor, UUID id, RequestEarlyReturnRequest request);

    /** The renter withdraws their open request to return early. */
    BookingResponse withdrawEarlyReturn(UUID actor, UUID id);

    /**
     * The host accepts the early return, optionally giving back part of the unused days' price. Changes only the
     * booking; its event frees the days on the car's calendar and has Payments refund the renter.
     */
    BookingResponse acceptEarlyReturn(UUID actor, UUID id, AcceptEarlyReturnRequest request);

    /** The host keeps the booked return day. */
    BookingResponse declineEarlyReturn(UUID actor, UUID id, DeclineEarlyReturnRequest request);

    BookingResponse getBooking(UUID actor, UUID id);

    /**
     * The acting account's bookings, as renter or as host, optionally only in one status.
     */
    List<BookingResponse> bookingsOf(UUID actor, BookingRole role, String status);
}
