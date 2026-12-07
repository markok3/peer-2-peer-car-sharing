# Booking a car, v1: the happy flow as a behaviour-driven plan

Iteration 1 of "Book a car". This is a plan and spec only: no code, no tests. The Gherkin below is a specification
in the ubiquitous language, not test code (the project writes no tests). Keep later iterations as new files
(`booking-happy-flow-v2-...md`), never overwrite this one.

**Scope.** The happy path from "renter picks dates on a car page" to "trip complete": instant book and booking
requests, the price of the trip, blocking the car's calendar, the host accepting or declining a request, the trip
starting and ending, the renter's "My trips" and the host's "Trips" pages, and the booking emails.

**Deferred** (later iterations, on purpose): the host's rental policies applied to renters (minimum age, years of
licence, mileage, smoking/pets), cancellations and cancellation policies, breaking the terms (late returns, no-shows,
extra kilometres, damage), disputes, payments and fees, check-in/out photos and odometer/fuel readings, reviews,
messaging, trip extensions and changes, pick-up and return times (we stay with whole days), early start/return,
delivery. Section 11 lists them with a note on where each will plug in.

---

## 1. How Turo, Getaround and Airbnb run it

| Step | Turo | Getaround | Airbnb (stays) | What we take |
|---|---|---|---|---|
| Search | Location + dates, only cars free for those dates | Same | Same | Already built: `GET /listings/search` asks Booking (`ListingAvailability`) which cars are taken |
| Car page | Trip dates, price per day, total, "Continue" to checkout | Same | Same | `TripBookingCard` exists; add booked days greyed out and a server-side quote |
| Who confirms | **Book Instantly is the standard for every trip since 2024**; new listings are opted in by default and trips that fit the host's availability are accepted automatically | Most cars are instant-book | Host chooses Instant Book or Request to book; a request blocks the dates while pending and **expires after 24 hours** | Both modes, host's choice per car, **instant by default**. A request holds the dates and expires after 24 h |
| Host's settings | Advance notice, minimum/maximum trip duration, buffer between trips | Similar | Similar | We already have advance notice and min/max trip days on `Listing.availability`; Booking must enforce them (today only the frontend does) |
| Before the trip | Licence must be verified; guest checks in from 24 h before start (licence scan, selfie) | Verified licence + ID before booking; keyless via Getaround Connect | — | Renter's licence verified before booking (`Renter.ensureCanRent`, exists). Check-in photos deferred |
| Trip start | Host hands over the key (or remote unlock), pre-trip photos | Renter unlocks with the app | Check-in | **Host starts the trip** when they hand over the car |
| Trip end | Guest returns by the end time, checks out with photos; checkout ends the trip | Photos before and after | Check-out | **Host ends the trip** when the car is back (as `Booking.complete` already does) |
| After | Reviews, post-trip charges within 24 h | Same | Reviews | Deferred |

Sources are listed at the end.

---

## 2. The happy flow end to end

```
Renter                         Booking (backend)                          Host
──────                         ─────────────────                          ────
search with dates ───────────▶ which cars are free? (exists)
open car page ───────────────▶ booked days + quote (days × daily price, instant or request)
Continue → checkout page
"Book instantly" ────────────▶ hold dates on CarCalendar, Booking CONFIRMED ─▶ email "New booking"
   or
"Request to book" ───────────▶ hold dates, Booking REQUESTED (expires 24 h) ─▶ email "New request, answer by …"
                                                                       ◀────── Accept  → CONFIRMED
                                                                       ◀────── Decline → DECLINED, dates released
                               (nobody answers in time) → EXPIRED, dates released
My trips: upcoming
start day: car handed over                                             ◀────── Start trip → IN_PROGRESS
return day: car back                                                   ◀────── End trip  → COMPLETED
email "Thanks for your trip"                                                    email "Trip complete"
```

Booking lifecycle (new states in bold; `CANCELLED` exists and is left as it is until the cancellations iteration):

