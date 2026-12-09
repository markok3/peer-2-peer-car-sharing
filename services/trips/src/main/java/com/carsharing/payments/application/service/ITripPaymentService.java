package com.carsharing.payments.application.service;

import com.carsharing.payments.application.dto.CancellationRefundResponse;
import com.carsharing.payments.application.dto.TripAuthorizationRequest;
import com.carsharing.payments.application.dto.TripAuthorizationResponse;
import com.carsharing.payments.application.dto.TripPaymentResponse;
import com.carsharing.shared.domain.Money;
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

    /**
     * The booking was cancelled: release the hold, or, once charged, pay back what the refund policy gives.
     *
     * @param party {@code RENTER} or {@code HOST}
     */
    void bookingCancelled(UUID authorizationId, String party, Instant cancelledAt);

    /**
     * The renter brought the car back on the early return day the host agreed to, and the host gives back
     * {@code refund} of the unused days: paid back to the renter's card once (idempotent), never more than is left.
     * Nothing happens for zero or a payment never charged.
     */
    void earlyReturnRefund(UUID authorizationId, Money refund, Instant endedAt);

    /** What the renter would get back if they cancelled their booking now. */
    CancellationRefundResponse cancellationRefund(UUID actor, UUID bookingId);

    /** A provider webhook said a refund changed: read it from the provider and apply it. Joins the caller's transaction. */
    void refreshRefundFromProvider(String refundReference);

    /**
     * A provider webhook said a dispute of a charge changed: read it from the provider and apply it to the payment
     * that was charged. Joins the caller's transaction.
     */
    void refreshDisputeFromProvider(String disputeReference);

    /** Payments with refunds still on their way, asked for before {@code before}. */
    List<UUID> withPendingRefunds(Instant before);

    /** Sends refunds a crash interrupted (same idempotency key) and re-reads the others from the provider. */
    void finishPendingRefunds(UUID authorizationId);

    /** A provider webhook said a hold changed: read it from the provider and apply it. Joins the caller's transaction. */
    void refreshFromProvider(String holdReference);

    /** Payments no booking used, started before {@code before}. */
    List<UUID> unlinkedSince(Instant before);

    /** Releases a hold no booking used (finishing first an authorization that a crash interrupted). */
    void releaseUnlinked(UUID authorizationId);
}
