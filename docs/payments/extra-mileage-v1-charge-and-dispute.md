# Extra mileage v1: charge kilometres over the allowance, and let the renter dispute it

Status: built (backend, web app, staff console), December 2026. First iteration; later ones go in new `-v2-...` files.

## Why

Hosts could set a daily kilometre limit (`RentalTerms.dailyMileageLimit`), and the web app showed it times the trip's
days, but nothing enforced it: Booking left mileage out of its terms, the odometer was only recorded at check-in and
check-out, and no module charged for kilometres over it. Turo and Getaround charge a per-km fee for distance over the
allowance after the trip, from the odometer readings, and let the guest dispute it. This is the same.

## The flow

1. **Listing (catalog service).** Next to the daily limit the host sets a fee per extra km (`RentalTerms.extraKmFee`,
   0.05 to 5.00 in the car's currency, limit up to 2,000 km a day). No limit means unlimited kilometres and no fee; a
   limit always has a fee (`listings_extra_km_fee_with_limit`). Set in the wizard's availability step
   (`SetAvailabilityRequest.mileage`) or on the car's own page (`PUT /api/v1/listings/{id}/mileage`, web app
   `/host/vehicles/{id}/mileage`). Cars that had a limit got 0.25 a km (`listing/V4`). `CarListed` carries the limit and
   fee; an active car's change raises `ListingMileageChanged`.
2. **Booking (trips).** `CarCalendar.mileageTerms` keeps the car's copy (from those two events); `Booking.place` copies
   it as `MileageTerms` (snapshot: a later change never touches a booked trip). At completion `Booking.complete` asks
   Inspections' port for the odometer (`TripInspections.odometerOf`: the dashboard readings of the completed check-in
   and check-out, empty when either is missing or return < pick-up) and works out `MileageUsage`: driven km, included
   km (km a day × the trip's days, after an early return), extra km and the charge. `BookingCompleted` carries it as
   `TripMileage`. `BookingResponse.mileage` shows both sides the allowance and the readings.
3. **Payments (trips).** `MileageCharge` (one per booking, id = booking id, `payments.mileage_charges`) opens on
   `BookingCompleted` when there are extra km. When the renter booked under checkout terms v3
   (`ClaimCollectionPolicy.MILEAGE_TERMS_VERSION`, the checkout sentence now names the extra km) the card they booked
   with is charged off-session at once (Stripe, `transfer_group` `mileage_<booking>`); otherwise, or when the bank
   refuses or there is no card, it is `DUE` and the renter pays on the trip page (3-D Secure when asked). Events on
   `carsharing.payments.mileage-charges`: `MileageChargeOpened`, `Paid`, `Failed`, `Disputed`, `MileageDisputeDecided`,
   `MileageChargeRefunded`, `MileageChargeRefundFailed`.
4. **Dispute.** The renter may dispute once, within 14 days of the trip ending (`app.payments.mileage.dispute-window`),
   paid or not. Support opens an internal PAYMENTS case with the readings and the renter's words; staff compare the
   dashboard photos on the trip's page in the staff console and decide what the renter owes (0 to the whole charge)
   with a note both sides read. Paid too much: the difference goes back to the card at once (refund, retried by the
   pending refunds job, a failure opens another case). Unpaid and nothing owed: `WAIVED`. Unpaid and reduced: the
   renter pays the reduced amount.
5. **Balances (trips).** A paid charge is the host's earning like the trip (`EarningKind.MILEAGE`, the same platform
   fee, ledger `MILEAGE_CHARGED`), released after the usual window but never while a dispute is open
   (`HostEarning.heldForReview`). A dispute refund is taken back like a trip refund (`MILEAGE_REFUNDED`).
6. **Notifications.** Renter: amount due, receipt (automatic or paid), refused automatic charge, decision. Host: paid,
   disputed, decision.

## API

| Who | Call |
|---|---|
| Host | `PUT /api/v1/listings/{id}/mileage` `{dailyMileageLimit, extraKmFee}` |
| Renter, host | `GET /api/v1/payments/mileage-charges` (mine), `GET /api/v1/payments/mileage-charges/{bookingId}` (204 when none) |
| Renter | `POST /api/v1/payments/me/mileage-charges/{bookingId}/payment`, `/confirmation`, `/dispute` |
| Staff | `GET /api/v1/admin/mileage-charges` (open disputes), `GET /{bookingId}`, `POST /{bookingId}/decision` `{owedAmount, note, caseId}` |

## Known limits

- Booking learns a car's limit and fee only from `CarListed` and `ListingMileageChanged`, so cars listed before this
  change count as unlimited for new bookings until the host saves their kilometres once (the car's Kilometres page;
  saving an active car always sends `ListingMileageChanged`, even with the same values).
- Bookings made before v1 have no snapshot and are never charged.
- Without both odometer readings nothing is charged; the host can still open a support case.
