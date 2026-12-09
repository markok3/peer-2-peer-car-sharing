# Migration step 7: the support service (v1, as built)

Plan: `microservices-migration-plan-v1.md`, step 7. Branch `ms/step-7-support-service`, merged into `microservices`
and tagged `ms-step-7-support-service`. The first service-to-service HTTP call (with a service identity, a circuit
breaker and a fallback), and the staff audit log moved out of the monolith. Support started on an empty database: no
data was moved (Marko, 2026-12-09).

## What was built

### Before the move, inside the monolith

- **D4: Support keeps its own trip copy.** `KnownTrip` (`support.trips`, audited, V18) holds the booking's renter,
  host, car name, days and status in Booking's words (`KnownTripStatus`: requested, confirmed, in progress, then
  completed, cancelled, declined or expired; only forward). `BookingTripsListener` fills it from `BookingRequested`,
  `BookingConfirmed`, `BookingDeclined`, `BookingRequestExpired`, `TripStarted`, `BookingCancelled`, `TripEndedEarly`
  (the day the trip really ended wins) and `BookingCompleted` (no dates: waits for the retry if it arrives first).
  `ITripDirectory` reads it (`CopiedTripDirectory`), for a case's trip and the housekeeping job's priority check.
  `BookingTripDirectory` is gone and Support depends on `booking :: events` only. No backfill (fresh database).
- **Listing answers over HTTP.** `InternalListedCarsController`: `GET /internal/v1/listed-cars/{listingId}`, through
  the open host service `ListedCars.carOnRecord`, 404 when there is no such listing. The answer is Listing's
  published language (`ListedCarSnapshot`).
- **D13: service identity.** The Keycloak realm `services` (`scripts/keycloak-services-realm.sh` for a running
  Keycloak, `deploy/compose/keycloak/realms/services-realm.json` for a fresh import) with one confidential client per
  caller (today `carsharing-support`, client credentials only, an audience mapper adding `carsharing-internal`). The
  platform's new `internalCallsFilterChain` (order 1, `/internal/**`) accepts only those tokens. The user chain does not
  trust the realm, so a service token can't call `/api/**`.
- **`contracts/balances-events`** (`git mv` of `com.carsharing.balances.events`): Support follows `PayoutFailed`.

### The service

- **`services/support`** (artifact `carsharing-support`, image `carsharing/support`, port 8086, side by side 8096):
  `SupportServiceApplication`, a copy of `com.carsharing.support`, its own `application.yml`.
- **Database `carsharing_support`**: V1 platform (the template, whose `audit.staff_actions` is already append-only),
  V2 the support baseline, V3 Support's trip copies (the monolith's V12 and V18, unedited).
- **Relay topics:** bookings, media images, renter and host accounts, renter and host contacts, trip payments, claim
  charges, security deposits, payouts, damage claims and `carsharing.audit.staff-actions`. Every event Support listens
  to was already externalized.
- **Listing over HTTP** (`support.infrastructure.listing`, only in the service's copy; the monolith's switched-off copy
  keeps the in-process `ListingCarDirectory` for a rollback):
  - `ListedCarsClient` (`@HttpExchange`) reads only the fields Support needs (listing id, car name, host, status),
    so Listing may add fields;
  - `ListingClientConfig` imports it as the HTTP service group `listing` (`spring.http.serviceclient.listing`:
    `LISTING_URL`, connect and read timeout 500 ms) and adds the client-credentials token. The token is fetched for the
    service itself, not per user, so it works in listeners and jobs too;
  - `HttpCarDirectory`: a Resilience4j retry (one more try after a timeout or a 5xx) around the circuit breaker
    `listing` (half of the last 10 calls, at least 5, open for 30 s). A 404 is an answer, not a failure.
- **The fallback, as built:** a case already open never asks Listing. It shows the car as it was when the case was
  opened (`CaseListing`), so case views keep working while Listing is down. The one place that asks is opening a case
  about a car, which must check that the car exists and, for a host, that it is theirs. There Support answers 503
  "Car details are unavailable right now. Try again in a minute." and does not guess. This is narrower than the plan's
  wording ("the case view shows car details unavailable"): nothing in a view needs Listing.
- **The staff audit log moves to Support (D10):** the support service's sink is `jpa` (its own staff actions straight
  into `audit.staff_actions`, the others' from the topic through `StaffActionsFromServices`). The monolith's sink is
  now `kafka`, like Media's and Community's, and its relay no longer reads the topic. The gateway routes
  `/api/v1/admin/audit-log` to Support.
- **Gateway:** route `support-api` (`/api/v1/support/**`, `/api/v1/admin/support/**`, `/api/v1/admin/audit-log`,
  circuit breaker `support`, GET retry), `SUPPORT_URL`.
