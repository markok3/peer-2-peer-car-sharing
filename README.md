# Peer-to-Peer Car Sharing

Hosts list their cars, renters book them. A Spring Modulith modular monolith with three modules:

| Module | What it does |
|---|---|
| **Accounts** | Two fully separate account types: **renter accounts** (register, submit and verify a driver's license, deactivate) and **host accounts** (register, deactivate). A renter never becomes a host; someone who wants both registers twice. |
| **Listing** | Hosts create, edit, price, publish and delist cars. Renters search by location, dates and car type. |
| **Booking** | Renters book and cancel; hosts complete bookings. Each car's calendar prevents overlapping bookings. |

Project rules and conventions are in [CONVENTIONS.md](CONVENTIONS.md).

## Run it

Requirements: Java 25 and Docker.

```bash
# 1. Start PostgreSQL
docker compose -f docker-compose/docker-compose.yml up -d

# 2. Start the application (Flyway creates the schemas and tables on startup)
./mvnw spring-boot:run
```

- API: http://localhost:8080/api/v1
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

In IntelliJ, you can also run `CarSharingApplication` directly once the database is up. Turn on
**Settings → Build, Execution, Deployment → Build Tools → Maven → Runner → "Delegate IDE build/run actions to Maven"**
first: the jMolecules ByteBuddy step (see below) runs in the Maven build, and IntelliJ's own compiler skips it, which
makes Hibernate fail with "Not an entity".

## One model: aggregates are the JPA entities (jMolecules)

Each aggregate (`RenterAccount`, `HostAccount`, `Listing`, `Host`, `CarCalendar`, `Booking`, `Renter`) is both the
domain model and what is stored in the database. There are no separate entity classes and no domain↔entity mappers.

[jMolecules](https://github.com/xmolecules/jmolecules) makes this clean. Classes say what they are in DDD terms
(`implements AggregateRoot<Booking, BookingId>`, `Identifier`, `ValueObject`, `Entity`), and a ByteBuddy step in the
Maven build turns that into JPA: it adds `@Entity`/`@Embeddable`, the no-arg constructor JPA needs, `equals`/`hashCode`
by ID and Spring Data's `Persistable`. The aggregates therefore keep private fields, no setters and business methods
only, with just table and column details written on them. Repositories are Spring Data interfaces in each module's
`domain.repository`, and saving an aggregate publishes its domain events.

Settings can be overridden with environment variables: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `SERVER_PORT`.

## Demo data

With the app running, seed a host with three published cars (each with photos) and a verified renter:

```bash
./scripts/seed-demo.sh
```

It prints the IDs to use in the `X-Account-Id` header. You can run it more than once.

## Photos

A listing has a list of photo links (`photoUrls`, up to 20, http/https). They are set when the listing is created
or revised, returned with the listing and in search results, and at least one is needed to publish.
There is no upload, storage or image processing yet: the links are stored as given. The demo data uses
placeholder images from `picsum.photos`, for example `https://picsum.photos/seed/rav4-front/1200/800`.

## Who is calling?

There is no login yet. The acting account (renter or host) is sent in the `X-Account-Id` header. It is used for permission checks
(only the owner edits a listing, only the renter or host sees a booking) and is recorded as the author of every change.

## Try the whole flow

```bash
API=http://localhost:8080/api/v1

# Register a host account and a renter account
HOST=$(curl -s -X POST $API/hosts -H 'Content-Type: application/json' \
  -d '{"firstName":"Ana","lastName":"Host","email":"ana@example.com"}' | jq -r .id)
RENTER=$(curl -s -X POST $API/renters -H 'Content-Type: application/json' \
  -d '{"firstName":"Bo","lastName":"Renter","email":"bo@example.com"}' | jq -r .id)

# The renter submits a driver's license, which is then verified
curl -s -X PUT $API/renters/$RENTER/driver-license -H "X-Account-Id: $RENTER" -H 'Content-Type: application/json' \
  -d '{"number":"DL-123456","issuedOn":"2015-01-01","expiresOn":"2031-01-01"}'
curl -s -X POST $API/renters/$RENTER/driver-license/verification

# Ana lists a car (DRAFT) and publishes it (ACTIVE)
LISTING=$(curl -s -X POST $API/listings -H "X-Account-Id: $HOST" -H 'Content-Type: application/json' -d '{
  "car": {"make":"Toyota","model":"RAV4","year":2022,"plate":"SK-1234-AB","bodyType":"SUV",
          "transmission":"AUTOMATIC","fuelType":"HYBRID","seats":5,"doors":5},
  "features": ["GPS","BLUETOOTH"],
  "rentalTerms": {"minAge":21,"minLicenseYears":2,"dailyMileageLimit":300,"smokingAllowed":false,"petsAllowed":true},
  "location": {"latitude":41.9981,"longitude":21.4254,"address":"Makedonija 1","city":"Skopje"},
  "dailyPrice": {"amount":45,"currency":"EUR"},
  "photoUrls": ["https://picsum.photos/seed/rav4-front/1200/800",
                "https://picsum.photos/seed/rav4-interior/1200/800"]}' | jq -r .id)
curl -s -X POST $API/listings/$LISTING/publication -H "X-Account-Id: $HOST"

# Bo searches nearby for automatic cars free on those dates, then books
curl -s "$API/listings/search?latitude=42.0&longitude=21.43&radiusKm=5&startDate=2027-01-10&endDate=2027-01-13&transmission=AUTOMATIC"
BOOKING=$(curl -s -X POST $API/bookings -H "X-Account-Id: $RENTER" -H 'Content-Type: application/json' \
  -d '{"listingId":"'$LISTING'","startDate":"2027-01-10","endDate":"2027-01-13"}' | jq -r .id)

# Bo cancels (allowed before the start date)
curl -s -X POST $API/bookings/$BOOKING/cancellation -H "X-Account-Id: $RENTER"
```

Modules react to each other's events asynchronously, so give it a moment between registering a host and listing,
and between publishing a listing and booking it.

## Endpoints

| Method and path | What it does |
|---|---|
| `POST /renters` | Register a renter account |
| `GET /renters/{id}` | Get a renter account |
| `PUT /renters/{id}/name` | Rename (self) |
| `PUT /renters/{id}/driver-license` | Submit a driver's license (self) |
| `POST /renters/{id}/driver-license/verification` | Verify the license (back office, no roles yet) |
| `POST /renters/{id}/deactivation` | Deactivate (self); the renter can no longer book |
| `POST /hosts` | Register a host account |
| `GET /hosts/{id}` | Get a host account |
| `PUT /hosts/{id}/name` | Rename (self) |
| `POST /hosts/{id}/deactivation` | Deactivate (self); the host's cars are delisted |
| `POST /listings` | Create a draft listing (host accounts only) |
| `GET /listings/{id}` | Get a listing |
| `GET /listings/mine` | The acting host's listings |
| `GET /listings/search` | Active listings near a point, optionally free for `startDate`–`endDate`, filterable by `bodyType`, `transmission`, `fuelType`, `minSeats`, `maxDailyPrice` |
| `PUT /listings/{id}` | Revise car details, features, terms, location and photo links (owner) |
| `PUT /listings/{id}/daily-price` | Change the daily price (owner) |
| `POST /listings/{id}/publication` | Publish or relist (owner) |
| `POST /listings/{id}/delisting` | Delist (owner) |
| `POST /bookings` | Book a car (renter accounts with a verified license only) |
| `GET /bookings/{id}` | Get a booking (renter or host) |
| `GET /bookings/mine?role=RENTER\|HOST` | The acting account's bookings |
| `POST /bookings/{id}/cancellation` | Cancel before the start date (renter or host) |
| `POST /bookings/{id}/completion` | Complete on or after the end date (host) |

`endDate` is the return day, so a booking from the 10th to the 13th is 3 days, and the next renter can pick the car up on the 13th.

## Data, history and deletes

- One database, one schema per module: `accounts`, `listing`, `booking`.
- Nothing is ever hard-deleted: cars are delisted, bookings cancelled, accounts deactivated.
- Every row records who created and last changed it, and when.
- Every change to every row is kept in the `audit` schema (Hibernate Envers). For example, the full history of a booking:

```sql
SELECT r.id AS revision, to_timestamp(r.revision_timestamp / 1000) AS changed_at, r.changed_by, b.revtype, b.status
FROM audit.bookings_aud b
JOIN audit.revisions r ON r.id = b.rev
WHERE b.id = '<booking id>'
ORDER BY r.id;
```

- Events between modules are stored in `public.event_publication` and retried on restart if a listener failed.
