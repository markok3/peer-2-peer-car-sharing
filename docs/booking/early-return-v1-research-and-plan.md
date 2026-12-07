# Ending a trip early, v1: research and plan

A renter who no longer needs the car asks to bring it back before the return day. The host accepts or declines. Once
accepted, the trip's return day moves to the new day, the renter checks out and ends the trip as usual, the freed days
open on the car's calendar, and reviews open as soon as the trip ends. Unused days are not refunded automatically; the
host may give some money back when accepting.

First iteration. Later changes go into new files (`early-return-v2-...`); this one stays as it is.

---

## 1. Research

### 1.1 Turo (the closest model)

From Turo's help centre ("Shortening or ending a trip early", "Requests to extend or shorten a trip",
"Non-refundable trips", all updated in 2026):

- **A trip change request, not a message.** Ending more than three hours early needs a request through the Turo
  system (guest app: *Trips → Manage trip → Change trip → Dates and location*). Less than three hours early can be
  agreed in Turo messaging, but then nothing is refunded. An agreement outside the system is "not valid".
- **The host accepts or declines.** The host has 12 hours to answer. If the host declines or doesn't answer in time,
  the guest returns the car at the original time.
- **Returning without approval keeps the guest responsible.** The guest stays responsible for damage until the
  original end, and for tickets and towing up to 24 hours after it.
- **Refund of unused time only through an approved request.** When the change produces a refund, unused time is
  refunded; non-refundable trips get nothing back, and the host's earnings are unchanged then. A lost length discount
  is recalculated and charged as a balance due.
- **Distance limits follow the new length** (daily, weekly or monthly limit).

### 1.2 Getaround, Zipcar and other car sharing

- **Zipcar:** unused time is not refunded.
- **Communauto:** ending early still charges the reserved time, up to the first 24 hours.
- **Peer-to-peer RV rentals (RVshare-style):** owners are not obliged to refund an early return; it is the owner's
  call.
- **Getaround:** its help centre covers changing and ending trips, but its refund rule could not be confirmed from
  public pages. Treat it as unknown.

### 1.3 Airbnb (the same problem for stays)

- A guest who leaves early sends an **alteration request**; the host may decline it. Hosts in the community forum
  decline alterations that act as a late cancellation of nights they can no longer sell.
- Beyond the cancellation policy the guest is **not entitled** to a refund for unused nights; a refund is the host's
  choice (some only refund if the freed nights are rebooked).
- Exception: when the listing was not as described, Airbnb's reservation-issue policy refunds and reduces the host's
  payout.

### 1.4 UI patterns seen

- The renter starts from the trip page ("Manage trip" / "Change trip"), picks the new return day, sees the effect on
  the price *before* sending, and adds a note to the host.
- The host sees the request on the trip with a clear accept / decline, and the guest sees "waiting for the host".
- Both are told by email, and the chat shows the change.

---

## 2. Decisions

| Question | Decision | Why |
|---|---|---|
| Who asks, who decides | The renter asks, the host accepts or declines | Turo and Airbnb; the host loses booked days and decides |
| Granularity | Whole days, like the rest of Booking: the new return day is between tomorrow-of-pick-up and the day before the booked return day, and not in the past | `DateRange` is `[pick-up, return)`, a trip lasts at least one day |
| Refund of unused days | **None by default.** When accepting, the host may refund an amount up to the price of the days given back (daily price × days) | Turo's no-system-refund default, Zipcar, Airbnb's "host's choice"; Marko approved this |
| How the trip ends | Once accepted, the return day becomes the new day. The renter does the existing check-out inspection and ends the trip, as on any return day | One way to end a trip; the check-out inspection, the host's email and `BookingCompleted` stay the same |
| No answer from the host | The request stays open while the trip runs; the host can still accept late (the car may already be back). When the trip ends on the booked return day, an open request is closed as `LAPSED` | No extra job; a late "yes" is still useful because it frees days and can refund |
| One request at a time | Yes. The renter can withdraw an open request and send another; after a decline they may ask again | Simple, no competing answers |
| History | The booking keeps the latest request (`EarlyReturn`); Envers keeps every earlier one (`bookings_aud`) | No hard deletes; full history without a new table |
| Reviews | Nothing new: reviews open on `BookingCompleted`, and their 14 days count from the (now earlier) return day | Reviews read the return day from `booking.Trips` |
| Calendar | Booking's own listener shortens the trip's reservation on `CarCalendar` after `EarlyReturnAccepted` | One aggregate per transaction, like cancellation; until then the days stay taken (the safe side) |
| Host earnings | The refund goes through Payments' normal refund flow; Balances takes it from the host's earning like any refund (split with the platform fee) | Balances already handles `TripPaymentRefunded` for any reason |

Out of scope for v1: changing the return *time* (Booking has no times), shortening before the trip starts (that is a
cancellation), extensions, a returned-without-approval report, distance limits (none exist yet), SMS texts about early
returns, staff tools.

---

## 3. Scenarios

1. **Renter asks.** A trip in progress from 10 to 15 Dec. On 12 Dec the renter asks to return on 13 Dec with a note.
   The host gets an email and a notice in the chat; the trip page shows "Waiting for the host".