```
            ┌── instant book ─────────────────────────┐
 book ──────┤                                         ▼
            └── request ──▶ **REQUESTED** ──accept──▶ CONFIRMED ──start trip──▶ **IN_PROGRESS** ──end trip──▶ COMPLETED
                               │  │
                               │  └──decline──▶ **DECLINED**
                               └──── no answer in time ──▶ **EXPIRED**
```

---

## 3. Ubiquitous language (Booking context)

| Term | Meaning |
|---|---|
| **Trip** | What renters and hosts call a booking in the UI ("My trips", "Start trip"). In the code the aggregate stays `Booking`; "trip" names its period and its in-progress phase. |
| **Booking** | A renter's claim on a car for a period, at the price agreed when it was placed. |
| **Booking mode** | How a car is booked: `INSTANT` (confirmed at once) or `REQUEST` (the host accepts or declines). Set by the host on the listing. |
| **Booking request** | A booking in `REQUESTED`: dates held, waiting for the host. |
| **Response deadline** | When an unanswered request expires: 24 h after it was placed, or the start of the trip's first day if that is sooner. |
| **Car calendar** | `CarCalendar`: every reservation of one car; guarantees no two bookings overlap. |
| **Reservation** | A period held on a car calendar by one booking. Released when the booking is declined or expires. |
| **Booking terms** | Booking's local copy of the host's rules that decide *whether dates can be booked*: booking mode, advance notice, shortest and longest trip. (Not the rental policies, which are deferred.) |
| **Trip quote** | Days, daily price, total and booking mode for a car and a period, computed by the calendar. Not stored. |
| **Car summary** | Booking's local copy of what a trip page shows about the car: name, thumbnail, city, pick-up address. |
| **Start trip / End trip** | The host hands the car over / gets it back. |
| **Pick-up day / Return day** | `DateRange.startDate` (inclusive) / `endDate` (exclusive). Days charged = return day − pick-up day. |

---

## 4. Decisions to approve

| # | Decision | Recommended | Why |
|---|---|---|---|
| D1 | Support both instant book and requests? | **Yes, per car, `INSTANT` by default** | Turo made instant the standard; requests are still the norm on Airbnb and give a new host control. Cheap once the state machine exists. |
| D2 | Does a pending request block the dates? | **Yes** | Same as Airbnb; otherwise two renters can request the same days and one is always disappointed. |
| D3 | Request response window | **24 h, capped at the start of the trip's first day**, configurable `app.booking.request-response-window` | Airbnb's window. A short-notice request must not still be pending on its start day. |
| D4 | On expiry, keep or release the dates? | **Release** | Airbnb keeps them blocked until the host unblocks them; that hides the car from other renters for nothing. |
| D5 | Who starts and ends the trip? | **The host** (Start trip on the pick-up day or later, End trip on the return day or later) | Matches today's `Booking.complete` (host only). Renter check-in/check-out with photos arrives with the photos iteration. |
| D6 | Price breakdown | **Daily price × days = total**, no fees yet | Fees, deposits and protection come with payments. The quote endpoint is where they will be added. |
| D7 | What dashboards show about the car | **Booking keeps a car summary** (from Listing events) and copies it onto each booking | Split-ready: no call to Listing to serve "My trips", and the trip keeps the car as it was when booked. Alternative: the frontend fetches each listing (simpler now, N calls per page). |
| D8 | How the host sees who is asking | **Snapshot the renter's first name from the access token** onto the booking when it is placed | No new Renters event needed; the token already carries the name. |
| D9 | Checkout page | **Car page → Continue → `/checkout/[carId]` (review) → Book** | Turo's flow; the route already exists as a placeholder; payment will slot into the same page. |

---

## 5. Features and scenarios

Background used by the scenarios unless they say otherwise:

```gherkin
Background:
  Given host "Ana" is an active host
  And Ana's car "VW Golf 2019" is listed in Skopje at 40 EUR per day
  And the car's availability is: 1 day advance notice, trips of 2 to 30 days
  And renter "Bojan" has a verified driver's license valid until 2030-01-01
  And today is 2027-03-01
```

