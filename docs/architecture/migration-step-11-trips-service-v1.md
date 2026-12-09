# Migration step 11: the monolith becomes the Trips service (v1, as built)

Plan: `microservices-migration-plan-v1.md`, step 11. Branch `ms/step-11-trips-service`, merged into `microservices`
and tagged `ms-step-11-trips-service`.

What was left of the monolith is named for what it is: the Trips service, the core that grouping v2 keeps together
because its modules call each other on write paths. Booking, Payments, Trip inspections, Damage claims and Balances
(step 8 was skipped, D17). The step also removed the code of every module that had already become a service, which
the plan left to a "finish" after each step's soak. There is no catch-all route any more: every service names its
paths at the gateway.

## What was built

### The extracted modules leave the monolith

- `git rm` of the code of renters, hosts, listing, favourites, vehiclecatalog, media, notifications, messaging, reviews
  and support, with their resources (email and SMS templates, the curated vehicle catalog, `META-INF/spring.factories`
  for Listing's repository fragment), their Flyway folders, the login classes (`ILoginAccounts` and friends, now only in
  the accounts service) and Balances' in-process `PayoutReadinessForHosts` (Accounts asks over HTTP since step 10).
- `ICarCalendarService` no longer extends `listing.ListingAvailability` (Listing is not in this deployable any more);
  it declares `unavailableListingIds(...)` itself, which `InternalCarAvailabilityController` answers the catalog with.
  Booking's `allowedDependencies` drop `listing`, Balances' drop `hosts`.
- Dependencies the deployable no longer needs are gone from its pom: WebSocket, mail, the AWS S3 SDK, Thumbnailator,
  the ImageIO plugins and the event contracts of Messaging, Reviews and Support.
- `application.yml` lost the configuration of the departed modules (mail, Keycloak admin clients, the module switches,
  short-retention and compacted topics). `owned-modules: booking,payments,inspections,claims,balances`.
- **Old schemas are archived, not dropped:** `shared/V19__retire_extracted_module_schemas.sql` renames each of the nine
  departed schemas that exists to `retired_<module>` (a fresh database has none). Their tables and history stay in the
  database as the plan asks; nothing maps to them. Flyway runs with `ignore-migration-patterns: "*:missing"`, because
  the departed baselines (V2 renters, V3 hosts, ...) are applied in an old database but no longer on the classpath.

### The Trips service

- `git mv monolith services/trips`, `CarSharingApplication` → `TripsApplication`, artifact `carsharing-trips`, Jib image
  `carsharing/trips`, port 8081 as before. `spring.application.name: trips`, so the relay's consumer group is
  `carsharing-trips` (see the upgrade recipe below). `.env.local` is read from the repository root or next to
  `services/trips/pom.xml`.
- Its database is the monolith's (`carsharing` in a deployment, `carsharing_ms_s1` side by side).
- Compose: `trips` / `trips-ms` (`car-sharing-trips`, `car-sharing-ms-trips`) with a healthcheck, `TRIPS_URL` for the
  gateway, `BOOKING_URL` (catalog) and `BALANCES_URL` (accounts) pointing at it; no mail or S3 settings any more.

### Gateway without a catch-all

The route `monolith-api` (`/api/v1/** → MONOLITH_URL`) became `trips-api` (`TRIPS_URL`, circuit breaker `trips`) with
explicit paths:

`/api/v1/bookings(/**)`, `/car-calendars/**`, `/host-calendars/**`, `/host-performance(/**)`, `/trip-inspections/**`,
`/car-damages(/**)`, `/payments/**`, `/claims(/**)`, `/balances/**`, `/admin/bookings(/**)`, `/admin/claims(/**)`,
`/admin/trip-payments(/**)`, `/admin/trip-deposits/**`, `/admin/balances/**`, `/admin/trip-inspections/**`,
`/admin/car-damages`, `/webhooks/payments`, `/webhooks/payout-accounts`.

The list was taken from the controllers' mappings (plan risk R10). A path no service names is now a 404 at the gateway;
`/internal/**` stays a 404 too. `trips-api-docs` serves the Trips service's Swagger UI.

### Keep-alive between the gateway and the services

