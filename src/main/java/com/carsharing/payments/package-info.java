/**
 * Payments: the renter's side of money. Saved cards ({@code PaymentProfile}), holds and charges for trips
 * ({@code TripPayment}) and refunds. The payment provider (Stripe in test mode, or the fake gateway for local
 * development) is hidden behind the in-house port {@code application.port.IPaymentGateway}; no provider type, id or
 * name leaves {@code infrastructure.gateway.<provider>}.
 * <p>
 * Plan: {@code docs/payments/payments-v3-plan-stripe-checked.md}. What the platform owes hosts is not here but in its
 * own bounded context, {@code balances}, which learns everything from this module's events.
 * <p>
 * Downstream of Booking: asks Booking's open host service {@link com.carsharing.booking.TripQuotes} for a trip's
 * price (through its own port {@code ITripQuotes}), implements Booking's port
 * {@link com.carsharing.booking.PaymentAuthorizations}, and charges or releases holds on Booking's events.
 */
@ApplicationModule(displayName = "Payments",
        allowedDependencies = {"shared", "booking", "booking :: events", "claims", "claims :: events"})
package com.carsharing.payments;

import org.springframework.modulith.ApplicationModule;
