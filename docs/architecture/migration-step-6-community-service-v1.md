# Migration step 6: the community service (v1, as built)

Plan: `microservices-migration-plan-v1.md`, step 6. Branch `ms/step-6-community-service`, merged into `microservices`
and tagged `ms-step-6-community-service`. The first service with two modules (Messaging and Reviews), a WebSocket and a
scheduled job. It started on an empty database: no data was moved (Marko, 2026-12-09).

## What was built

### Before the move, inside the monolith

- **D4: Reviews keeps its own trip copy.** `BookedTrip` (`reviews.trips`, audited, V17) holds the booking's listing,
  renter, host, car name, return day and status (`BOOKED`, `CANCELLED`, `COMPLETED`, only forward). It is filled by
  `BookingTripCopyListener` from `BookingRequested`, `BookingConfirmed`, `TripEndedEarly` (the day the trip really
  ended wins), `BookingCancelled` and `BookingCompleted`. `ITripDirectory` reads it (`CopiedTripDirectory`), so the
  host check on a renter's reviews (requests included) and the late opening of a review period no longer ask Booking.
  `BookingTripDirectory` is gone and Reviews' allowed dependencies drop `booking`. There is no backfill runner: the
  branch starts fresh.
- **Failed listener entries are sent again without a restart** (platform). `FailedListenersRetryJob`
  (`app.events.retry`, off by default) resubmits failed entries of the deployable's own listeners with a pause that
  doubles from 15 s up to 1 h, at most 10 times. Notifications' listeners are left to their own job. The monolith and
  Community turn it on, with `spring.modulith.events.staleness.processing: PT2M`: an entry whose transaction failed at
  commit stays `PROCESSING` (step 5) and now counts as failed after two minutes. This closes step 5's open item.
  Balances' refund that arrives before its earning was retried and completed without a restart. The staleness check's
  INFO line every 30 s is turned down to WARN.

### The service

- **`contracts/messaging-events`** (`ConversationStarted`, `MessageSent`, `git mv`). No reader outside the service yet.
- **`services/community`** (artifact `carsharing-community`, image `carsharing/community`, port 8084):
  `CommunityServiceApplication`, copies of `com.carsharing.messaging` and `com.carsharing.reviews`, the WebSocket
  starter, `META-INF/spring.factories` for Reviews' ratings fragment, `app.messaging.*`, `app.reviews.*`,
  `owned-modules: messaging, reviews`, the Kafka audit sink. `CORS_ALLOWED_ORIGINS` is set there for the WebSocket
  handshake, which checks the browser's `Origin` itself; the gateway still answers CORS for REST.
- **Database `carsharing_community`** (user `carsharing_community`), two schemas, one Flyway history: V1 platform,
  V2 the messaging baseline, V3 the reviews baseline, V4 Reviews' trip copies (the monolith's V10, V11, V17,
  unedited).
- **Relay topics:** `carsharing.booking.bookings`, `carsharing.media.images`, `carsharing.hosts.host-accounts`
  (`HostPublicProfileChanged`), `carsharing.renters.renter-contacts`, `carsharing.hosts.host-contacts`.
- **Gateway:** route `community-api` (`/api/v1/conversations/**`, `/messaging/**`, `/car-reviews/**`,
  `/renter-reviews/**`, `/trip-reviews/**`, `/admin/trip-reviews/**`, circuit breaker `community`, GET retry) and
  `community-websocket` (`/ws`, which replaces the monolith's WebSocket route). `COMMUNITY_URL`.
- **Monolith:** `app.modules.messaging.enabled: false` and `app.modules.reviews.enabled: false`. No new relay topic:
  nothing left in the monolith listens to Messaging's or Reviews' events (Notifications, their only listener, is a
  service since step 5).
- **Compose:** `community` (8084) and `community-ms` (8094, database `carsharing_ms_community`); both gateways get
  `COMMUNITY_URL`.
- `ReviewPeriodJob` runs under ShedLock (step 3), in the service now.

## Starting it

No cutover: the service started on its empty database and its new consumer group read the five topics from the start.
It rebuilt its copies (names, host photos, trip copies) and opened a conversation per renter and host from the
bookings' history. The burst produced the step-5 race many times (231 listener entries, 48 failed at commit on a
primary key or the one-conversation-per-pair constraint). The retry job resent them all, and every entry completed
within about four minutes. Replayed in parallel, some old notices landed out of order in the conversation (two
cancellations before the bookings they cancel), and the very first booking's notice says "Renter" because the
renter's name arrived after it. Live traffic carries one booking's events in order, so only a replayed history shows
this.

## Deviations from the plan

- **No data copy, no rollback copy-back** (Marko: existing data can be dropped).
- **No backfill runner for D4** (fresh database).
- **The platform retry job and the staleness setting** were added; the plan relied on the registry's restart
  resubmission.
- No Helm chart (Kubernetes is the last step); D5 part two (Redis presence, a broker relay) not done.

## What was verified (Docker Compose, side by side)

- Build and images for all deployables. Modulith verify: the monolith 16 modules, 0 violations; the service
  0 violations (Reviews depends only on `booking :: events`, `hosts`, `renters` and `shared`).
- One whole trip through the gateway (`community-flow.mjs` in the scratchpad), for today with same-day booking and
  return: instant booking, check-in with eight renter photos, trip start, check-out, trip completed. In the
  conversation: the booking, "picked up" and "returned" notices, and a renter message with a photo shown `READY` (Media
  service → Community). Reviews: the renter's review hidden from the host until the host wrote theirs, then
  `PUBLISHED` both ways. The host read the renter's reviews for that booking, which checks the trip copy. The car page
  lists the review.
- Notifications (a service) sent the trip emails and the review emails ("reviewed their trip", "has a new review",
  "Your host reviewed your trip"), from Community's events over Kafka.
- WebSocket through the gateway: CONNECT with a single-use ticket, a push received. After a restart of the community
  container, a new ticket and a reconnect received `MESSAGE_SENT` for the host's next message.
- Staff removal of a review through the gateway (204): the monolith's `audit.staff_actions` has it ("Sam Admin",
  `CHANGE`, `/api/v1/admin/trip-reviews/{bookingId}/car-review/removal`), sent by the service over Kafka.
- ShedLock rows `reviews.ReviewPeriodJob`, `shared.FailedListenersRetryJob`, `shared.ExternalizationResendJob` in the
  service's database. No open publication in any of the four databases, no lag in the three consumer groups.

## Not verified / open

- The double-blind publication by `ReviewPeriodJob` at the end of a period (14 days): the job runs and holds its lock,
  but no period ended during the check.
- Two instances (D5 part two: Redis presence and tickets, a broker relay).
- The finish (removing Messaging and Reviews from the monolith) waits, as for Media and Notifications.
- The frontend was not run against the side-by-side stack; it uses the same paths through the gateway.