### 5.1 Listing context: the host decides how the car is booked

```gherkin
Feature: Booking mode
  As a host I choose whether renters book my car instantly or send me a request,
  so that I keep control while I am new to hosting.

  Scenario: A new listing is booked instantly by default
    When Ana starts listing a new car
    Then the listing's booking mode is "instant"

  Scenario: The host switches a car to booking requests
    Given Ana's car is booked instantly
    When Ana sets the car's availability with booking mode "request"
    Then the listing's booking mode is "request"
    And "ListingBookingTermsChanged" is published with booking mode "request"

  Scenario: Booking learns a newly listed car's booking terms and summary
    When Ana publishes the car
    Then "CarListed" is published with the daily price, the booking terms and the car summary
    And Booking opens a car calendar with booking mode "instant", 1 day advance notice, trips of 2 to 30 days
    And the calendar's car summary is "VW Golf 2019", Skopje, with the first photo as thumbnail

  Scenario: Changing availability on an active listing reaches Booking
    Given the car is active
    When Ana changes the shortest trip to 3 days
    Then "ListingBookingTermsChanged" is published
    And Booking's calendar for the car allows trips of 3 to 30 days

  Scenario: Changing the car's name, photos or address on an active listing reaches Booking
    Given the car is active
    When Ana replaces the first photo
    Then "ListingSummaryChanged" is published
    And Booking's car summary shows the new thumbnail for future bookings
```

Aggregate rules (`Listing`): `bookingMode` is part of the Availability step (`setAvailability(availability, price,
bookingMode)`); defaults to `INSTANT` in `Listing.start`. Publishes `ListingBookingTermsChanged` when availability or
booking mode change while `ACTIVE`, and `ListingSummaryChanged` when car name, first photo, city or address change
while `ACTIVE`. Nothing is published while `IN_PROGRESS`/`PAUSED` (`CarListed` carries everything when it goes live).

### 5.2 Renters context: who may book (exists, prerequisite)

```gherkin
Feature: Renter eligible to book
  Scenario: A renter becomes eligible once staff verify their licence
    Given Bojan submitted his driver's license
    When staff verify it, valid until 2030-01-01
    Then "DriverLicenseVerified" is published
    And Booking records that Bojan may rent until 2030-01-01
```

No change. Already built (`PUT /renters/me/driver-license`, `POST /admin/renters/{id}/driver-license/verification`,
`booking.Renter`). The frontend's `/account/verification` page is where a renter does it; the car page links there
when a renter is not verified yet.

### 5.3 Booking context: seeing when the car is free and what the trip costs

```gherkin
Feature: The car's calendar on the car page
  As a renter I see which days are already taken, so that I pick dates that work.

  Scenario: Booked and requested days are greyed out
    Given the car has a confirmed booking from 2027-03-10 to 2027-03-13
    And a pending request from 2027-03-20 to 2027-03-22
    When anyone opens the car page for March and April 2027
    Then the days 2027-03-10 to 2027-03-12 and 2027-03-20 to 2027-03-21 are unavailable
    And no renter or booking is revealed

  Scenario: Back-to-back trips are allowed
    Given the car has a confirmed booking from 2027-03-10 to 2027-03-13
    Then 2027-03-13 is available as a pick-up day
```

```gherkin
Feature: Trip quote
  As a renter I see the price of my trip and how it will be confirmed before I book.

  Scenario: Quote for available dates on an instant car
    When Bojan asks for a quote from 2027-03-05 to 2027-03-08
    Then the quote is 3 days × 40 EUR = 120 EUR
    And the booking mode is "instant"
    And the button reads "Book instantly"

  Scenario: Quote on a request car
    Given the car's booking mode is "request"
    When Bojan asks for a quote from 2027-03-05 to 2027-03-08
    Then the booking mode is "request"
    And the button reads "Request to book"
    And the page says the host answers within 24 hours

  Scenario Outline: Dates the host's terms do not allow are refused
    When Bojan asks for a quote from <start> to <end>
    Then the quote is refused with "<reason>"

    Examples:
      | start      | end        | reason                                        |
      | 2027-03-01 | 2027-03-04 | the host needs 1 day notice                   |
      | 2027-03-05 | 2027-03-06 | trips with this car last at least 2 days      |
      | 2027-03-05 | 2027-04-20 | trips with this car last at most 30 days      |
      | 2027-03-11 | 2027-03-14 | the car is already booked for some of these dates |
```

