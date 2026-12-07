package com.carsharing.payments.application.service;

import com.carsharing.payments.application.dto.TripAuthorizationRequest;
import com.carsharing.payments.application.dto.TripAuthorizationResponse;
import com.carsharing.payments.application.dto.TripPaymentResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Paying for trips (payments plan v3, section 3.3): a hold on the renter's card before booking, charged when the
 * booking is confirmed, released when it is not. Money moves at the provider outside database transactions; every
 * provider call is idempotent per trip payment.
 */
public interface ITripPaymentService {

    /** Holds the quoted price of the trip on one of the renter's saved cards. */
    TripAuthorizationResponse authorize(UUID actor, TripAuthorizationRequest request);

    /** After 3-D Secure in the browser: reads the hold back from the provider. */
    TripAuthorizationResponse confirm(UUID actor, UUID authorizationId);

    /** The renter's payments for bookings, newest first. */
    List<TripPaymentResponse> listMine(UUID actor);

    /** Booking placed a booking with this payment. */
    void linkToBooking(UUID authorizationId, UUID bookingId);

    /** The booking is confirmed: charge the hold. */
    void capture(UUID authorizationId, UUID bookingId);

    /** The booking won't happen (or no booking used the hold): release it. */
    void release(UUID authorizationId, String reason);

    /** A provider webhook said a hold changed: read it from the provider and apply it. Joins the caller's transaction. */
    void refreshFromProvider(String holdReference);

    /** Payments no booking used, started before {@code before}. */
    List<UUID> unlinkedSince(Instant before);

    /** Releases a hold no booking used (finishing first an authorization that a crash interrupted). */
    void releaseUnlinked(UUID authorizationId);
}