- **Monolith:** `app.modules.support.enabled: false`; audit sink `kafka`; inbound topics only `carsharing.media.images`.
- **Compose:** `support` (8086) and `support-ms` (8096, database `carsharing_ms_support`, `LISTING_URL` the
  monolith); both gateways get `SUPPORT_URL`.
- `CaseHousekeepingJob` runs under ShedLock in the service.
- `/actuator/circuitbreakers` and `/actuator/circuitbreakerevents` are let through by the platform's `SecurityConfig`
  (exposed only where a service turns them on; the gateway never routes `/actuator`).

## Memory on the side-by-side stack

With the seventh JVM the side-by-side stack and main's stack together went past Docker Desktop's 7.6 GB: the kernel
killed side-by-side Kafka and the monolith, and once main's Keycloak and Kafka. All came back by themselves
(`restart: unless-stopped`), and main's Keycloak answered again at once. Each JVM used `MaxRAMPercentage=75` of the
whole Docker machine because the containers had no limit. The side-by-side apps now have `mem_limit` (gateway 640 MB,
monolith 1.25 GB, the services 900 MB each). The side-by-side Grafana and kafka-ui were stopped for the rest of the
check. Since then nothing has been killed. More memory for Docker Desktop (or limits in `docker-compose.apps.yml` too)
is worth it before step 8.

## Deviations from the plan

- **No data copy, no rollback copy-back** (Marko). The monolith's own audit entries from before the switch stay in its
  `audit.staff_actions`; Support's log starts with the entries on the topic (the services' and, from the switch, the
  monolith's).
- **No backfill for D4** (fresh database).
- **The fallback** is a 503 when opening a case about a car (see above), not a degraded case view.
- **Internal cases** were checked by putting a `TripPaymentRefundFailed` and a `PayoutFailed` on their topics by hand
  (twice each, exactly as Payments and Balances publish them): the fake providers never fail.
- **Account standing** was checked with a suspension and reinstatement (the same path as a termination: the account
  event, the standing, the case marked), so the side-by-side renter stays usable.

## What was verified (Docker Compose, side by side)

- Build, images, Modulith verify: the monolith 16 modules, 0 violations; the service 0 violations (Support depends on
  events only).
- **Through the gateway:** the renter opened a case about their trip (the trip from Support's copy); the host opened
  a case about their own car (201: Support asked Listing with its service token); the agent replied and the case went
  `PENDING`; Notifications sent "We got your request" to both and "Support replied" to the renter.
- **Audit log:** the supervisor's `GET /admin/audit-log` (routed to Support) lists the agent's actions, recorded in
  Support, and a staff search in the monolith with `X-Support-Case`, which came over Kafka with the case id.
- **Internal cases:** one `PAYMENTS` case about the renter ("Refund failed: 45.00 EUR") and one `PAYOUTS` case about
  the host ("Payout failed: 120.00 EUR"); the duplicate records opened nothing more.
- **Standing:** suspending the renter in the monolith marked their open case `SUSPENDED` with a system line;
  reinstating cleared it.
- **Monolith stopped:** the renter's and the host's cases and the staff view still opened, with the trip and the car.
  New cases about a car answered 503 (about 700 ms, then 300 ms, with the retry). After the third request the breaker
  was `OPEN` in `/actuator/circuitbreakers` and the 503 came at once (30–40 ms). The staff queue and the audit log
  still answered. With the monolith back, the breaker went half-open by itself and the next cases about a car were
  created (`CLOSED`).
- **`/internal`:** a service token gets 200 from the monolith, a host's token 401, no token 401, a service token on
  `/api/**` 401, and the gateway answers 404 for `/internal/**`.
- ShedLock rows `support.CaseHousekeepingJob`, `shared.FailedListenersRetryJob`, `shared.ExternalizationResendJob`.
  The first start replayed every topic with the usual races on the first copies; the retry job sent them again and
  every entry completed. At the end: no open publication in the five databases, no lag in the support, community and
  notifications groups.
- The monolith's consumer group still shows lag on `carsharing.audit.staff-actions`: it no longer reads that topic,
  and Kafka keeps the old group offsets. Harmless.

## Not verified / open

- The overdue-reply emails to agents and the urgent alert need `SUPPORT_ALERTS_EMAIL` and time; not driven.
- Claims' case lines (claims v2/v3) were not driven again: no claims on the fresh database.
- The staff console against the side-by-side stack (same paths through the gateway).
- The finish (removing Support from the monolith) waits, as for the earlier services.
- `GET /api/v1/bookings` (no such endpoint) answers 500 instead of 405 in the monolith: the global handler doesn't map
  `HttpRequestMethodNotSupportedException`. Found in passing; not changed here.
