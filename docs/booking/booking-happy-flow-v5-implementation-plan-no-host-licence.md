# Booking a car, v5: implementation plan, no host licence

How to build the scenarios in `booking-happy-flow-v4-scenarios-no-staff.md` (unchanged in v5). Backend and frontend, slice by slice.
Earlier iterations (`-v1-bdd-plan`, `-v2-scenarios-only`, `-v3-scenarios`, `-v3-implementation-plan`, `-v4-...`) stay as they are.

**Change since v4: hosts have no driver's licence.** Hosts don't drive the car, so the listing setup no longer asks
for their licence. Only the renter's licence is checked, by the provider, at checkout or from the account page
(section 2.0).

**Change since v3: no staff.** The company has no staff, so nobody verifies licences by hand. The ID verification
provider's decision is final, renters never type licence details, and the staff verification endpoint and the manual
licence form go away (section 2.1).

**What changed since v1/v2**

| Topic | v1/v2 | v3 |
|---|---|---|
| Host's driver's licence | A host step of the listing setup | Dropped (v5) |
| Driver's licence | Staff verify it | An ID verification provider checks it automatically; no staff at all (v4) |
| Trip quote | `GET .../quote` endpoint | Dropped. The car page prices the trip itself (daily price × days, as today); Booking checks the terms when the trip is booked |
| Requests and dates | A pending request holds its dates | Requests hold nothing. Several renters can request overlapping dates; accepting one declines the overlapping others |
| Who starts and ends the trip | Host | Renter |
| Blocking dates | — | Hosts block and unblock days on a calendar page |

---

## 1. Research and the decisions it led to

### 1.1 Where blocking dates belongs

| Product | Rules (notice, trip length, booking mode) | Dates (blocked days, trips, prices per day) |
|---|---|---|
| Turo | Vehicle settings and host settings (pick-up/return hours apply per location) | **Trips → Calendar**: one calendar for all vehicles, tap a vehicle to open its own, block daily or hourly, custom prices per date, see booked trips with guest details |
| Airbnb | Availability settings (advance notice, trip length) | **Calendar tab**: pick the listing, select nights, mark Available or Blocked. Blocked nights are struck through; selecting one tells you whether you or Airbnb blocked it |
| Dribbble (property-management calendar shots) | — | Same pattern again: a list of listings on the left, a month grid on the right, bookings drawn as bars with the guest's name and total, a status legend, the price under each day |

**Decision.** Blocking dates is not part of the listing setup. It lives where the dates live:

- **Backend: Booking context, on `CarCalendar`.** The calendar is the aggregate that guarantees "no two things
  overlap". A block is one more thing that must not overlap a confirmed booking, and a booking must not overlap a
  block, so blocks must be inside the same aggregate (same transaction, same optimistic lock). Putting blocks on
  `Listing` would need a cross-module check on every booking, which the split-readiness rules forbid.
- **Frontend: the host portal's Calendar page** (`/host/calendar`, already in the sidebar), plus a "Calendar" link
  from each car in My cars that opens it on that car.
- **Rules stay in Listing**: booking mode, advance notice and trip length remain in the wizard's availability step
  and the car's settings, and reach Booking by events.

### 1.2 Automatic licence check: which provider

| Provider | Fits us because | Watch out |
|---|---|---|
| **Veriff** (recommended) | Mobility focus; validates driver's licences and the selfie; extracts issue and expiry dates on European licences; decision webhook with `approved / declined / resubmission_requested / review`, the document type (`DRIVERS_LICENSE`), `validUntil`, date of birth and our own `vendorData` (the renter id); EU company, GDPR | `validUntil` must be enabled by their solutions engineer; webhooks are HMAC-signed |
| Onfido (Entrust), Sumsub, IDnow, Jumio | All have driver's-licence + selfie products for car sharing | Similar integration; pick on price |
| Stripe Identity | Simplest API | Only for businesses based in the US, UK, JP and (beta) EU/EEA countries; not available to a company registered in North Macedonia |