2. **Host accepts without refund.** The return day becomes 13 Dec (3 days). 13 and 14 Dec are free on the calendar.
   The renter is emailed; on 13 Dec they check out and end the trip; reviews open.
3. **Host accepts with a refund.** As 2, and the host refunds €80 of the €100 the two days were worth. Payments sends
   an €80 refund to the renter's card (`EARLY_RETURN`), Balances takes it from the host's pending earning.
4. **Host refunds too much.** The host types €150 for days worth €100: refused (422) with the maximum.
5. **Host declines.** With an optional message. The return day stays 15 Dec; the renter may ask again.
6. **Renter withdraws.** Before the host answers. The host's page no longer shows the request.
7. **Invalid days.** The pick-up day itself, a day in the past, the booked return day or later: refused (422).
8. **Not under way.** A confirmed trip not started yet: refused (cancel it instead). A completed trip: refused.
9. **Only the right side.** Only the renter asks and withdraws; only the host answers (403 otherwise).
10. **Nobody answers.** The renter returns on the booked day and ends the trip; the open request is closed as lapsed.

---

## 4. Design

### 4.1 Booking (the rule lives in the `Booking` aggregate)

- Value object `EarlyReturn` (`@Embeddable` record, columns `early_return_*` on `booking.bookings`): requested return
  day, the booked return day it replaces, status (`EarlyReturnStatus`: `REQUESTED`, `ACCEPTED`, `DECLINED`,
  `WITHDRAWN`, `LAPSED`), when asked, the renter's note, when answered, the host's note, the refund (amount and
  currency, accepted requests only). Transitions return a new value.
- `Booking.requestEarlyReturn(actor, returnDate, message, today, now)`: only the renter, only `IN_PROGRESS`, no open
  request, `returnDate` after the pick-up day, not before today, before the return day. Publishes
  `EarlyReturnRequested`.
- `Booking.withdrawEarlyReturn(actor, now)`: only the renter, only an open request. `EarlyReturnWithdrawn`.
- `Booking.acceptEarlyReturn(actor, refund, message, now)`: only the host, only an open request on a trip still under
  way; refund at most `refundableForEarlyReturn()` = price per day (the booked daily price, or total ÷ days for older
  bookings) × days given back, in the trip's currency. Shortens `period` to end on the new day. `EarlyReturnAccepted`
  (with the booked and the new return day and the refund).
- `Booking.declineEarlyReturn(actor, message, now)`: only the host, only an open request. `EarlyReturnDeclined`.
- `Booking.complete(...)` closes an open request as `LAPSED`.
- `CarCalendar.shortenReservation(bookingId, newReturnDay)` (and `Reservation.shortenTo`): idempotent, never longer.
- Booking's `BookingEventsListener` calls it on `EarlyReturnAccepted`.
- API (`BookingController`): `POST /api/v1/bookings/{id}/early-return` `{returnDate, message?}` (RENTER),
  `POST /{id}/early-return/withdrawal` (RENTER), `POST /{id}/early-return/acceptance` `{refundAmount?, message?}`
  (HOST), `POST /{id}/early-return/decline` `{message?}` (HOST).
- `BookingResponse.earlyReturn` (`EarlyReturnResponse`: status, return day, booked return day, notes, times, refund,
  and `maxRefundAmount` for the host's form); `null` when the renter never asked.
- Migration `V100__booking_early_return.sql` (columns on `bookings` and `bookings_aud`).

### 4.2 Payments

- `TripPayment.refundEarlyReturn(refundId, amountMinor, now)`: once per payment (unique partial index, like
  cancellations; migration `V101__payments_early_return_refund.sql`), only a charged payment, never more than is still
  refundable (capped, never fails the event). `Refund.EARLY_RETURN`.
- `BookingPaymentsListener.on(EarlyReturnAccepted)` → `ITripPaymentService.earlyReturnRefund(...)`, sent to the
  provider outside a transaction with the refund id as idempotency key, then the usual `TripPaymentRefunded`.

### 4.3 Balances, Reviews, Inspections

No code changes. Balances treats the `EARLY_RETURN` refund like any refund; Reviews and Inspections read the shortened
return day through `booking.Trips` (the check-out opens on the new day, the review period counts from it).

### 4.4 Notifications

Emails (`TRIP_UPDATES`): `EARLY_RETURN_REQUESTED_HOST`, `EARLY_RETURN_ACCEPTED_RENTER` (with the refund, if any),
`EARLY_RETURN_DECLINED_RENTER`.

### 4.5 Messaging

System notices `EARLY_RETURN_REQUESTED`, `EARLY_RETURN_ACCEPTED`, `EARLY_RETURN_DECLINED`, `EARLY_RETURN_WITHDRAWN`;
the conversation's trip copy takes the new return day on acceptance.

### 4.6 Frontend

- Renter's trip page, trip in progress: "Return early" opens a dialog (shadcn `Dialog`, `Calendar`, `Textarea`,
  React Hook Form + zod): pick the new return day (only allowed days are enabled), see the days given back and that
  unused days are refunded only if the host chooses to, add a note.
- An open request shows on both sides as an alert: the renter can withdraw; the host accepts (dialog: refund some
  unused days with a `Switch` and an amount up to the maximum, optional note) or declines (optional note).
- Accepted or declined requests show in the trip details; an accepted refund shows as a line under the total.
- Chat notices get their own icon.