Aggregate rules (`CarCalendar`): `quote(period, now)` runs the same checks as `reserve` and returns a `TripQuote`
(days, daily price, total, booking mode). The checks: bookable; start not before `now + advanceNotice`; trip length
between min and max; no active reservation overlaps. **These checks move to the server**: today only the frontend's
zod schema checks notice and trip length.

### 5.4 Booking context: booking instantly

```gherkin
Feature: Book instantly
  As a renter I book a car that is booked instantly and my trip is confirmed at once.

  Scenario: Bojan books Ana's car instantly
    Given the car's booking mode is "instant"
    When Bojan books the car from 2027-03-05 to 2027-03-08
    Then the car's calendar holds 2027-03-05 to 2027-03-08 for the booking
    And the booking is "confirmed" with a total of 120 EUR
    And the booking keeps the car summary and Bojan's first name
    And "BookingConfirmed" is published, confirmed "instantly"
    And Bojan is taken to the trip page, which says "You're booked"

  Scenario: Two renters try to book the same days at the same moment
    Given Bojan and Vesna both book the car from 2027-03-05 to 2027-03-08 at the same time
    Then exactly one booking is confirmed
    And the other renter is told the car is no longer free for those dates
```

Aggregate rules: `Renter.ensureCanRent(period)` (exists); `CarCalendar.reserve(bookingId, period, now)` runs the
quote checks, adds a `Reservation`, returns the total (exists, gains the booking-terms checks);
`Booking.place(..., bookingMode, placedAt, responseWindow)` replaces `Booking.confirm` as the single factory: with
`INSTANT` it starts `CONFIRMED` and registers `BookingConfirmed(confirmation = INSTANT)`. The concurrent case is the
existing optimistic lock on `CarCalendar.version` (409).

### 5.5 Booking context: booking requests

```gherkin
Feature: Request to book
  As a renter I ask to book a car whose host confirms each trip.
  As a host I accept or decline each request.

  Background:
    Given the car's booking mode is "request"

  Scenario: Bojan sends a booking request
    When Bojan requests the car from 2027-03-05 to 2027-03-08 at 2027-03-01 10:00
    Then the car's calendar holds 2027-03-05 to 2027-03-08 for the booking
    And the booking is "requested" with a total of 120 EUR
    And its response deadline is 2027-03-02 10:00
    And "BookingRequested" is published
    And Bojan's trip page says "Request sent. Ana has until 2 Mar, 10:00 to answer."

  Scenario: The response deadline never passes the start of the trip
    Given the car needs 1 hour advance notice
    When Bojan requests the car from 2027-03-02 to 2027-03-04 at 2027-03-01 10:00
    Then its response deadline is 2027-03-02 00:00

  Scenario: Ana accepts the request
    Given Bojan's request from 2027-03-05 to 2027-03-08 is pending
    When Ana accepts it
    Then the booking is "confirmed"
    And the dates stay held on the car's calendar
    And "BookingConfirmed" is published, confirmed "by the host"

  Scenario: Ana declines the request
    Given Bojan's request from 2027-03-05 to 2027-03-08 is pending
    When Ana declines it with the message "The car is at the service that week"
    Then the booking is "declined"
    And "BookingDeclined" is published with Ana's message
    And the car's calendar releases 2027-03-05 to 2027-03-08
    And other renters can book those days again

  Scenario: Nobody answers in time
    Given Bojan's request has a response deadline of 2027-03-02 10:00
    When the time is 2027-03-02 10:01
    Then the booking is "expired"
    And "BookingRequestExpired" is published
    And the car's calendar releases its dates

  Scenario: Only the car's host answers a request
    Given Bojan's request is pending
    When another host tries to accept it
    Then it is refused

  Scenario: A request can be answered only while it is pending
    Given Bojan's request expired
    When Ana tries to accept it
    Then it is refused with "This request has expired"
```