The provider sits behind a port, so the choice can change without touching the domain. Locally a **fake provider**
approves every check (like the `log` email provider), so the flow works without an account.

---

## 2. Backend

Conventions as in CONVENTIONS.md: thin services behind `I...Service` interfaces, rules in aggregates, records for DTOs,
value objects and events, MapStruct mappers, one Flyway migration per change with its `audit.*_aud` table, soft
delete only, events published through `repository.save`.

### 2.0 Hosts: no driver's licence (v5)

- `HostAccount`: remove `driverLicense`, `submitDriverLicense` and the age rule that came from the licence's date of
  birth (`MIN_HOST_AGE`). `missingForActivation()` no longer lists it; `OnboardingItem.DRIVER_LICENSE` goes away.
- Remove `hosts.domain.model.DriverLicense`, `SubmitDriverLicenseRequest`, `HostDriverLicenseResponse`, the mapper
  methods, `IHostAccountService.submitDriverLicense` and `PUT /api/v1/hosts/me/driver-license`.
  `HostAccountResponse` loses `driverLicense`.
- Data: the `license_*` columns of `hosts.host_accounts` (and `_aud`) are left in place and no longer written
  (no data is deleted; `ddl-auto: validate` ignores unmapped columns). A new migration comments them as unused.
- Hosts who were stuck in onboarding only because of the licence can now activate.
- Frontend: the wizard's "Driver's license" step (`features/hosts/components/DriverLicenseStep.tsx`, its schema,
  model, thunk and the step entry in `WizardStep`) is removed; the step list goes from 12 to 11.
- `scripts/seed-demo.sh` no longer submits a host licence. CONVENTIONS.md (both repos) and the listing-wizard doc get a
  note; the v1 listing-wizard doc itself stays as it was.

### 2.1 Renters: automatic licence check

**Domain**
- `RenterAccount` gains a `LicenseCheck` value object (embedded): `checkId` (the provider's session id), `status`,
  `retryHint`, `startedAt`, `decidedAt`. Statuses (`renters.domain.enums.LicenseCheckStatus`): `STARTED`,
  `IN_REVIEW`, `APPROVED`, `RETRY_NEEDED`.
- `RenterAccount.startLicenseCheck(checkId, now)`: allowed while the account is active and the licence is not verified
  (or expires within 30 days); replaces an unfinished or failed check.
- `RenterAccount.licenseCheckDecided(decision, today)` is the **only** way a licence becomes verified. Rules:
  - a `checkId` it does not know, or one already `APPROVED`, changes nothing (idempotent);
  - approved, document type driver's licence, valid until after today → `driverLicense` set (number, issue and expiry
    dates from the provider, verified) through the existing `DriverLicense` rules, `APPROVED`,
    `DriverLicenseVerified` (unchanged event, so Booking needs no change);
  - approved but not a driver's licence, or already expired → `RETRY_NEEDED` with the hint "Use your driver's licence"
    / "Your licence has expired", `LicenseCheckNeedsRetry`;
  - the provider's `resubmission_requested`, `declined`, `expired` or `abandoned` → `RETRY_NEEDED` with the provider's
    reason as the hint, `LicenseCheckNeedsRetry`;
  - the provider's `review` → `IN_REVIEW` (the provider's own reviewers decide; their next webhook settles it).