The from-scratch run showed random 503s: the gateway's Reactor Netty pool keeps idle connections forever, Tomcat closes
them after 20 s (its default), and a request sent on a just-closed connection failed with "Connection prematurely
closed BEFORE response". Support's call to the catalog (the JDK HTTP client keeps connections 30 s) failed the same
way ("closed" while reading the body). Every service now sets `server.tomcat.keep-alive-timeout: 60s`, and the gateway
drops pooled connections after 15 s idle (`spring.cloud.gateway.server.webflux.httpclient.pool.max-idle-time`).
Afterwards, calls after 25-second idle gaps answered without a single closed connection.

## Deviations from the plan

- **The finish of every extracted module happened here, without the week of soak per step.** The plan removes a
  module's code from the monolith a while after its service took over. On a branch that starts from a fresh database
  and has no production traffic, the soak had nothing to observe; the rollback for each module is its step tag
  (`ms-step-N-...`), which still has the switched-off code.
- **Helm is not part of this step's check.** The plan verifies `helm install` from scratch; Kubernetes is the last step
  (Marko, 2026-12-09). `deploy/k8s` still names the monolith; step 12 renames its chart to Trips and adds the others.
- **Upgrading an existing deployment needs the consumer group carried over.** The new group `carsharing-trips` would
  start at the earliest offsets. The inbox drops what the monolith's group already relayed, but the account and contact
  topics also hold the monolith's own old events (from before step 10), which were never in its inbox: replayed, an old
  `RenterTerminated` would end trips again. With the old monolith stopped and its group without lag:

  ```
  kafka-consumer-groups.sh --bootstrap-server <kafka> --describe --group carsharing-monolith    # LAG 0 everywhere
  kafka-consumer-groups.sh --bootstrap-server <kafka> --group carsharing-trips --reset-offsets --to-latest \
    --topic <each topic in app.events.inbound.topics> --execute
  ```

  then start Trips. On a fresh Kafka (this branch's case) nothing is needed: there are no old events.
- **`Balances` stays in Trips** (D17), so `owned-modules` lists five modules, not the plan's four.

## What was verified (Docker Compose, side by side, from scratch)

Build: `./mvnw -DskipTests package` and all images. Modulith verification of Trips: 5 business modules plus `shared`
(the other packages are event contracts only), no violations.

The whole side-by-side stack was taken down, the Kafka volume removed and every `carsharing_ms_*` database dropped and
created again; then all eight deployables started on empty databases and an empty Kafka.

- `seed-demo.sh` through the gateway: renters and hosts opened in Accounts, hosts onboarded (payout readiness asked of
  Trips over HTTP), ten cars listed in the catalog with photos from Media, Booking's ten calendars filled over Kafka.
  The first run stopped once at publishing a car whose second photo the catalog had not yet seen as processed (the
  seed retries 15 seconds); arranging the photos again published it and a second run of the seed passed. It is the
  known race between the upload and Media's `ImageProcessed`, not a step-11 change.
- One whole trip through the gateway: search with dates (Booking asked by the catalog), card setup, hold, instant
  booking, check-in and check-out with eight photos each, trip ended, chat with a photo, both reviews published.
- Support: the renter's case about the trip (Support's trip copy), the host's case about a car (Support asks the
  catalog over `/internal`), an agent's reply, the supervisor's audit log with the actions of Trips and Support.
- Accounts: name, password, email and phone changes with every copy following; a new renter booked, opened a case and
  was terminated: the trip was cancelled by support (`ACCOUNT_RESTRICTED`), the case shows `TERMINATED`; a host
  suspended and reinstated toggled the catalog's host copy.
- Gateway: an unknown path answers 404, `/internal/**` 404, a forged token 401.
- End state: no open event publications in any of the seven databases, no consumer lag on `kafka-ms`.

Seen along the way, not changed:

- The laptop was heavily loaded (Docker's VM at 3–4 cores with a game running, load average 14, 8 GB of the VM's 10 GB
  used). Under that load the catalog's 300 ms question to Booking timed out on some searches, which then answered with
  `datesChecked: false` as designed (D2), and a support case opened 0.4 s after a booking found no trip copy yet
  (Support learns of trips from Booking's events; it had the copy a moment later). The flows wait for both.
- A request without a required query parameter (for example `unavailable-periods` without `from`) answers 500 instead
  of 400: the shared `GlobalExceptionHandler` has no handler for `MissingServletRequestParameterException`. Same on main.

## Open

- Step 12: Kubernetes (charts for every service, Trips instead of the monolith).
- A 400 for missing request parameters in the shared exception handler.
- Redis for the wrong-password throttle before Accounts gets a second replica; Community is still one instance (D5).