Aggregate rules (`Booking`):

| Method | Allowed when | Result |
|---|---|---|
| `place(...)` with `REQUEST` | (calendar already reserved) | `REQUESTED`, `responseDeadline = min(placedAt + window, start of pick-up day)`, `BookingRequested` |
| `accept(host, now)` | actor is the booking's host; status `REQUESTED`; `now` before the deadline | `CONFIRMED`, `BookingConfirmed(confirmation = HOST_ACCEPTED)` |
| `decline(host, message, now)` | actor is the host; status `REQUESTED` | `DECLINED`, `BookingDeclined` |
| `expire(now)` | status `REQUESTED`; `now` at or after the deadline | `EXPIRED`, `BookingRequestExpired` (idempotent: does nothing if no longer `REQUESTED`) |

"Only the host answers" is a business rule of the booking (like `Listing.ensureOwnedBy`), so it lives in `Booking`.

Releasing the dates: `decline` and `expire` change only the `Booking`. A Booking-internal listener on
`BookingDeclined` / `BookingRequestExpired` calls `CarCalendar.release(bookingId)` in its own transaction
(idempotent). This keeps "one aggregate per transaction"; the dates are free a moment later, which is fine.

Expiry runs from a scheduled job in Booking (`application.job.BookingRequestExpiryJob`, every minute): finds
`REQUESTED` bookings past their deadline and expires each in its own transaction. This is the project's first
`@Scheduled` job; enable scheduling in `shared.infrastructure.config`.

### 5.6 Booking context: the trip

```gherkin
Feature: The trip
  As a host I mark when I hand the car over and when I get it back,
  so that both of us see where the trip stands.

  Background:
    Given Bojan's booking from 2027-03-05 to 2027-03-08 is confirmed

  Scenario: Ana starts the trip on the pick-up day
    Given today is 2027-03-05
    When Ana starts the trip
    Then the booking is "in progress"
    And "TripStarted" is published
    And Bojan's trip page shows "Trip in progress, return on 8 Mar"

  Scenario: A trip cannot start before its pick-up day
    Given today is 2027-03-04
    When Ana starts the trip
    Then it is refused with "The trip starts on 5 Mar"

  Scenario: Ana ends the trip when the car is back
    Given the trip is in progress
    And today is 2027-03-08
    When Ana ends the trip
    Then the booking is "completed"
    And "BookingCompleted" is published
    And the trip moves to Bojan's past trips and Ana's completed trips

  Scenario: Only the host starts and ends the trip
    When Bojan tries to start the trip
    Then it is refused
```

Aggregate rules (`Booking`): `startTrip(host, today)`: actor is the host, status `CONFIRMED`, `today >= startDate`
→ `IN_PROGRESS`, `TripStarted`. `complete(host, today)` (exists): changes to require `IN_PROGRESS` instead of
`CONFIRMED`; keeps `today >= endDate`.

### 5.7 Booking context: My trips and the host's trips

```gherkin
Feature: My trips (renter)
  Scenario: Bojan sees his trips grouped
    Given Bojan has a pending request, a confirmed booking, a trip in progress and a completed trip
    When Bojan opens My trips
    Then "Upcoming" shows the trip in progress first, then the confirmed booking and the pending request
    And "Past" shows the completed trip and any declined or expired requests
    And each trip shows the car's name, thumbnail, city, dates, total and status

Feature: Trips (host)
  Scenario: Ana sees what needs her
    Given Ana has a pending request, a booking starting today, a trip in progress and a completed trip
    When Ana opens Trips in the host portal
    Then "Requests" shows the pending request with its response deadline and Accept / Decline
    And "Upcoming" shows the booking starting today with "Start trip"
    And "In progress" shows the trip with "End trip"
    And "History" shows the completed trip
    And each trip shows the renter's first name, the car, dates and total

  Scenario: Only the renter and the host see a trip
    When another renter opens Bojan's trip
    Then it is refused
```

