# Car removal v1: trips under way and upcoming trips

Status: built (2026-12-10). Before this, a host's Delist and our team's Remove only closed the car's calendar: a trip
under way carried on, upcoming confirmed trips stayed confirmed (someone had to cancel them one by one) and open
requests expired.

## What changes

| Situation | Host delists the car | Our team removes the car |
|---|---|---|
| A renter has the car on a trip (`IN_PROGRESS`) | Refused (422): "This car is out on a trip right now..." | Refused (422), same reason |
| Upcoming confirmed trips (`CONFIRMED`, not started) | Cancelled as the host's cancellations, reason `CAR_DELISTED`; count in the host's reliability | Cancelled by our team, reason `LISTING_REMOVED`; count against neither side |
| Money | Renter gets everything back (host cancellation, `RefundPolicy`) | Renter gets everything back (`CancellingSide.SUPPORT`) |
| Open requests | Expire as before (the closed calendar can't accept them) | Same |
| Emails, chat | Existing `BOOKING_CANCELLED_BY_HOST_RENTER` / `BOOKING_CANCELLED_BY_SUPPORT_*`, Messaging's notice | Same |

A car delisted because its host's account ended (suspended, terminated, closed) is neither blocked nor does it cancel
anything here: the account's own events decide (a termination already cancels the account's trips; a suspension
cancels nothing).

## How (split-ready)

- **The on-trip check is a query, owned by the caller.** Listing defines the port `listing.TripsUnderWay`
  (`carIsOnTrip(listingId)`) in its root package; Booking answers it on
  `GET /internal/v1/trips-under-way/{listingId}` (`InternalTripsUnderWayController`, from its own bookings, one hop).
  Listing is upstream of Booking, so it must not listen to Booking's events (that would be a module cycle,
  context map decisions v1); a port it owns is the allowed way back.
- In the catalog service the port is `HttpTripsUnderWay`: its own HTTP client group `booking-trips` (500 ms), one
  retry and its own circuit breaker `booking-trips`, so the search's 300 ms group and breaker are untouched. No answer
  means 503: a car is never taken off on a guess.
- **The rule lives in the aggregate.** The application services ask the port and pass the answer in:
  `Listing.delist(carOnTrip)` and `Listing.removeByStaff(..., carOnTrip)` refuse when it is true.
  `delistBecauseHostLeft` does not ask.
- **Cancellations travel as events.** `ListingDelisted` grows a `cause` (`HOST`, `STAFF`, `HOST_ACCOUNT_ENDED`; older
  events have none and only close the calendar). Booking's `RemovedCarsListener` cancels the car's confirmed trips on
  `ListingDelisted` with cause `HOST` (`Booking.cancelBecauseCarDelisted`) and on `ListingRemoved`
  (`Booking.cancelBecauseCarRemoved`, the removing staff member as actor), one booking per `REQUIRES_NEW` transaction
  (`IRemovedCarService`), idempotent. Payments, Notifications and Messaging react to `BookingCancelled` as they
  already do.
- `CancellationReason.CAR_DELISTED` is set only by Booking; `pickableByRenterOrHost()` keeps it (and the staff-only
  reasons) out of the host's and renter's own cancellations.

## Front ends

- Host portal, My cars: a "Delist" action on listed and paused cars (`DelistCarDialog`, `AlertDialog`) saying what
  happens to upcoming trips; the 422 while the car is on a trip shows inside the dialog. The trip page names the new
  reason ("The host took the car off the platform").
- Staff console: the Remove dialog says upcoming trips are cancelled with a full refund and that a car on a trip
  can't be removed; the backend's 422 shows in the dialog.

## Left as it is

- A trip that starts in the moment between the check and the delisting goes on (the cancellation listener only
  touches confirmed trips); the window is a fraction of a second.
- Open requests still expire rather than being declined at once.
