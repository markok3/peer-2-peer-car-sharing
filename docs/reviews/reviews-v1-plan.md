# Reviews v1: plan (trip reviews, double-blind)

Research behind it: `reviews-v1-research.md` (Turo and Airbnb, checked 2026-12-07). Keep later iterations as new
`reviews-v2-...` files.

## 1. What we build

When a trip ends, both sides review each other, like Turo and Airbnb:

- the **renter reviews the car and its host**: overall stars and five category stars (cleanliness, maintenance,
  communication, convenience, accuracy), plus a comment;
- the **host reviews the renter**: overall stars and three category stars (communication, cleanliness, rules
  followed), plus a comment. Optional for the host, as on both platforms.

Rules (each with the platform it comes from):

| Rule | Value | Why |
|---|---|---|
| When | From the moment the trip is completed (the renter ends it) | Marko's idea; both platforms open at the end |
| Period | 14 days, no extensions (`app.reviews.period`) | Airbnb 14, Turo 10 |
| Double-blind | Neither side reads the other's review until both wrote or the period ended; then both are published together | Both platforms |
| Editing | Each side may change its review until publication; final afterwards | Airbnb |
| Comment | Optional for 4–5 stars; required for 1–3 stars, at least 25 characters; at most 1,000 | Turo (25 characters), our limit |
| Overall stars | Their own judgement, not the average of the categories | Airbnb |
| Reply | The host may reply once, publicly, under the renter's review, within 30 days of publication; never edited | Turo |
| Visibility of car reviews | Public on the car page: overall stars, comment, author ("Ana P."), month of the trip, the host's reply. Categories only as averages | Airbnb |
| Rating shown | Car and host averages only from 3 reviews, otherwise "New"; one decimal | Airbnb |
| Visibility of renter reviews | The renter, and a host the renter asks to book or booked; no public renter page | Airbnb |
| Cancelled, declined, expired bookings | Never reviewed | Both platforms |
| Removal | Staff only, with a reason (irrelevant, personal information, offensive, discrimination, extortion, other policy breach); the review stays stored, leaves every average | Both policies; never a hard delete (project rule) |

Not in v1 (named in the research, section 9): reports by users and a staff screen, Turo's automated "host cancelled"
note, All-Star / Superhost badges and ranking by rating, blocking a renter a host rated 3 stars or less, private
notes, renters replying to hosts, translation, ratings on search cards.

## 2. Where reviews live: their own bounded context

Options considered:

1. **Inside Booking.** Booking knows when a trip ends, so it could hold the reviews. But Booking's language is the
   reservation (request, accept, start, end, cancel); a review starts when Booking's work is done and lives on for
   years. Its readers are different (anyone on a car page, hosts deciding on a request), its rules are different (the
   period, the blind reveal, replies, moderation) and it changes for different reasons. Booking is the core domain
   with the strictest consistency rules (calendar, payments); adding reviews would grow its aggregate and its
   module, and every car page would read Booking's tables. Rejected.
2. **Inside Listing (car reviews) and Renters (renter reviews).** Splits one rule in two: the double-blind reveal
   needs both reviews of a trip together, so they would have to coordinate across modules for every review. Listing
   would also start knowing trips. Rejected.
3. **Its own module `reviews`.** Chosen. Reviews are a supporting subdomain with their own ubiquitous language (review
   period, double-blind, publish, reply, removal) and their own lifecycle. This is how DDD literature draws review
   and rating contexts in marketplace examples, and how both Turo and Airbnb present them (a reviews area of their
   own, fed by the trip/stay). It also fits the split-readiness rules: it depends only on Booking's events and open
   host service and on the account modules' open host services, and nothing depends on it except Notifications
   listening to its events. Extracting it later means moving one schema and turning two adapters into REST clients.

### Aggregate boundary

One aggregate **`TripReview` per trip** (id = the booking id) holds both reviews. The invariant that decides the
boundary is the double-blind reveal: "publish both when both are written, or when the period ends". It spans both
reviews, so they must change in one consistency boundary (Vernon's rule: model true invariants in consistency
boundaries). Two aggregates (one per review) would need an eventually consistent saga to reveal them together and
could show one before the other.

Inside it, value objects: `CarReview` (renter's), `RenterReview` (host's), `Reply`, `Removal`. Two flags,
`carReviewShown` and `renterReviewShown`, say whether a review is public right now (published and not removed);
every list and average reads only those, so a removed review leaves the ratings at once.

