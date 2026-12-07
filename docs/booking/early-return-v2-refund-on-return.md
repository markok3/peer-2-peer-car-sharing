# Ending a trip early, v2: the refund waits for the car

Second iteration of `early-return-v1-research-and-plan.md` (kept as it is; its research still holds). Marko's review
of v1 on 2026-12-07:

- "Shouldn't we wait for the car to be returned?" In v1 the refund went out and the calendar was freed the moment the
  host accepted, so a renter could get money back and keep the car.
- "What about a same-day return, e.g. one day passed and I need to return it today?"
- "How will you calculate the max return offered? Would you include the same day?"

Later changes go into new files (`early-return-v3-...`).

---

## 1. What changes

| Question | v1 | v2 |
|---|---|---|
| What accepting does | Moves the return day, frees the days, refunds at once | Records the agreed day and the refund (`ACCEPTED`). Nothing is paid back and no day is freed yet |
| When the trip ends early | On the new return day, like any trip | The renter does the check-out (return) inspection and ends the trip **on the agreed day**. Only then the trip's dates shrink, the freed days open on the calendar and the refund is sent (`TripEndedEarly`) |
| Car not back by the agreed day | Not possible to tell | When the agreed day has passed and the trip is still under way, the early return is `MISSED`: no refund, the trip keeps its booked return day (`EarlyReturnMissed`, the renter is emailed, both see a chat notice) |
| Same-day return | Allowed in the rules, but the refund and the trip end were not tied to the car | Explicitly supported: from the second day of the trip the renter may pick **today**. The host accepts, the check-out opens at once, the renter ends the trip that day and the refund goes out then |
| Maximum refund | Price per day × days from the new return day to the booked one | Price per day **as charged** (total ÷ booked days) × the **full days after the new return day** up to the booked return day. The return day itself is always a used day, also on a same-day return. Fees are not refundable (renters pay none today) |
| An open request whose day has passed | Stayed open until the trip ended | Closed as `LAPSED` by the same job (the host can no longer accept a day in the past) |
| Return reminder | Booked return day | The agreed day once accepted (the reminder the day before goes out for the day the car is really due) |

### 1.1 The refund cap, with numbers

A trip is booked from Monday (pick-up) to Saturday (return), five charged days (Mon–Fri) at €45: €225.

| Renter returns on | Used days | Unused days | Most the host can give back |
|---|---|---|---|
| Tuesday (same day, on day 2) | Mon, Tue | Wed, Thu, Fri | 3 × €45 = €135 |
| Wednesday | Mon, Tue, Wed | Thu, Fri | 2 × €45 = €90 |
| Friday | Mon–Fri | none | €0: the host may still accept, there is nothing to give back |

`unusedDays = bookedReturnDate − returnDate − 1` (never below 0); `perDay = totalPrice ÷ bookedDays`, rounded down to the
cent; the cap is `perDay × unusedDays`, never more than the total. Both the renter's request dialog and the host's
accept dialog show this sum.

The calendar is freed from the agreed return day on, like any return day: the car is back that day and the host may
rent it again. The renter has paid for that day; it is simply not refunded.

---

## 2. Scenarios (changed and new; v1's others still hold)

1. **Same-day return.** Trip 7–12 Dec (€45/day, €225). On 8 Dec the renter asks to return today. The dialog shows
   "Unused days: 9, 10, 11 Dec · €45 × 3 = €135 at most". The host accepts with €135. The trip page tells the renter to
   do the return inspection and end the trip today. They do: the trip ends on 8 Dec, 8–11 Dec open on the calendar,
   €135 goes back to the card, Balances takes it from the host's pending earning.
2. **Accepted, then the car is not brought back.** Agreed return 9 Dec, the trip is still under way when 10 Dec starts
   (`app.booking.zone`): the early return is `MISSED`, nothing is refunded, the trip ends on 12 Dec as booked. The
   renter is emailed; both see a chat notice. The renter may ask again for a later day.
3. **Host answers too late.** The renter asked for 9 Dec; the host opens it on 10 Dec: accepting is refused (the day
   has passed) and the job closes the request as `LAPSED`.
4. **No refund.** The host accepts with nothing to give back: same as 1 without a refund.
5. **Ending before the agreed day.** Not possible: the check-out and "End trip" open on the agreed day (whole days).

---

## 3. Design

### 3.1 Booking (rules in the `Booking` aggregate)

- `EarlyReturnStatus`: `REQUESTED`, `ACCEPTED`, `DECLINED`, `WITHDRAWN`, `LAPSED`, plus `RETURNED` (ended on the agreed
  day, refund sent) and `MISSED` (agreed day passed with the trip under way, refund cancelled). Migration
  `V102__booking_early_return_returned_missed.sql` widens the check constraint.
- `EarlyReturn.unusedDays()` replaces `daysGivenBack()` (the return day counts as used). `returned(now)`,
  `missed(now)`.
- `Booking.acceptEarlyReturn(actor, refund, message, today, now)`: as v1, plus the agreed day must not have passed; it
  no longer touches `period`. `EarlyReturnAccepted` loses `paymentAuthorizationId` (nobody pays on it any more).
- `Booking.returnDay()`: the agreed day while an early return is accepted, otherwise the booked return day. Used by
  `complete` (the trip can be ended from it), `remindOfReturn`, and `booking.Trips` (`TripSnapshot.endDate`, so
  Inspections opens the check-out on the agreed day without any change of its own).
- `Booking.complete(...)`: on the agreed day of an accepted early return, `period` ends on that day, the early return
  becomes `RETURNED` and `TripEndedEarly` (start, return day, booked return day, refund, payment) is published before
  `BookingCompleted`.
- `Booking.earlyReturnDayPassed(today, now)`: an open request whose day is before today → `LAPSED`; an accepted one
  on a trip still under way → `MISSED` + `EarlyReturnMissed`.
- `EarlyReturnDayJob` (`booking.application.job`, every 15 minutes, `app.booking.early-return-check`) →
  `IEarlyReturnDayService`, one booking per transaction.
- `BookingEventsListener` shortens the reservation on `TripEndedEarly` (was `EarlyReturnAccepted`).
- `EarlyReturnResponse`: `unusedDays` (was `daysGivenBack`) and `refundPerDay`.

### 3.2 Payments

`BookingPaymentsListener` refunds on `TripEndedEarly` (was `EarlyReturnAccepted`). The rest of v1 holds: once per
payment, capped at what is still refundable, `Refund.EARLY_RETURN`.

### 3.3 Notifications and Messaging

- The acceptance email and notice say the refund goes out once the car is back.
- New email `EARLY_RETURN_MISSED_RENTER`; new notices `EARLY_RETURN_COMPLETED` (on `TripEndedEarly`, with the refund)
  and `EARLY_RETURN_MISSED`. The conversation's trip copy takes the new return day only on `TripEndedEarly`.

### 3.4 Frontend

- The request dialog allows today from the trip's second day and shows the unused days and the sum
  ("€45 × 3 unused days = €135 at most, only if the host chooses to"). The return day is called a used day.
- The accept dialog shows the same sum above the amount.
- Accepted: "Return the car on 8 Dec: do the return inspection and end the trip that day. €135 goes back to your card
  then." Check-out and "End trip" open on the agreed day. Returned: the refund line under the total. Missed: an alert
  that the early return lapsed and the trip ends on the booked day.