- **Removed:** `RenterAccount.submitDriverLicense` and `verifyDriverLicense`, `DriverLicenseSubmitted` stops being
  published (Booking's listener for it stays harmless), `PUT /api/v1/renters/me/driver-license` and
  `POST /api/v1/admin/renters/{id}/driver-license/verification`. `RenterAdminController` keeps only what has nothing
  to do with licences, or goes away if nothing is left.
- New event `renters.events.LicenseCheckNeedsRetry(renterId, hint)` for the email.

**Application**
- Port `application.port.ILicenseVerificationProvider`: `startCheck(renterId) → LicenseCheckSession(checkId, url)`,
  `parseDecision(headers, body) → Optional<LicenseCheckDecision>` (verifies the signature, translates the payload).
- `ILicenseCheckService` / `LicenseCheckServiceImpl`: `start(actor)` → returns the provider's URL;
  `decided(decision)` → loads the renter by `vendorData`, calls `licenseCheckDecided`, saves.

**Infrastructure**
- `infrastructure.verification.VeriffLicenseVerificationProvider` (REST client to `POST /v1/sessions`, HMAC check of
  the webhook) and `FakeLicenseVerificationProvider` (returns a local URL whose page "approves" at once by calling
  the webhook with a fake decision). Chosen by `app.renters.license-verification.provider = fake | veriff`;
  `VERIFF_API_KEY`, `VERIFF_SHARED_SECRET` from the environment, never committed.

**API**
- `POST /api/v1/renters/me/license-checks` (RENTER) → `{ checkId, url }`.
- `GET /api/v1/renters/me` (exists) gains `licenseCheckStatus`.
- `POST /api/v1/webhooks/license-checks` (permitAll in `SecurityConfig`, the signature is the authentication).

**Data**: `V1x__renters_license_checks.sql`: `license_check_id`, `license_check_status`, `license_check_retry_hint`,
`license_check_started_at`, `license_check_decided_at` on `renters.renter_accounts` and its `_aud`. Licences already
verified by staff stay verified.

**Seed script**: `scripts/seed-demo.sh` no longer logs in as staff. With the fake provider it starts a check for the
renter and posts the fake provider's "approved" decision to the webhook.

### 2.2 Listing: booking mode and the events Booking needs

- `listing.domain.enums.BookingMode { INSTANT, REQUEST }`; `Listing.bookingMode`, default `INSTANT` in `Listing.start`.
- `Listing.setAvailability(availability, dailyPrice, bookingMode)`: same step, one more field.
- While `ACTIVE`: publishes `ListingBookingTermsChanged` when availability or booking mode change, and
  `ListingSummaryChanged` when car name, first photo, city or address change (`describeCar`, `arrangePhotos`,
  `imageProcessed` of the first photo, `relocate`).
- `CarListed` gains (additive): `bookingMode`, `advanceNoticeHours`, `minTripDays`, `maxTripDays`, `carName`,
  `thumbnailUrl`, `city`, `pickupAddress`.
- `PublicListingResponse` gains `bookingMode` (the car page labels the button and shows the instant-book bolt).
- Data: `listing.listings.booking_mode` (+ `_aud`), default `INSTANT`.

### 2.3 Booking

**Domain model**

`CarCalendar` (aggregate root, id = listing id)
- New value objects: `BookingTerms(bookingMode, advanceNotice, minTripDays, maxTripDays)`,
  `CarSummary(carName, thumbnailUrl, city, pickupAddress)`.
- New entity `BlockedPeriod` (inside the aggregate, like `Reservation`): `id`, `listingId`, `period`, `note`,
  `active`. Unblocking sets `active = false`; rows are never removed.
- `ensureBookable(period, now)`: bookable; start ≥ `now + advanceNotice`; length within min/max; no active
  reservation or block overlaps. Used by `reserve` and by `Booking` placement for requests.
- `reserve(bookingId, period, now)`: `ensureBookable`, add `Reservation`, return the total (exists, gains the checks).
- `block(blockId, period, note, today)`: start ≥ today; no active reservation overlaps (the error names the booking's
  dates); registers `DatesBlocked(listingId, blockId, period)`.
- `unblock(blockId)`: idempotent; registers `DatesUnblocked`.
- `changeBookingTerms(terms)`, `changeSummary(summary)`, `release(bookingId)` (exists).
- `isAvailable(period)` now also checks blocks, so search (`ListingAvailability`) leaves blocked cars out with no
  other change.
- `unavailablePeriods(from, to)`: merged periods from active reservations and blocks, for the car page.

`Booking` (aggregate root)
- Statuses: `REQUESTED`, `CONFIRMED`, `DECLINED`, `EXPIRED`, `IN_PROGRESS`, `COMPLETED`, plus `CANCELLED` (exists,
  untouched until the cancellations iteration).
- New fields: `bookingMode`, `placedAt`, `responseDeadline`, `declineReason` (`DECLINED_BY_HOST`, `DATES_TAKEN`),
  `declineMessage`, `carSummary`, `renterFirstName`, `dailyPrice`.
- `Booking.placeInstant(...)` → `CONFIRMED`, `BookingConfirmed(confirmation = INSTANT)` (replaces `confirm`).
- `Booking.placeRequest(..., placedAt, responseWindow, zone)` → `REQUESTED`,
  `responseDeadline = min(placedAt + window, start of the pick-up day)`, `BookingRequested`.
- `accept(actor, now)`: actor is the host; `REQUESTED`; before the deadline → `CONFIRMED`,
  `BookingConfirmed(confirmation = HOST_ACCEPTED)`.
- `decline(actor, message, now)` → `DECLINED` (reason `DECLINED_BY_HOST`), `BookingDeclined`.
- `declineBecauseDatesTaken()` → `DECLINED` (reason `DATES_TAKEN`), `BookingDeclined`; no-op unless `REQUESTED`.
- `expire(now)` → `EXPIRED`, `BookingRequestExpired`; no-op unless `REQUESTED` and past the deadline.
- `startTrip(actor, today)`: actor is the renter; `CONFIRMED`; today ≥ pick-up day → `IN_PROGRESS`, `TripStarted`.
- `complete(actor, today)`: actor is now the **renter**; `IN_PROGRESS`; today ≥ return day → `COMPLETED`,
  `BookingCompleted` (gains `hostId`, `carName`).
- `overlaps(other)`: used to mark overlapping requests.

**Application services**

| Service | Methods |
|---|---|
| `IBookingService` | `book(actor, firstName, request)`, `accept(actor, id)`, `decline(actor, id, request)`, `startTrip(actor, id)`, `complete(actor, id)`, `getBooking`, `bookingsOf(actor, role, status?)` |
| `ICarCalendarService` (listener-facing, exists) | `carListed`, `priceChanged`, `bookingTermsChanged`, `summaryChanged`, `carDelisted`, `unavailableListingIds` |
| `IHostCalendarService` (new) | `calendarOf(actor, listingId, from, to)`, `block(actor, listingId, request)`, `unblock(actor, listingId, blockId)` |
| `IPublicCalendarService` (new) | `unavailablePeriods(listingId, from, to)` |
| `IBookingRequestService` (new, job- and listener-facing) | `expireOverdue(now)`, `declineRequestsOverlapping(listingId, period)` |

Transactions:
- `book` with `INSTANT`: `CarCalendar.reserve` + new `Booking` in one transaction (the documented exception).
- `book` with `REQUEST`: `calendar.ensureBookable` (read) + new `Booking`. Only the booking is written.
- `accept`: `CarCalendar.reserve` + `Booking.accept` in one transaction. **Second documented exception**, same reason
  as `book`: the calendar guards the dates and the booking's state follows from that. Add it to CONVENTIONS.md section 8.
- Declining overlapping requests happens afterwards, each in its own transaction (next section).

**Listeners inside Booking** (`application.listener.BookingRequestsListener`, `@ApplicationModuleListener`)
- On `BookingConfirmed` with `HOST_ACCEPTED` and on `DatesBlocked`: find `REQUESTED` bookings of that listing whose
  period overlaps, call `declineBecauseDatesTaken()` on each, save each. Idempotent.
- Listing listeners gain `ListingBookingTermsChanged` and `ListingSummaryChanged`.

**Scheduled job**: `application.job.BookingRequestExpiryJob`, `@Scheduled(fixedDelayString =
"${app.booking.request-expiry-check:PT1M}")` → `expireOverdue(now)`, each booking in its own transaction. Enable
scheduling once in `shared.infrastructure.config.SchedulingConfig`. Settings: `app.booking.request-response-window`
(`PT24H`), `app.booking.zone` (`Europe/Skopje`).

**API**

| Method and path | Who | Purpose |
|---|---|---|
| `GET /api/v1/car-calendars/{listingId}/unavailable-periods?from&to` | anyone | Grey out days on the car page |
| `POST /api/v1/bookings` | RENTER | Book or request (exists; returns `REQUESTED` or `CONFIRMED`) |
| `POST /api/v1/bookings/{id}/acceptance` | HOST | Accept a request |
| `POST /api/v1/bookings/{id}/decline` | HOST | Decline, body `{ message? }` |
| `POST /api/v1/bookings/{id}/trip-start` | RENTER | Start the trip |
| `POST /api/v1/bookings/{id}/completion` | RENTER | End the trip (was HOST) |
| `GET /api/v1/bookings/mine?role&status` | RENTER, HOST | Trips lists (exists, gains the status filter and `overlapsPendingRequest` for hosts) |
| `GET /api/v1/bookings/{id}` | its renter or host | Trip page (exists) |
| `GET /api/v1/host-calendars/{listingId}?from&to` | HOST, own car | Month view: days with price, bookings, requests, blocks |
| `POST /api/v1/host-calendars/{listingId}/blocks` | HOST, own car | Block, body `{ startDate, endDate, note? }` |
| `POST /api/v1/host-calendars/{listingId}/blocks/{blockId}/removal` | HOST, own car | Unblock |

"Own car" is ownership: `CarCalendar.ensureHostedBy(actor)` (the calendar already keeps the host id), a business rule
like `Listing.ensureOwnedBy`.

Responses (records): `BookingResponse` gains `bookingMode`, `responseDeadline`, `declineReason`, `declineMessage`,
`carName`, `thumbnailUrl`, `city`, `pickupAddress`, `renterFirstName`, `dailyPrice`, `overlapsPendingRequest`.
`HostCalendarResponse { listingId, carName, dailyPrice, bookings[], requests[], blocks[] }`,
`UnavailablePeriodResponse { startDate, endDate }`.

`SecurityConfig`: `GET /api/v1/car-calendars/**` permitAll; `/api/v1/host-calendars/**` HOST;
`trip-start` and `completion` RENTER; `acceptance` and `decline` HOST; `/api/v1/webhooks/**` permitAll.

**Data**: `V1x__booking_requests_trips_blocks.sql`
- `booking.car_calendars`: terms and summary columns.
- `booking.calendar_blocks` (new, with `audit.calendar_blocks_aud`): `id`, `listing_id`, `start_date`, `end_date`,
  `note`, `active`, base columns.
- `booking.bookings`: the new fields; index `(status, response_deadline)` for the job and `(listing_id, status)` for
  overlap lookups.
- Existing calendars get instant / 1 day / 1–30 days until Listing republishes; `seed-demo.sh` republishes its cars.

**Events** (all records in `booking.events`, additive changes only)
`BookingRequested`, `BookingConfirmed` (+ `confirmation`, `carName`, `city`), `BookingDeclined` (+ `reason`,
`message`), `BookingRequestExpired`, `TripStarted`, `BookingCompleted` (+ `hostId`, `carName`), `DatesBlocked`,
`DatesUnblocked`.

### 2.4 Notifications

- New `EmailTemplate` values and `.txt` files: `license-check-retry` (from `LicenseCheckNeedsRetry`, in
  `RenterNotificationsListener`), `booking-requested-host`, `booking-requested-renter`,
  `booking-accepted-renter`, `booking-declined-renter`, `booking-dates-taken-renter`,
  `booking-request-expired-renter`, `booking-request-expired-host`, `trip-started-host`, `booking-completed-host`.
- `BookingNotificationsListener`: one method per recipient and event (existing rule); `BookingConfirmed` picks the
  template from `confirmation`; `BookingDeclined` from `reason`. Emails name the car and city from the event, so the
  module stays stateless. The host's request email links to `/host/trips/{id}`.

---

## 3. Frontend

Rules from the frontend CONVENTIONS.md and the Midnight Pink design system apply throughout: shadcn components from
`src/components/ui` only, React Hook Form + zod + shadcn `Field` for every form, components → hooks → thunks →
server actions, semantic colour classes only, one primary (pink) action per view, sentence case, status always as a
word plus an icon, 375 px first.

**Booking status → badge** (from the design system's status table; one `BookingStatusBadge` in `features/booking`
built on shadcn `Badge`):

| Status | Classes | Icon (lucide) |
|---|---|---|
| Requested ("Pending") | `bg-warning-soft text-warning-soft-foreground` | `Hourglass` |
| Confirmed | `bg-info-soft text-info-soft-foreground` | `CalendarCheck` |
| In progress | `bg-primary-soft text-primary-soft-foreground` | `Car` |
| Completed | `bg-success-soft text-success-soft-foreground` | `CircleCheck` |
| Expired | `bg-neutral-soft text-neutral-soft-foreground` | `Clock` |
| Declined | `bg-destructive-soft text-destructive-soft-foreground` | `CircleX` |
| Blocked (calendar only) | `bg-neutral-soft text-neutral-soft-foreground`, day number struck through | `Ban` |

### 3.1 Screens

**Licence verification** (`/account/verification`, feature `renters`)
- `Card` with the licence status: not verified → "Verify your licence" (primary `Button`), checking or `IN_REVIEW` →
  `Spinner` + "We're still checking your licence", `RETRY_NEEDED` → warning `Alert` with the hint and "Check again",
  verified → success `Alert` with the expiry date. No form to type licence details.
- Start: server action `startLicenseCheck` → open the provider's URL in a `Dialog` (embedded flow) or the same tab;
  on return, poll `GET /renters/me` every few seconds until verified (business hook `useLicenseCheck`).
- Reused as an inline step in checkout (`LicenseCheckCard`).

**Car page booking box** (`/cars/[carId]`, existing `TripBookingCard`)
- Date pickers (shadcn `Calendar` in `Popover`) get `disabled` matchers from `unavailable-periods` (new thunk
  `loadUnavailablePeriods`, kept per car in the `booking` slice), plus the existing notice/min/max rules from zod.
- Price stays client-side: "40 EUR × 3 days" and the total (no quote endpoint).
- Instant cars show the sky `Zap` bolt (`text-highlight`) and "Book instantly"; request cars "Request to book" with
  the muted line "Ana answers within 24 hours".
- The button becomes "Continue", which opens `/checkout/[carId]?start&end`.

**Checkout** (`/checkout/[carId]`, feature `booking`)
- Two columns from `lg` (one on phones): left, the steps as `Card`s: "Your trip" (dates, pick-up city and address
  after booking), "Driver's licence" (`LicenseCheckCard` when not verified); right, the summary `Card` (thumbnail
  `AspectRatio`, car name, `Separator`, price lines, total in `text-price tabular-nums`) with the one primary
  button "Book instantly" or "Send request" (`Spinner` while saving).
- On success → `/trips/[tripId]`; on "dates taken" → error `Alert` and a link back to the car page.

**Trip page, renter** (`/trips/[tripId]`)
- Header: car name, `BookingStatusBadge`, dates. A status `Alert` per state: Requested (warning, deadline),
  Confirmed (info, "You're booked"), Declined (destructive, host's message, or "These dates are no longer available"),
  Expired (neutral), In progress (primary-soft, return day), Completed (success).
- Actions: "Start trip" from the pick-up day, "End trip" from the return day, each confirmed with an `AlertDialog`
  ("Have you picked up the car?" / "Have you returned the car and the keys?"). Before the day the button is disabled
  with the reason under it ("You can start on 5 Mar").
- Mobile: actions in a sticky bottom bar (`h-12` button).

**My trips** (`/trips`)
- `Tabs`: Upcoming, Past. Each trip is a `Card` row: thumbnail, car name, city, dates, total, badge; `Skeleton`s while
  loading; `Empty` with "Find a car" when there is nothing.

**Host trips** (`/host/trips`)
- `Tabs`: Requests (with a count `Badge`), Upcoming, In progress, History. Table on desktop (`Table`), cards on phones.
- A request row: renter first name, car, dates, total, deadline ("Answer by 2 Mar, 10:00"), an "Overlaps with 1 other
  request" warning `Badge` with a `Tooltip` naming the dates, Accept (primary) and Decline (outline).
- Accept opens an `AlertDialog`; when other requests overlap it says "Accepting declines 1 overlapping request".
- Decline opens a `Dialog` with a form (RHF + zod, `Textarea` in `Field`, optional message up to 500 characters).
- `/host/trips/[tripId]`: the same facts as the renter's page from the host's side, no trip actions.

**Host calendar** (`/host/calendar`, feature `booking`, components `HostCalendar*`)
- Layout from `lg`: left a `ScrollArea` list of the host's active cars (`Card` with thumbnail, name, daily price;
  selected one with `ring-primary`), right the month. Below `lg`: a `Select` of cars above the month.
  `?car=<listingId>` selects a car (linked from My cars).
- The month: shadcn `Calendar` (react-day-picker) with `mode="range"`, `numberOfMonths={2}` on desktop and 1 on
  phones, and `modifiers` for `booked`, `inProgress`, `pending`, `blocked`, `past`; `modifiersClassNames` use the
  badge colours above (blocked days struck through, like Airbnb). A custom `DayButton` (react-day-picker's
  `components` prop, still shadcn's `Calendar`) adds the daily price in `text-caption` under the day number.
- Legend under the calendar: one `BookingStatusBadge` per state.
- Selecting days opens the side panel: `Sheet` (right) on desktop, `Drawer` on phones:
  - free days → "Block these days" form (RHF + zod: the range, optional note up to 200 characters), primary "Block";
  - a block → note, "Unblock" (outline, `AlertDialog` to confirm);
  - a booking or request → trip summary with renter, total, badge and a link to `/host/trips/[id]`.
- After a change the month reloads (thunk `loadHostCalendar`), a `sonner` toast confirms ("Blocked 15 to 17 Mar").

**Availability step** (`/host/vehicles/[carId]/setup?step=availability`, feature `listing`)
- A `RadioGroup` "How renters book": "Book instantly (recommended)" with the bolt, "I review each request".

### 3.2 Feature structure

```
features/booking/
  api/          bookingApi.ts (book, accept, decline, startTrip, endTrip, getTrip, myTrips, hostTrips),
                calendarApi.ts (getUnavailablePeriods, getHostCalendar, blockDates, unblockDates)
  models/       Booking.ts (extended), BookingStatus.ts, HostCalendar.ts, UnavailablePeriod.ts, BlockDatesRequest.ts
  schemas/      tripDatesSchema.ts (exists), declineRequestSchema.ts, blockDatesSchema.ts
  store/        bookingSlice.ts (trips by id, lists by tab, unavailable periods by car, host calendar by car+month),
                bookingThunks.ts, bookingSelectors.ts (group trips into tabs, mark overlaps, calendar modifiers)
  hooks/        useTripBooking (exists), useCheckout, useTrip, useMyTrips, useHostTrips, useHostCalendar
  components/   TripBookingCard (exists), CheckoutSummary, TripStatusAlert, TripActions, TripCard, MyTrips,
                HostTripsTabs, RequestRow, DeclineRequestDialog, HostCalendar, HostCalendarCarList,
                HostCalendarDayPanel, BlockDatesForm, BookingStatusBadge
features/renters/
  api/ renterApi.ts (+ startLicenseCheck), hooks/ useLicenseCheck, components/ LicenseCheckCard
features/listing/
  AvailabilityStep (+ booking mode)
```

Pages under `app/` stay thin server components: read params and the session inside `<Suspense>`, render the feature
component.

---

## 4. Build order

Each slice ends with `./mvnw -q compile` (Modulith verification included) on the backend, `npm run lint`,
`npx tsc --noEmit` and `npm run build` on the frontend, a run through `scripts/seed-demo.sh`, and screenshots in
`docs/screenshots/<feature>-v1/`. Commits per slice on a feature branch, merged locally, never pushed.

| # | Slice | Backend | Frontend |
|---|---|---|---|
| 0 | No host licence | Remove the host licence step from Hosts | Remove the wizard step |
| 1 | Booking terms reach Booking | `bookingMode`, extended `CarListed`, two new Listing events, `BookingTerms`/`CarSummary`, server-side term checks | Availability step booking mode |
| 2 | Automatic licence check | Renters port, fake provider, webhook, endpoints, remove staff verification and manual licence entry, seed script | `/account/verification` |
| 3 | Unavailable days + checkout | `unavailable-periods`, `BookingResponse` additions | Car page greyed days, checkout page, trip page (confirmed state) |
| 4 | Requests | `REQUESTED`, accept/decline/expire, overlap decline listener, expiry job, emails | Host trips Requests tab, decline dialog, request states on the trip page |
| 5 | Host calendar | `BlockedPeriod`, block/unblock, host calendar endpoint, `DatesBlocked` decline | `/host/calendar` |
| 6 | The trip | `startTrip`, `complete` by renter, `IN_PROGRESS`, emails | Trip actions, My trips, host In progress/History |
| 7 | Veriff adapter | Real provider behind the port, HMAC check | — |

## 5. Open points

1. **Provider account**: Veriff (or another) needs a contract and keys; until then the fake provider runs everywhere.
   Webhooks need a public URL to reach a laptop (a tunnel) when testing the real provider.
2. **Time zone**: all "today" and deadlines use `app.booking.zone` (`Europe/Skopje`); cars in other zones come later.
3. **Hourly blocks and custom daily prices** (Turo has both): left out; the calendar's `DayButton` already shows the
   price, so custom prices can be added on the same panel later.
4. **Multi-car timeline** (one row per car, like Turo's all-vehicles view): later; one car at a time first.

## Sources

- Turo, Using the calendar: https://help.turo.com/en_us/setting-custom-prices-HJmHSVgNc.md
- Turo, Managing availability: https://help.turo.com/en_us/setting-your-car's-availability-BkpBSVxVq.md
- Turo, Host calendar features: https://turo.com/blog/news/host-calendar-features/
- Turo, Book Instantly will be the standard for all bookings: https://turo.com/blog/news/book-instantly-will-be-the-standard-for-all-bookings/
- Airbnb, Updating your host calendar: https://www.airbnb.com/help/article/447
- Airbnb, Respond to a reservation request: https://www.airbnb.com/help/article/28/respond-to-a-request
- Dribbble, Calendar UX/UI, property management (listing list + month grid with booking bars): https://dribbble.com/shots/27727857-Calendar-UXUI-Property-Management
- Veriff, Driver validation: https://veriff.com/use-cases/driver-validation
- Veriff, Decision webhook: https://devdocs.veriff.com/docs/decision-webhook.md
- Stripe Identity, Supported use cases and locations: https://docs.stripe.com/identity/use-cases