## 3. How it connects (one hop each, no cycles)

```
booking :: events ──BookingCompleted──▶ reviews ──events──▶ notifications
booking.Trips (open host service) ◀── reviews (ITripDirectory → BookingTripDirectory)
renters.RenterContacts / hosts.HostContacts ◀── reviews (IReviewerDirectory → AccountModulesReviewerDirectory)
```

- `BookingCompleted` opens the period (`BookingTripsListener` → `IReviewPeriodService.tripEnded`, idempotent).
  It closes 14 days after the completion.
- Trips completed before Reviews existed: the first time the trip's review is opened, Reviews asks Booking's open
  host service `booking.Trips` and opens the period counted from the end of the return day, if it is still running
  (same pattern as Favourites' first save).
- Authors' names are copied once when the period opens ("Ana P." for the renter, the host's first name), through
  Renters' and Hosts' open host services. A later name change doesn't rewrite old reviews (as on the platforms).
- A host reading a renter's reviews: Reviews asks `booking.Trips` for the booking and `Trip.ensureHostedBy` checks
  that the caller is its host (Airbnb's rule: only when the renter requests or books with you).
- `ReviewPeriodJob` (every 15 minutes, `app.reviews.period-check`) closes ended periods, each in its own
  transaction, and publishes what was written.

Events (`reviews.events`): `CarReviewSubmitted`, `RenterReviewSubmitted` (first submission, with whether the other
side had written), `TripReviewsPublished` (overall stars of each side or `null`), `CarReviewRemoved`,
`RenterReviewRemoved`. Notifications uses the first three: a nudge to the other side ("write yours to read theirs")
and a "your review is live" email to each side that was reviewed. The trip-completed emails now invite both sides to
review. A later local copy of ratings (search cards) can be built from `TripReviewsPublished` and the removal events.

## 4. API

| Method and path | Who | What |
|---|---|---|
| `GET /api/v1/trip-reviews/{bookingId}` | renter or host of the trip | the trip's reviews as the caller may see them, `canWrite`, `counterpartHasWritten`, `canReply` |
| `GET /api/v1/trip-reviews/to-write` | renter or host | trips the caller still has to review |
| `PUT /api/v1/trip-reviews/{bookingId}/car-review` | RENTER | write or change the review of the car and host |
| `PUT /api/v1/trip-reviews/{bookingId}/renter-review` | HOST | write or change the review of the renter |
| `PUT /api/v1/trip-reviews/{bookingId}/car-review/reply` | HOST | reply once under the published review |
| `GET /api/v1/car-reviews?listingId=&page=&size=` | public | the car's rating, its host's rating, a page of reviews |
| `GET /api/v1/car-reviews/mine` | HOST | the reviews of all the host's cars, with `canReply` |
| `GET /api/v1/car-reviews/mine/rating` | HOST | the host's rating over all their cars (host dashboard) |
| `GET /api/v1/renter-reviews?bookingId=` | HOST of that booking | what hosts said about the booking's renter |
| `GET /api/v1/renter-reviews/mine` | RENTER | what hosts said about me |
| `POST /api/v1/admin/trip-reviews/{bookingId}/car-review/removal`, `.../renter-review/removal` | STAFF | take a review down with a reason |

## 5. Data

Schema `reviews`, table `reviews.trip_reviews` (one row per trip, the reviews' columns NULL until written) and
`reviews.trip_reviews_aud` (Envers). Migration `V95__reviews_trip_reviews.sql`; versions V95–V99 are Reviews'
(V90–V94 are taken by the host dashboard, V49/V80/V81 by payments). Partial indexes for the shown reviews per car,
host and renter, and for open periods.

## 6. Frontend

- **Trip page** (renter and host): a "Reviews" card once the trip is completed: the form (stars per category with a
  shadcn `ToggleGroup` of stars, comment; React Hook Form + zod mirroring the backend rules), then "waiting for the
  other side until …", then both published reviews and, for the host, the reply form.
- **Car page**: a reviews section with the car's rating (or "New"), category averages, the host's rating, the
  reviews with the host's replies, and "Show more".
- **Host trip page** for requests and trips: what other hosts said about the renter.
- **Host portal `/host/reviews`**: the reviews of all the host's cars with their rating and reply buttons.
