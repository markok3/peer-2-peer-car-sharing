# Host dashboard v1: research and plan (Dashboard and Performance tabs)

Status: built (backend `booking` and `balances`, frontend feature `dashboard`). Later iterations go into new
`host-dashboard-v2-...` files; this one stays as it is.

## 1. The question

The host portal has two tabs that were placeholders: **Dashboard** (`/host`) and **Performance** (`/host/performance`).
What belongs on each, and how do the big marketplaces split it?

Short answer, and the rule this plan follows:

- **Dashboard = what needs doing now.** Open it in the morning and know what to act on today: requests waiting for an
  answer, unread messages, cars going out and coming back, money on its way, cars that need attention.
- **Performance = how the business is going over time.** Earnings by month and by car, how full each car's calendar
  is, how reliable the host is, how many trips ended, later ratings and views.

## 2. What others do

### Turo (car sharing, closest to us)

- The host side ("Host mode") is split into **Vehicles**, **Locations** and **Business**. Business holds
  **Performance** (host metrics and All-Star Host status) and **Earnings**
  ([Turo help: Host mode](https://help.turo.com/en_us/navigating-host-tools-and-metrics-H1pSVlEq.md)).
- **Earnings:** year to date, broken down by year or by vehicle, transaction history, a yearly tax summary
  ([Turo help: Viewing your earnings](https://help.turo.com/en_us/viewing-your-earnings-HyFwSVeNq.md)); the original
  Host Hub compared earnings by month and by car
  ([Turo blog: Introducing the Host Hub](https://turo.com/blog/news/introducing-the-host-hub/)).
- **Host metrics:** the 2017 Host Hub tracked acceptance rate, five-star percentage and commitment rate (trips not
  cancelled by the host). All-Star Host started in 2019 with 90 % five-star trips, 95 % commitment, 90 % acceptance,
  95 % response rate and 10+ trips a year. Since October 2024 Turo dropped acceptance and response rates (all trips are
  instant there) and uses: 85 %+ five-star trips, 80 %+ five-star maintenance and cleanliness, a cancellation rate of
  3 % or lower and 20+ trips, checked every quarter over the last 365 days
  ([Turo: All-Star Host](https://turo.com/blog/news/all-star-host/),
  [Turo help: All-Star Host program](https://help.turo.com/en_us/all-star-host-program-r18TBExV5.md)).
- Turo shows no utilization figure that we could find; the vehicle view lists each car's past and upcoming trips.

### Getaround

- Owners see earnings in the owner dashboard (the share Getaround keeps is shown only there), daily reports and fleet
  insights; "Power Hosts" (two or more cars) get demand heat maps
  ([Auto Rental News](https://www.autorentalnews.com/news/getaround-launches-power-host-program-for-fleet-owners),
  [Millennial Money review](https://millennialmoney.com/getaround-review)). Public documentation is thin; third-party
  tools (FleetLobby, FleetDog) exist because hosts want more reporting than the platforms give.

### Airbnb (the reference for the split)

- **Today tab:** the first screen in the app; pending booking requests and inquiries, and today's and upcoming stays at
  a glance ([Airbnb: new hosting tools](https://www.airbnb.com/resources/hosting-homes/a/new-hosting-tools-to-help-grow-your-business-738),
  [Airbnb 2021 release](https://www.airbnb.com/release/2021-winter)). Hosts asked for check-ins, check-outs and ongoing
  stays to be separate groups rather than one count
  ([community thread](https://community.withairbnb.com/t5/Support-with-your-bookings/The-New-quot-Today-quot-Tab-Feedback/m-p/2112224)).
- **Insights / Performance:** Conversion (first-page search impressions, search-to-listing, listing-to-booking),
  Occupancy & rates, Quality (ratings), Hosting progress; a separate **Earnings dashboard** with reservations, nights
  booked, occupancy rate and average length of stay; data refreshed within 24 hours
  ([Airbnb help: track your hosting performance](https://www.airbnb.com/help/article/2500),
  [Airbnb: earnings dashboard](https://www.airbnb.com/resources/hosting-homes/a/earnings-dashboard-a-better-look-at-your-bottom-line-675)).

### What we take from them

| Idea | From | Where it goes |
|---|---|---|
| Action list first: requests, messages, today's pick-ups and returns | Airbnb Today | Dashboard |
| Pick-ups and returns as separate groups per day | Airbnb hosts' feedback | Dashboard |
| Earnings by month and by car | Turo Host Hub | Performance |
| Occupancy (we say **utilization**: booked days ÷ bookable days) | Airbnb | Performance (and one tile on the Dashboard) |
| Reliability over the last 365 days: acceptance, response, cancellation | Turo (old and new All-Star) | Performance |
| Goals next to each rate (e.g. cancellations ≤ 3 %) | Turo All-Star | Performance |
| Ratings | Turo, Airbnb | Performance, once the reviews module exists (placeholder now) |
| Views and conversion | Airbnb | Later (we record no listing views yet) |

## 3. The Dashboard tab (`/host`)

Order on the page:

1. **Headline row** (four tiles): earned this month (vs last month), trips this month, utilization in the last 30
   days, rating (placeholder until reviews). Each links to Performance or Earnings.
2. **Needs your attention:** one list (shadcn `Item`s), each row with a link, most urgent first:
   - requests waiting for an answer (count, and the earliest deadline),
   - unread messages,
   - host setup not finished (Hosts' `missingForActivation`), payout account not ready,
   - cars whose setup isn't finished, paused cars, cars with open damage reports.
   Empty: "You're all caught up".
3. **Today and the next 7 days:** pick-ups and returns grouped by day ("Today", "Tomorrow", "Fri 11 Dec"), each with
   the car, the renter's first name, a Pick-up / Return badge and a link to the trip. Trips under way are listed too.
4. **Money:** pending, available, the latest payout and the payout account's state, linking to Settings → Payouts.
5. **Your cars:** each car with its status badge, its next trip and open damage, linking to its calendar.

Data: no new backend endpoint. The frontend's server action fans out on the server (one call from the browser) over
what already exists: `GET /bookings/mine?role=HOST`, `/listings/mine`, `/hosts/me`, `/balances/me`,
`/balances/me/payouts`, `/balances/me/payout-account`, the public `/car-damages?listingId=` per car, plus the two
new Performance endpoints for the headline. Unread messages come from the messaging store that is already live on
every page. Each part may fail on its own (a module not switched on, a 404): the rest still shows.

Why not a backend "dashboard" module: it would depend on Booking, Listing, Hosts, Balances, Inspections and Messaging
at once and answer by calling all of them, which is exactly the chain of queries the project rules forbid (one hop
only). The frontend's server is the backend-for-frontend; each module answers from its own data.

## 4. The Performance tab (`/host/performance`)

- **Period:** last 3, 6 or 12 months (shadcn `ToggleGroup`), whole calendar months, the current month to date.
- **Tiles:** earned, trips completed, utilization, average daily rate (booking value ÷ booked days).
- **Earnings by month:** bar chart (shadcn `Chart`, Recharts), what the host earned (net, after the platform fee and
  refunds), from Balances.
- **Utilization by month:** bar chart of booked days and line of utilization, from Booking.
- **Reliability (last 365 days):** acceptance rate, response rate, typical response time, host cancellation rate, each
  with a `Progress` bar and a goal (acceptance ≥ 90 %, response ≥ 95 %, cancellations ≤ 3 %, after Turo's
  All-Star thresholds). The goals are guidance for the host; nothing in the platform enforces them yet.
- **Trips:** completed, in progress, upcoming, cancelled by you, cancelled by renters, declined, expired.
- **By car:** a table (shadcn `Table`): trips, booked days, utilization, average daily rate, earned.
- **Ratings:** a placeholder card until the reviews module answers a host's average rating.

## 5. Definitions (the ubiquitous language of the numbers)

All of them are decided in the domain (`booking.domain.model.HostTrackRecord`, `balances.domain.model.EarningsHistory`),
not in services or the frontend.

| Number | Definition | Owner |
|---|---|---|
| **Trip** | A booking that held the car's days: confirmed, in progress or completed. | Booking |
| **Booked days** | Days of trips inside the range (`[pick-up, return)`, as trips are priced). | Booking |
| **Bookable days** | Days in the range from the day the car's calendar opened, minus days the host blocked (active blocks). Paused periods are not known to Booking (no history), so they count as bookable. | Booking |
| **Utilization** | Booked days ÷ bookable days, at most 100 %; none when nothing was bookable. | Booking |
| **Booking value** | Sum of the daily price × booked days inside the range (what renters pay, before the platform fee). | Booking |
| **Average daily rate** | Booking value ÷ booked days. | Booking |
| **Acceptance rate** | Of the requests placed in the last 365 days that ended: accepted ÷ (accepted + declined by the host + expired). Requests declined automatically because the dates were taken are left out. Instant bookings are not requests. | Booking |
| **Response rate** | (accepted + declined by the host) ÷ (accepted + declined by the host + expired). | Booking |
| **Response time** | Median time from a request to the host's answer (`answeredAt`, new in V90; earlier answers have none). | Booking |
| **Cancellation rate** | Bookings the host cancelled ÷ bookings that were ever confirmed, placed in the last 365 days. | Booking |
| **Earned** | The host's share of a trip after the platform fee and refunds (`HostEarning.remainingNetMinor`), counted in the month of the pick-up day. Fully refunded trips earn nothing and don't count as earning trips. | Balances |

## 6. Backend changes

- **Booking:** `Booking.answeredAt` (set by `accept` and by `decline` from the host; migration V90, also in
  `bookings_aud`). New value object `HostTrackRecord` (months, cars, trip counts, reliability, last 30 days) built from
  the host's bookings and car calendars. `IHostPerformanceService` → `GET /api/v1/host-performance?months=` (HOST,
  1–24 months, default 12). Same repositories as everything else (no CQRS, no read model).
- **Balances:** value object `EarningsHistory` (months, cars, this month, last month) built from the host's earnings.
  `GET /api/v1/balances/me/earnings-history?months=` (HOST, same range).
- No new module, no new dependency between modules, no new events.

## 7. Later (v2 ideas)

- **Ratings** on both tabs once reviews land (average, count, five-star share, latest reviews).
- **Listing views and conversion:** Listing would count car-page views per car and day (its own table), then
  views → booking requests. Needs care with bots and the host's own previews.
- **Paused periods** in utilization: Booking would keep when a calendar was closed and reopened.
- Earnings export (CSV) and a yearly summary for taxes, like Turo.
