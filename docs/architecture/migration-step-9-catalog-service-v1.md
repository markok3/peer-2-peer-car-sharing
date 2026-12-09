# Migration step 9: the catalog service (v1, as built)

Plan: `microservices-migration-plan-v1.md`, step 9. Branch `ms/step-9-catalog-service`, merged into `microservices`
and tagged `ms-step-9-catalog-service`. Step 8 (Balances as its own service) was skipped, as the plan says to do by
default (D17): Balances stays with Trips in the monolith.

Listing, Favourites and the vehicle catalog run in their own service. Search is the one hot path that crosses a
service line: a search with dates asks Booking which cars are taken (D2). The catalog started on an empty database:
no data was moved (Marko, 2026-12-09).

## What was built

### Before the move, inside the monolith (D2)

- **`ListingAvailability` stays one batched question per search** (it already was: one call with all the hits' ids,
  not one per car). Its javadoc now says it may fail with `ServiceUnavailableException`.
- **Booking answers it over HTTP:** `InternalCarAvailabilityController`, `POST /internal/v1/car-availability`
  `{listingIds (at most 1000), startDate, endDate}` → `{unavailableListingIds}`, through `ICarCalendarService`
  (which implements the port in-process). A POST only because the list can be long; it changes nothing. Behind the
  platform's `/internal/**` chain (service tokens of the `services` realm only, D13).
- **The fallback lives in Listing:** when the port throws `ServiceUnavailableException`, `ListingServiceImpl.search`
  logs a warning and returns every hit with `datesChecked: false` (`ListingMatch.datesUnchecked()`, a new field on
  `ListingSearchResultResponse`, `true` otherwise). Booking still checks the dates when the trip is paid for and
  booked, so nothing taken can be booked.

### The service