Uses the same repository as writes (no CQRS): `findByRenterId` / `findByHostId` (exist) plus an optional status
filter. Grouping into tabs happens in the frontend.

### 5.8 Notifications context: booking emails

```gherkin
Feature: Booking emails
  Scenario Outline: Each step of a booking emails the right people
    When "<event>" is published
    Then <recipient> receives the "<template>" email

    Examples:
      | event                                   | recipient | template                     |
      | BookingRequested                        | the host  | booking-requested-host       |
      | BookingRequested                        | the renter| booking-requested-renter     |
      | BookingConfirmed (instantly)            | the renter| booking-confirmed-renter     |
      | BookingConfirmed (instantly)            | the host  | booking-confirmed-host       |
      | BookingConfirmed (by the host)          | the renter| booking-accepted-renter      |
      | BookingDeclined                         | the renter| booking-declined-renter      |
      | BookingRequestExpired                   | the renter| booking-request-expired-renter |
      | BookingRequestExpired                   | the host  | booking-request-expired-host |
      | TripStarted                             | the renter| trip-started-renter          |
      | BookingCompleted                        | the renter| booking-completed (exists)   |
      | BookingCompleted                        | the host  | booking-completed-host       |

  Scenario: The host's request email says how long they have
    When "BookingRequested" is published with a response deadline of 2027-03-02 10:00
    Then Ana's email says she has until 2 Mar, 10:00 to accept or decline
    And links to the request in the host portal
```

One listener method per recipient (existing rule), new `EmailTemplate` values and `.txt` files. Emails show the car
name and city from the event (car summary), so Notifications stays stateless.

---

## 6. Domain events

New or changed events. All changes to existing events only **add** fields (published events are a contract).

| Event | Publisher | Payload | Listeners | Change |
|---|---|---|---|---|
| `CarListed` | Listing | + `bookingMode`, `advanceNoticeHours`, `minTripDays`, `maxTripDays`, `carName`, `thumbnailUrl`, `city`, `pickupAddress` | Booking | fields added |
| `ListingBookingTermsChanged` | Listing | listingId, bookingMode, advanceNoticeHours, minTripDays, maxTripDays | Booking | **new** |
| `ListingSummaryChanged` | Listing | listingId, carName, thumbnailUrl, city, pickupAddress | Booking | **new** |
| `BookingRequested` | Booking | bookingId, listingId, renterId, hostId, start, end, totalPrice, responseDeadline, carName, city | Notifications | **new** |
| `BookingConfirmed` | Booking | + `confirmation` (`INSTANT` / `HOST_ACCEPTED`), carName, city | Notifications | fields added |
| `BookingDeclined` | Booking | bookingId, listingId, renterId, hostId, start, end, message, carName | Booking (release), Notifications | **new** |
| `BookingRequestExpired` | Booking | bookingId, listingId, renterId, hostId, start, end, carName | Booking (release), Notifications | **new** |
| `TripStarted` | Booking | bookingId, listingId, renterId, hostId, endDate, carName | Notifications | **new** |
| `BookingCompleted` | Booking | + `hostId`, carName | Notifications | fields added |

Unchanged: `ListingPriceChanged`, `ListingPaused`, `ListingDelisted`, `DriverLicenseVerified` and friends,
`BookingCancelled`.

---

## 7. Aggregate changes at a glance

