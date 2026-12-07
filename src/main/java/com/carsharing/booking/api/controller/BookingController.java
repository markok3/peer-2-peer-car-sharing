package com.carsharing.booking.api.controller;

import com.carsharing.booking.application.dto.BookingResponse;
import com.carsharing.booking.application.dto.CancelBookingRequest;
import com.carsharing.booking.application.enums.BookingRole;
import com.carsharing.booking.application.dto.CreateBookingRequest;
import com.carsharing.booking.application.dto.DeclineBookingRequest;
import com.carsharing.booking.application.service.IBookingService;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only: validates request records, passes them to the service, returns response records.
 * The acting account comes from the access token ({@code @CurrentAccount}). Spring Security lets only renters
 * book, start and end trips, hosts accept and decline requests; {@code Booking} decides whether this account may.
 */
@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final IBookingService bookingService;

    @PostMapping
    public ResponseEntity<BookingResponse> book(AuthenticatedUser renter,
                                                @Valid @RequestBody CreateBookingRequest request) {
        BookingResponse booking = bookingService.book(renter.id(), renter.firstName(), request);
        return ResponseEntity.created(URI.create("/api/v1/bookings/" + booking.id())).body(booking);
    }

    @GetMapping("/{bookingId}")
    public BookingResponse get(@CurrentAccount UUID actor, @PathVariable UUID bookingId) {
        return bookingService.getBooking(actor, bookingId);
    }

    @GetMapping("/mine")
    public List<BookingResponse> mine(@CurrentAccount UUID actor,
                                      @RequestParam(defaultValue = "RENTER") BookingRole role,
                                      @RequestParam(required = false) String status) {
        return bookingService.bookingsOf(actor, role, status);
    }

    /** The host accepts a request; overlapping requests for the car are then declined. */
    @PostMapping("/{bookingId}/acceptance")
    public BookingResponse accept(@CurrentAccount UUID actor, @PathVariable UUID bookingId) {
        return bookingService.accept(actor, bookingId);
    }

    @PostMapping("/{bookingId}/decline")
    public BookingResponse decline(@CurrentAccount UUID actor, @PathVariable UUID bookingId,
                                   @Valid @RequestBody(required = false) DeclineBookingRequest request) {
        return bookingService.decline(actor, bookingId,
                request == null ? new DeclineBookingRequest(null) : request);
    }

    /** The renter or the host cancels a confirmed booking before pick-up; the host sends a reason. */
    @PostMapping("/{bookingId}/cancellation")
    public BookingResponse cancel(@CurrentAccount UUID actor, @PathVariable UUID bookingId,
                                  @Valid @RequestBody(required = false) CancelBookingRequest request) {
        return bookingService.cancel(actor, bookingId,
                request == null ? new CancelBookingRequest(null, null) : request);
    }

    /** The renter starts the trip at pick-up. */
    @PostMapping("/{bookingId}/trip-start")
    public BookingResponse startTrip(@CurrentAccount UUID actor, @PathVariable UUID bookingId) {
        return bookingService.startTrip(actor, bookingId);
    }

    /** The renter ends the trip at return. */
    @PostMapping("/{bookingId}/completion")
    public BookingResponse complete(@CurrentAccount UUID actor, @PathVariable UUID bookingId) {
        return bookingService.complete(actor, bookingId);
    }
}