- **`services/catalog`** (artifact `carsharing-catalog`, image `carsharing/catalog`, port 8088, side by side 8098):
  `CatalogServiceApplication`, copies of `com.carsharing.listing`, `favourites` and `vehiclecatalog`, the curated
  vehicle CSVs, `META-INF/spring.factories` (Listing's `ListingCityCountsImpl` fragment).
- **Database `carsharing_catalog`**: V1 platform (template), V2 the listing baseline, V3 the favourites baseline (the
  monolith's V4 and V9, unedited). The vehicle catalog has no tables.
- **Relay topics:** `carsharing.hosts.host-accounts` (who may list, the hosts' public profiles) and
  `carsharing.media.images` (car and host photos). Favourites follows Listing in-process. The catalog publishes
  `carsharing.listing.listings` (all of Listing's events that others follow were already externalized).
- **Booking over HTTP** (`listing.infrastructure.booking`, only in the service's copy): `CarAvailabilityClient`
  (`@HttpExchange`), `BookingClientConfig` (HTTP service group `booking`, `BOOKING_URL`, connect and read timeout
  300 ms, the client-credentials token of `carsharing-catalog`), `HttpListingAvailability`: the circuit breaker
  `booking` (half of the last 20 calls, at least 10, open for 15 s), **no retry** on the hot path. A timeout, a 5xx or
  an open breaker becomes `ServiceUnavailableException`, so the search answers without the date filter.
- **Listing answers Support** on `/internal/v1/listed-cars/{id}` from the catalog now: in Compose only
  `LISTING_URL` of the support service changed (to the catalog). No code change: a one-hop port moved with its owner.
- **Keycloak:** the client `carsharing-catalog` in the `services` realm (script and realm file).
- **Gateway:** route `catalog-api` (`/api/v1/listings`, `/api/v1/listings/**`, `/api/v1/admin/listings/**`,
  `/api/v1/favourites/**`, `/api/v1/vehicle-catalog/**`, circuit breaker `catalog`, GET retry), `CATALOG_URL`.
- **Monolith:** `app.modules.listing|favourites|vehiclecatalog.enabled: false`; the relay reads
  `carsharing.listing.listings` (Booking's `CarCalendar` and its other listing copies keep their listeners). Its
  consumer group had no offsets on that topic, so it read it from the start: the monolith's own earlier Listing
  events once more, which Booking's listeners take as repeats (no open publication, no error).
- **Staff actions** on cars (`/api/v1/admin/listings`) go over Kafka to the support service's audit log (sink `kafka`).
- **Compose:** `catalog` (8088) and `catalog-ms` (8098, `carsharing_ms_catalog`, `BOOKING_URL` the monolith, 900 MB
  limit); the gateways get `CATALOG_URL`; the init script creates `carsharing_catalog`.
- `replicas: 2` and the HPA belong to the Kubernetes step (12). The catalog has no jobs of its own;
  `ExternalizationResendJob` and `FailedListenersRetryJob` run under ShedLock.

## Deviations from the plan

- **No data migration and no rollback copy-back** (Marko, 2026-12-09): the catalog started empty, so the cars listed
  before the step are not in it. Booking still has their calendars and bookings; they no longer show in search. The
  demo data was seeded again through the catalog (`scripts/seed-demo.sh`: six cars).
- **"The same results as before for the seed data"** could therefore not be compared on the same rows: before the
  step the side-by-side database had three seed runs (18 cars), afterwards one (6 cars). The same cities, makes and
  order came back; the date filter was checked directly (below).
- **The fallback answers with the hits rather than an error**, as planned; only the new field tells the frontend.
  The frontend does not read it yet (see open items).

## What was verified (Docker Compose, side by side)

- Build, images, Modulith verify: the monolith 16 modules, 0 violations; the catalog 0 violations (`listing` depends
  on `hosts` and `media` events, `favourites` on `listing`, `vehiclecatalog` on nothing).
- The catalog migrated V1–V3 and replayed the host and media topics (the usual first-copy races, sent again by the
  retry job; every entry completed).
- **Seed through the gateway:** six cars listed in the catalog; Booking's calendars for all six arrived over Kafka
  with their prices.
- **Vehicle catalog:** model years, 58 makes for 2022, 30 Toyota models, a VIN decoded (vPIC answered).
- **Favourites:** a renter saved a car and found it in `/favourites` with the car's copy.
- **Date filter:** a car booked for two days is left out of a search on those days, shown without dates and on other
  days, `datesChecked: true`.
- **Price change and pause:** the host changed a car's price to 90 EUR and paused another. After a few seconds the
  paused car was gone from search and paying for it was refused ("This car is not available for booking", Booking's
  calendar closed). A two-day booking of the other car cost 180 EUR (the new price). The paused car was resumed.
- **Support asks the catalog:** a host's case about a car was created (201, car name from the catalog), also while
  the monolith was stopped. Support no longer needs the monolith for that.
- **Staff:** a car search in the staff tools (routed to the catalog) shows in the supervisor's audit log (Support),
  with the case id.
- **Search latency** through the gateway, 200 searches each after a warm-up (`search-latency.mjs`):

  | | before (monolith, 18 cars) | after (catalog, 6 cars) |
  |---|---|---|
  | without dates, p50 / p95 | 22.7 / 96.8 ms | 18.2 / 41.0 ms |
  | with dates, p50 / p95 | 17.4 / 34.1 ms | 28.7 / 56.9 ms |

  The HTTP call to Booking adds about 10 ms at the median and 20 ms at p95 to a search with dates. The data differs
  (see deviations), so the "without dates" numbers are only a rough check.
- **Booking stopped (monolith down):** searches with dates answered 200 with every car and `datesChecked: false`
  (60 ms first, then 15–30 ms); searches without dates as usual. After 10 failed calls the breaker went `OPEN`
  (`/actuator/circuitbreakers`) and calls stopped trying. With the monolith back the breaker went half-open by itself;
  the cold monolith's first answers took more than 300 ms, so it opened once more and closed 15 s later.
- **Booking hanging (container paused):** searches with dates took 320–390 ms (the 300 ms timeout) with
  `datesChecked: false`, then 15–20 ms once the breaker opened; unpaused, it closed again.
- `/internal/v1/car-availability` reaches Booking only with a service token; the gateway answers 404 for `/internal`.
- At the end: no open publication in the six databases, no lag in the catalog, support, community and notifications
  groups. The monolith's only lag is its old offsets on `carsharing.audit.staff-actions` (step 7).

## Docker Desktop restart during the check

Docker Desktop restarted with more memory (10.4 GB) during this step. The containers Docker brought back by itself
then answered connections from the Mac with a reset, while they still reached each other inside Docker. The
side-by-side containers were recreated and worked again; main's containers (Keycloak, Postgres, Kafka, S3Mock,
smtp4dev, kafka-ui) need a restart by Marko (`docker compose -f deploy/compose/docker-compose.yml restart`). Until
then the checks fetched tokens and ran the seed script inside the Docker network (a side-by-side container joined to
main's network, `curl --connect-to localhost:9090:s3mock:9090` for the presigned uploads).

## Open

- **Frontend:** show "availability is confirmed when you book" when a hit has `datesChecked: false` (frontend repo,
  not done in this step).
- 300 ms is tight for a cold Booking right after a restart (first answers 300–550 ms). Keep it for the hot path; a
  warm-up or a slightly longer timeout can be decided with real traffic.
- The listing wizard step by step (drafts, photos, safety standards) was not driven again; the seed lists cars in one
  go. The code is the monolith's, unchanged.
- The finish (removing Listing, Favourites and the vehicle catalog from the monolith) waits, as for the earlier
  services.