| Aggregate (module) | New state | New / changed behaviour |
|---|---|---|
| `Listing` (listing) | `bookingMode` | `setAvailability(..., bookingMode)`; publishes the two new events while active |
| `CarCalendar` (booking) | `BookingTerms` value object (mode, notice, min, max); `CarSummary` value object | `quote(period, now)`; `reserve` checks the terms; `changeBookingTerms`, `changeSummary`; `release` (exists) |
| `Booking` (booking) | statuses `REQUESTED`, `DECLINED`, `EXPIRED`, `IN_PROGRESS`; `responseDeadline`, `placedAt`, `declineMessage`, `carSummary`, `renterFirstName` | `place` (replaces `confirm`), `accept`, `decline`, `expire`, `startTrip`; `complete` now needs `IN_PROGRESS` |
| `Renter` (booking) | — | unchanged |

`reserve` and `quote` take `now` (an `Instant` plus the app's zone), not just `today`, because advance notice is in
hours.

---

## 8. API

| Method and path | Who | What |
|---|---|---|
| `GET /api/v1/car-calendars/{listingId}/unavailable-periods?from&to` | anyone | **new**: periods held by active reservations, no booking or renter data |
| `GET /api/v1/car-calendars/{listingId}/quote?startDate&endDate` | anyone | **new**: `TripQuoteResponse` (days, dailyPrice, total, bookingMode, responseWindowHours) or 422 with the reason |
| `POST /api/v1/bookings` | RENTER | exists; now returns `REQUESTED` or `CONFIRMED` depending on the car |
| `POST /api/v1/bookings/{id}/acceptance` | HOST | **new** |
| `POST /api/v1/bookings/{id}/decline` | HOST | **new**, body `{ message? }` |
| `POST /api/v1/bookings/{id}/trip-start` | HOST | **new** |
| `POST /api/v1/bookings/{id}/completion` | HOST | exists |
| `GET /api/v1/bookings/mine?role=RENTER\|HOST&status=` | RENTER, HOST | exists; optional status filter |
| `GET /api/v1/bookings/{id}` | renter or host of it | exists |

`BookingResponse` gains `responseDeadline`, `carName`, `thumbnailUrl`, `city`, `pickupAddress`, `renterFirstName`,
`dailyPrice`, `bookingMode`. `SecurityConfig`: `GET /api/v1/car-calendars/**` permitAll; host-only rules for
`acceptance`, `decline`, `trip-start`, `completion`.

## 9. Data (Flyway, one new migration each, never edit applied ones)

- `listing.listings`: `booking_mode` (default `INSTANT`), plus `_aud`.
- `booking.car_calendars`: `booking_mode`, `advance_notice_hours`, `min_trip_days`, `max_trip_days`, `car_name`,
  `thumbnail_url`, `city`, `pickup_address`, plus `_aud`. Existing rows get instant / 24 h / 1 / 30 until Listing
  republishes (a one-off republish of active listings, or the defaults are acceptable for seed data).
- `booking.bookings`: `placed_at`, `response_deadline`, `decline_message`, `car_name`, `thumbnail_url`, `city`,
  `pickup_address`, `renter_first_name`, `daily_price_amount`, `daily_price_currency`, `booking_mode`, plus `_aud`;
  index on `(status, response_deadline)` for the expiry job.

## 10. Frontend (Next.js, feature `booking`, shadcn + RHF/zod)

| Screen | Route (placeholder exists) | Work |
|---|---|---|
| Car page booking box | `/cars/[carId]` | Grey out unavailable periods in the date pickers; ask for a quote when dates change; "Book instantly" or "Request to book"; "Continue" goes to checkout |
| Checkout | `/checkout/[carId]?start&end` | Trip summary (car, dates, pick-up address, `40 EUR × 3 days`, total, mode); "Book instantly" / "Send request"; then to the trip page |
| Trip page (renter) | `/trips/[tripId]` | Status banner per state (request sent with deadline, booked, declined with message, expired, in progress, completed) |
| My trips | `/trips` | Tabs Upcoming / Past from `bookings/mine?role=RENTER` |
| Host trips | `/host/trips` | Tabs Requests / Upcoming / In progress / History; Accept, Decline (dialog with optional message, RHF + zod) |
| Host trip page | `/host/trips/[tripId]` | Renter's first name, car, dates, total; Start trip / End trip |
| Host availability step | `/host/vehicles/[carId]/setup?step=availability` | Booking mode toggle (instant / requests) |

Store: `bookingSlice` grows `trips` (by id) and `quote` per listing; thunks per endpoint; selectors group trips by tab.

## 11. Deferred, and where it will plug in

| Later iteration | Plugs in at |
|---|---|
| Rental policies (min age, years of licence, mileage) | `Renter` gains birth date / licence issue date from Renters events; `CarCalendar` gains the policy from Listing; checked in `reserve` |
| Cancellations and policies | `Booking.cancel` (exists) gains windows and refunds; move its calendar release to the same internal listener |
| Payments, fees, deposits | `quote` adds fees; `place` authorises; `complete` captures |
| Check-in/out photos, odometer, fuel | `startTrip` / `complete` take a check-in/out record (Media images) |
| Late return, no-show, auto-complete, disputes | Scheduled jobs and new states after `IN_PROGRESS` |
| Pick-up/return times | `DateRange` → a period with times; advance notice already in hours |
| Reviews, messaging | Listen to `BookingCompleted`; the frontend features exist as empty folders |
| Trip reminders ("your trip starts tomorrow") | Scheduled job + Notifications |

## 12. Gaps found in the current code

1. Booking does not enforce advance notice or trip length on the server; only the car page's zod schema does
   (`tripDatesSchema.ts`). A direct API call can book a 1-day trip on a car that needs 3.
2. Booking never learns about availability changes on an active listing (only `ListingPriceChanged` exists).
3. Every booking is confirmed at once; there is no request flow or booking mode.
4. There is no "trip started" step; `complete` works straight from `CONFIRMED`.
5. `BookingCompleted` has no `hostId`, so the host gets no email.
6. `BookingServiceImpl.cancel` changes `Booking` and `CarCalendar` in one transaction, although CONVENTIONS.md names
   `book` as the only exception. Left for the cancellations iteration (section 11).
7. The car page cannot show booked days: there is no endpoint for a car's unavailable periods.
8. `BookingResponse` has nothing about the car, so "My trips" cannot show it without calling Listing per trip.

## 13. Build order (each slice is usable on its own)

1. **Booking terms reach Booking:** `bookingMode` on `Listing`, `CarListed` + two new events, `BookingTerms` and
   `CarSummary` on `CarCalendar`, server-side checks in `reserve`. (Fixes gaps 1, 2.)
2. **Car page reads the calendar:** unavailable periods + quote endpoints; booking box and checkout page.
3. **Requests:** `REQUESTED` / accept / decline / expire, the internal release listener, the expiry job, emails.
4. **Dashboards:** car summary and renter name on bookings, My trips, host Trips.
5. **The trip:** Start trip, `IN_PROGRESS`, `complete` from `IN_PROGRESS`, emails.

## Sources

- Turo, "Book Instantly will be the standard for all bookings" (Nov 2023): https://turo.com/blog/news/book-instantly-will-be-the-standard-for-all-bookings/
- Turo help, Trip bookings (hosts): https://help.turo.com/en_us/trip-bookings-hosts-BJvHz8yIq.md
- Turo help, How to check in a guest and check out: https://help.turo.com/en_us/how-to-check-in-a-guest-and-check-out-H1gsHEg4c.md
- Turo help, Trip check-in guide (guests): https://help.turo.com/en_us/trip-check-in-guide-guests-HkZfVVe49.md
- Turo help, Returning a vehicle and checking out: https://help.turo.com/en_us/returning-a-vehicle-and-checking-out-SymM4ExE9.md
- Airbnb help, Respond to a reservation request (24 hours, dates blocked while pending): https://www.airbnb.com/help/article/28/respond-to-a-request
- Sharetribe, How to build a website like Getaround (instant book, verified licence, keyless, photos before and after): https://www.sharetribe.com/create/how-to-build-website-like-getaround.md
