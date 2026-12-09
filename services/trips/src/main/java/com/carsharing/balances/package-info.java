/**
 * Balances: the host's side of money (payments plan v3, section 4). What the platform owes each host, what it keeps
 * as its fee, and (slice 5) what it sent. A double-entry, append-only ledger ({@code JournalEntry}) is the source of
 * truth; {@code HostBalance} is its per-host running total and {@code HostEarning} the host's share of one trip
 * (gross − platform fee), pending until 3 days after the trip.
 * <p>
 * Learns everything from events: Payments ({@code TripPaymentCaptured}, {@code TripPaymentRefunded}) and Booking
 * ({@code BookingCompleted}, {@code BookingCancelled}). Payments never depends on Balances.
 * <p>
 * Slice 5: hosts' payout accounts ({@code PayoutAccount}, opened at the provider, embedded onboarding) and payouts
 * ({@code Payout}, one transfer per released earning). Keeps each host's email from Hosts' events ({@code PayoutHost},
 * context map decisions v1: Hosts is upstream, Balances never asks it) and answers Hosts' port
 * {@code hosts.PayoutReadiness} over {@code /internal/v1/payout-readiness} (migration step 10).
 */
@ApplicationModule(
        displayName = "Balances",
        allowedDependencies = {"shared", "payments :: events", "booking :: events", "hosts :: events"}
)
package com.carsharing.balances;

import org.springframework.modulith.ApplicationModule;
