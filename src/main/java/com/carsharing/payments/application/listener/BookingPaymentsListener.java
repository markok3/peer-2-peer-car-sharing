package com.carsharing.payments.application.listener;

import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.booking.events.BookingDeclined;
import com.carsharing.booking.events.BookingRequestExpired;
import com.carsharing.booking.events.BookingRequested;
import com.carsharing.booking.events.EarlyReturnAccepted;
import com.carsharing.payments.application.service.ITripPaymentService;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Booking's events move the renter's payment (plan v3, section 3.3): a request keeps the hold, a confirmed booking is
 * charged, a declined, expired or cancelled one is released, and a cancelled one that was charged is refunded by the
 * payment's refund policy; an early return the host accepted refunds what the host gave back. Bookings from
 * before payments have no payment and are skipped. A provider error is rethrown, so the event publication registry
 * retries; every step is idempotent.
 */
@Component
@RequiredArgsConstructor
public class BookingPaymentsListener {

    private final ITripPaymentService tripPayments;

    @ApplicationModuleListener
    void on(BookingRequested event) {
        if (hasPayment(event.paymentAuthorizationId())) {
            tripPayments.linkToBooking(event.paymentAuthorizationId(), event.bookingId());
        }
    }

    @ApplicationModuleListener
    void on(BookingConfirmed event) {
        if (hasPayment(event.paymentAuthorizationId())) {
            tripPayments.capture(event.paymentAuthorizationId(), event.bookingId());
        }
    }

    @ApplicationModuleListener
    void on(BookingDeclined event) {
        if (hasPayment(event.paymentAuthorizationId())) {
            tripPayments.release(event.paymentAuthorizationId(), "BOOKING_DECLINED");
        }
    }

    @ApplicationModuleListener
    void on(BookingRequestExpired event) {
        if (hasPayment(event.paymentAuthorizationId())) {
            tripPayments.release(event.paymentAuthorizationId(), "BOOKING_EXPIRED");
        }
    }

    @ApplicationModuleListener
    void on(BookingCancelled event) {
        if (hasPayment(event.paymentAuthorizationId())) {
            tripPayments.bookingCancelled(event.paymentAuthorizationId(), event.party(), event.occurredAt());
        }
    }

    /** The host gave back part of the unused days when accepting an early return: refunded to the renter's card. */
    @ApplicationModuleListener
    void on(EarlyReturnAccepted event) {
        if (hasPayment(event.paymentAuthorizationId()) && event.refund().isPositive()) {
            tripPayments.earlyReturnRefund(event.paymentAuthorizationId(), event.refund(), event.occurredAt());
        }
    }

    private static boolean hasPayment(UUID paymentAuthorizationId) {
        return Objects.nonNull(paymentAuthorizationId);
    }
}
