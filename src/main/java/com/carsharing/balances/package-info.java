/**
 * Balances: the host's side of money (payments plan v3, section 4). What the platform owes each host, what it keeps
 * as its fee, and (slice 5) what it sent. A double-entry, append-only ledger ({@code JournalEntry}) is the source of
 * truth; {@code HostBalance} is its per-host running total and {@code HostEarning} the host's share of one trip
 * (gross − platform fee), pending until 3 days after the trip.
 * <p>
 * Learns everything from events: Payments ({@code TripPaymentCaptured}, {@code TripPaymentRefunded}) and Booking
 * ({@code BookingCompleted}, {@code BookingCancelled}). Payments never depends on Balances.
 */
@ApplicationModule(
        displayName = "Balances",
        allowedDependencies = {"shared", "payments :: events", "booking :: events"}
)
package com.carsharing.balances;

import org.springframework.modulith.ApplicationModule;
