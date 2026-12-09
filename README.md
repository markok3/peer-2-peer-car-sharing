# Peer-to-Peer Car Sharing

Hosts list their cars, renters book them. Built as a Spring Modulith modular monolith (tag `v1-modular-monolith`) and
split, on this branch, into eight services behind a gateway (see "With the gateway" below). The modules:

| Module | What it does |
|---|---|
| **Renters** | Renter accounts: opened on the first login, driver's license checked automatically by an ID verification provider (no staff involved), suspended by staff or closed by the renter. |
| **Hosts** | Host accounts. Hosts are independent contractors: they add a profile photo, confirm a mobile number, add a payout account (IBAN) and accept the host agreement, then activate. Suspended by staff or closed by the host. |
| **Listing** | Hosts list a car step by step (Turo style, resumable), publish, pause, resume and delist it. Renters search by location, dates and car type. |
| **Vehicle catalog** | Makes, models and model years (at most 20 years old) for the "Your car" step, and VIN decoding. Stateless: NHTSA vPIC plus a curated list of EU models. |
| **Booking** | Renters book instantly or send a request the host accepts or declines; renters start and end their trips; hosts block days. Each car's calendar prevents overlapping bookings. |
| **Favourites** | Renters save cars they like with the heart and find them again on their Favourites page. Keeps its own copy of each listed car from Listing's events, so saved cars that are paused or delisted show as not available. |
| **Reviews** | After a trip ends the renter reviews the car and host and the host reviews the renter, within 14 days. Double-blind: neither sees the other's review until both have written or the time is up. Cars and hosts get a public rating from 3 reviews; hosts reply once; staff can remove a review that breaks the rules. |
| **Notifications** | Emails renters and hosts when something happens to their account or booking. Stateless: reacts to events and looks up the recipient by id. |
| **Media** | Image uploads straight to S3 (one or many files at once), checked, cleaned of EXIF/GPS and resized to WebP variants in the background. Other modules refer to images by id. |

Renters and hosts are separate accounts with separate logins (separate Keycloak realms), like a delivery app's
customer and courier apps. A renter never becomes a host; someone who wants both signs up twice.

Project rules and conventions are in [CONVENTIONS.md](CONVENTIONS.md).

## Run it

Requirements: Java 25 and Docker. The login theme is built in the frontend repo
(`../peer-2-peer-car-sharing-frontend/keycloak-theme`, see its README); deploy/compose mounts the jar from there.

```bash
# 1. Start PostgreSQL and Keycloak (Keycloak imports the renters, hosts and staff realms on its first start)
docker compose -f deploy/compose/docker-compose.yml up -d

# 2. Once per Keycloak database: the API's admin client and the password policy (safe to run again)
scripts/keycloak-admin-clients.sh

# 3. Start the services and the gateway: see "With the gateway" below (Flyway creates each service's schemas and
#    tables on startup)
```

`scripts/keycloak-admin-clients.sh` sets up in the running Keycloak (through `kcadm` in its container) what the realm
files also contain, for a Keycloak whose realms were imported before: the confidential client `carsharing-api-admin`
in the `renters` and `hosts` realms (its service account may manage users; the API uses it to change a name, email or
password, see [docs/accounts](docs/accounts/account-settings-v1-in-app-identity-changes.md)), the password policy
(10 to 128 characters, not the email) and a password-only direct grant flow, so the API can check a current password.

If logins, tokens or the API's key fetch fail with "HTTPS required", run `scripts/keycloak-dev-ssl.sh`. Keycloak
accepts plain HTTP only from local addresses unless a realm says `sslRequired: none`, and Docker Desktop sometimes
passes the Mac's calls on with a public source address (a VPN, a proxy, a network change). The realm files say `none`
for renters, hosts and staff; the script also sets it on a Keycloak that imported them earlier, and on master.
**Local development only:** in production Keycloak runs behind HTTPS with `sslRequired: external` (or `all`).

- API: http://localhost:8080/api/v1
- Swagger UI: http://localhost:8080/swagger-ui.html (click "Authorize" and paste an access token)
- Health: http://localhost:8080/actuator/health
- Keycloak admin console: http://localhost:8180/auth/admin (admin / admin)
- Emails (smtp4dev): http://localhost:5080
- Kafka: `localhost:9092`, web UI (kafbat kafka-ui): http://localhost:8085. The API mirrors the events other
  services will need onto topics `carsharing.<module>.<aggregate>` (microservices step 0,
  [docs/architecture/kafka-step0-v1.md](docs/architecture/kafka-step0-v1.md)). The API also runs without Kafka:
  the events wait in the outbox and are sent once it is up (`EVENTS_EXTERNALIZATION_ENABLED=false` turns it off).
- Redis: `localhost:6379` (`docker exec -it car-sharing-redis redis-cli`): the gateway's rate limits, wrong-password
  counts and live chat's WebSocket tickets ([docs/architecture/redis-rate-limits-v1.md](docs/architecture/redis-rate-limits-v1.md)).
  Without it the gateway and the password check let requests through; live chat can't connect.
- Keycloak for the browser: http://localhost:3000/auth (the frontend forwards `/auth` to Keycloak, so the login
  pages share the app's URL and cookies). The tokens' issuer is therefore `http://localhost:3000/auth/realms/<realm>`,
  even for tokens fetched from 8180 directly. The API checks that issuer and fetches the signing keys from
  `http://localhost:8180/auth`, so it does not need the frontend to be running.

In IntelliJ, you can also run each service's application class (`TripsApplication`, `MediaServiceApplication`, ...)
directly once the containers are up.

**With the gateway** (microservices step 2, [docs/architecture/migration-step-2-gateway-v1.md](docs/architecture/migration-step-2-gateway-v1.md)):
the gateway takes port 8080 and every service runs behind it; the frontend changes nothing. Since step 11 the
gateway has no catch-all: each service's paths are routed to it, and every other path is a 404
([docs/architecture/migration-step-11-trips-service-v1.md](docs/architecture/migration-step-11-trips-service-v1.md)).

```bash
# In the IDE or a terminal: the Trips service (what the monolith became in step 11) on 8081, the media service on 8082 (step 4), the notifications service on
# 8083 (step 5), the community service on 8084 (step 6), the support service on 8086 (step 7), the catalog service
# on 8088 (step 9), the accounts service on 8089 (step 10), then the gateway on 8080. Once per Keycloak:
# ./scripts/keycloak-services-realm.sh (the services' own logins, steps 7, 9 and 10). The services need their databases once:
#   docker exec car-sharing-postgres sh /docker-entrypoint-initdb.d/03-create-service-databases.sh
SERVER_PORT=8081 ./mvnw -pl services/trips -am spring-boot:run
./mvnw -pl services/media -am spring-boot:run
./mvnw -pl services/notifications -am spring-boot:run
./mvnw -pl services/community -am spring-boot:run
./mvnw -pl services/support -am spring-boot:run
./mvnw -pl services/catalog -am spring-boot:run
./mvnw -pl services/accounts -am spring-boot:run
./mvnw -pl gateway spring-boot:run

# Or everything in containers, with traces and logs in Grafana (http://localhost:3030)
./mvnw -DskipTests package jib:dockerBuild
docker compose -f deploy/compose/docker-compose.yml -f deploy/compose/docker-compose.apps.yml up -d
```

Every answer carries `X-Trace-Id`; in Grafana (Explore → Tempo) it shows the request through the gateway and the
services. The Kubernetes setup (a Helm chart per deployable, the environments' values, Argo CD, Prometheus and Grafana)
lives in its own repository, `peer-2-peer-car-sharing-gitops` (next to this one); its README installs everything on a
local cluster. This repository builds the images.

Realm files are imported only when the realm does not exist yet. After changing them, start Keycloak with a fresh
database: `docker compose -f deploy/compose/docker-compose.yml down -v` (this also wipes the app database).
If your PostgreSQL volume was created before Keycloak was added, the same command makes the init script create the
`keycloak` database.

## One model: aggregates are the JPA entities

Each aggregate (`RenterAccount`, `HostAccount`, `Listing`, `Host`, `CarCalendar`, `Booking`, `Renter`) is both the
domain model and what is stored in the database, mapped with plain JPA annotations. There are no separate entity
classes and no domain↔entity mappers. Aggregates keep private fields, no setters and business methods only; typed ids
and value objects are `@Embeddable` records. Repositories are Spring Data interfaces in each module's
`domain.repository`, and saving an aggregate publishes its domain events.

## Demo data and demo users

Each realm comes with a demo user:

| Realm | User | Password | Role |
|---|---|---|---|
| renters | bo.renter@example.com | renter-demo-pass | RENTER |
| hosts | ana.host@example.com | host-demo-pass | HOST |
| staff | admin@example.com | admin | STAFF |

With the app running, this links both accounts, activates the host with six published cars in Skopje, Ohrid and Bitola (each with photos)
and verifies the renter's license through the fake ID verification provider:

```bash
./scripts/seed-demo.sh
```

You can run it more than once.

## Photos

Hosts add photos in the wizard: they upload images to the Media module and arrange them on the listing
(`PUT /listings/{id}/photos` with image ids); only processed images can go live.

Every listing photo is a Media image; there is no other kind of photo. Listings created in one go (`POST /listings`,
for API clients and the demo data) take `photoIds` (up to 20, the uploader's own images, cover first), with the same
rules as the wizard's photo step: upload each file through Media first (`POST /media/images`, PUT the bytes to the
presigned URL, `POST /media/images/{id}/completion`) and wait until it is `READY` and Listing has heard
`ImageProcessed`, because only processed photos can go live. There is no endpoint to revise a listing in one go
(`PUT /listings/{id}` was removed in favour of the wizard's step endpoints). `scripts/seed-demo.sh` does all of this
with placeholder images downloaded from `picsum.photos`.

Listings created before this (with plain links, the column `listing.listings.photo_urls`, kept but no longer read)
show no photos any more; re-run the seed for demo cars with photos.

## Listing a car step by step

Design and reasons: [v1, step by step](docs/listing/listing-wizard-v1-step-by-step.md). The host portal's wizard
(`/host/vehicles/new`) saves each step to the module that owns it: car steps to Listing, host steps (profile photo,
mobile number, payout) to Hosts. A listing is `IN_PROGRESS` until submitted, then `ACTIVE` (or
`SUBMITTED` until the host account is activated); an active listing can be paused and resumed. `GET /listings/mine/{id}`
returns `completedSteps` and `nextStep`, so the wizard resumes where the host stopped.

The mobile number step always asks for a code. Locally (`PHONE_VERIFICATION_PROVIDER=fake`, the default) the code
is only written to the log, and every code is `000000` (`PHONE_VERIFICATION_FIXED_CODE`, default `000000` in
`application.yml`; empty = random codes); `scripts/seed-demo.sh` relies on it. With Twilio Verify it is texted; see
"Text messages and phone codes (Twilio)".

## Images (Media module)

Uploads go straight from the browser to S3 with presigned URLs; the API only hands out tickets and processes the
files afterwards. Locally, S3 is S3Mock from deploy/compose (http://localhost:9090, bucket `carsharing-media`; list the
files at http://localhost:9090/carsharing-media?list-type=2). Design and reasons:
[v1, presigned uploads and WebP variants](docs/media/media-module-v1-presigned-s3-webp.md) and
[v2, permanent public URLs](docs/media/media-module-v2-permanent-public-urls.md).

1. `POST /api/v1/media/images` with `{"access":"PUBLIC","files":[{"contentType":"image/jpeg","sizeBytes":123456}, ...]}`
   (1..20 files) → one ticket per file: `imageId`, `uploadUrl`, `method` (PUT), `headers`, `expiresAt`.
2. `PUT` each file to its `uploadUrl` with the given headers (in parallel).
3. `POST /api/v1/media/images/{imageId}/completion` for each → `UPLOADED`; processing runs in the background.
4. `GET /api/v1/media/images?ids=...` until `READY`: every ready image has `thumbnail`, `small`, `medium` and `large`
   WebP variants with URLs. A file that is not a JPEG, PNG or WebP image ends `REJECTED` with a reason.

`PUBLIC` images (car photos, avatars) have permanent URLs, for example
`http://localhost:9090/carsharing-media/public/<id>/v1/medium.webp` locally and the CloudFront domain in production
(`MEDIA_PUBLIC_BASE_URL`); Listing and Hosts store them from the `ImageProcessed` event. `PRIVATE` images (for
example a driver's license photo) get short-lived presigned URLs, only for their uploader and staff.
When running the jar, `--enable-native-access=ALL-UNNAMED` silences the JDK warning about libwebp's native code.

## Notifications

The Notifications module emails renters and hosts. It stores nothing: no tables and no copies of anyone's email.
It listens to the other modules' events, which carry only ids, and when it sends it asks the owner of the account
for the address: Renters (`RenterContacts.contactOf(renterId)`) or Hosts (`HostContacts.contactOf(hostId)`). Only one
adapter in Notifications knows those two interfaces (an anticorruption layer); when the modules become services it
is swapped for a REST client.

| Event | Who is emailed |
|---|---|
| `RenterRegistered`, `HostRegistered` | the new renter or host (welcome, next onboarding step) |
| `HostActivated` | the host (may list cars now) |
| `DriverLicenseVerified` | the renter (may book now) |
| `RenterSuspended`, `HostSuspended` | that account |
| `LicenseCheckNeedsRetry` | the renter (why, and a link to check again) |
| `BookingRequested` | the host (accept or decline before the deadline) and the renter (request sent) |
| `BookingConfirmed` | instant: the renter and the host; request accepted: the renter |
| `BookingDeclined` | the renter (declined by the host, with their message, or dates taken) |
| `BookingRequestExpired` | the renter and the host |
| `TripStarted` | the host |
| `BookingCancelled` | the renter and the host, with who cancelled; when the host cancels, the renter gets the host's reason and message |
| `BookingCompleted` | the renter and the host |

The texts are plain-text templates in `services/notifications/src/main/resources/notifications/email/` (first line `Subject: ...`,
`{placeholders}` filled from the event, plus `{firstName}` and `{appUrl}`).

Retries need no table either: every email is sent by its own event listener, so when a send fails with a temporary
error the event publication stays incomplete and is handled again (on the next start). An error the provider calls
permanent (rejected address, bad key) is logged and not retried.

Email provider, chosen with `NOTIFICATIONS_EMAIL_PROVIDER`:

| Value | Sends with | Also set |
|---|---|---|
| `smtp` (default) | any SMTP server; locally smtp4dev | `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH=true`, `MAIL_SMTP_STARTTLS=true` (defaults: `localhost:2525`, no login) |
| `log` | nothing: the email is written to the application log | |
| `sendgrid` | Twilio SendGrid's HTTP API | `SENDGRID_API_KEY` (permission "Mail Send") |

**Locally every email lands in smtp4dev** (started by deploy/compose): open http://localhost:5080. The Keycloak
realms send their own emails (password reset, email verification, admin "send email" actions) there too, through
`smtp4dev:25`.

Always set `NOTIFICATIONS_EMAIL_FROM` (a verified sender or domain with SendGrid) and `APP_URL` (links in emails).
SendGrid's SMTP relay is `smtp.sendgrid.net:587`, user `apikey`, password an API key; Keycloak's realm emails
(verify email, reset password: Realm settings → Email) can use the same relay, so all mail comes from one provider.

### Text messages and phone codes (Twilio)

Design, Twilio facts for North Macedonia and the full setup:
[notifications v1, SMS with Twilio](docs/notifications/notifications-v1-sms-twilio.md).

Hosts get texts on their verified mobile number about new requests, instant bookings, renters' cancellations and
tomorrow's pick-ups and returns (they can turn them off in Settings → Notifications). Renters get emails only.
Locally texts and codes are only written to the log. To send them with Twilio (an upgraded account: the free trial
isn't offered in North Macedonia and can't send our own texts), put these in `.env.local` in the repository root (next to the root `pom.xml`)
(ignored by Git) and restart:

```properties
NOTIFICATIONS_SMS_PROVIDER=twilio          # log | twilio
PHONE_VERIFICATION_PROVIDER=twilio         # fake | twilio
TWILIO_ACCOUNT_SID=AC...
TWILIO_AUTH_TOKEN=...
TWILIO_VERIFY_SERVICE_SID=VA...            # Console → Verify → Services
TWILIO_SMS_FROM=CarSharing                 # alphanumeric sender ID, or TWILIO_MESSAGING_SERVICE_SID=MG...
```

Or put only `TWILIO_ACCOUNT_SID` and `TWILIO_AUTH_TOKEN` there and run `./scripts/twilio-setup.sh`: it checks them, creates the Verify service, fills `TWILIO_VERIFY_SERVICE_SID` and switches both providers to `twilio` (`--off` switches back, `--send-code +389...` texts a test code). If Twilio refuses a country (21408, 60605), allow it under Geo permissions in the Console.
Trip reminders go out from `TRIP_REMINDER_HOUR` (default 10, local time) the day before. Keycloak is not involved.

## Driver's license check (Renters module)

Renters verify their driver's license themselves with an ID verification provider; nobody at the company checks
licenses by hand. `POST /renters/me/license-checks` opens a check and returns the provider's `url`; the renter takes
photos of the license and a selfie there and comes back to `/account/verification`. The provider's decision arrives
at `POST /webhooks/license-checks` and either verifies the license (approved, a driver's license, not expired) or
asks the renter to check again (with an email saying why).

**Local shortcut:** with `LICENSE_AUTO_VERIFY=true` (the default in `application.yml`) every renter's license counts
as verified on their first login, and "Verify your license" approves it at once and comes straight back. Set
`LICENSE_AUTO_VERIFY=false` to try the check flow below; never enable it in production.

**Same-day booking (testing):** with `SAME_DAY_BOOKING=true` (the default in `application.yml`) the hosts' advance
notice is ignored, so a trip can start today (a same-day request must be answered by the end of that day). Set
`SAME_DAY_BOOKING=false` in production; the frontend has the matching `NEXT_PUBLIC_SAME_DAY_BOOKING`.

| `LICENSE_VERIFICATION_PROVIDER` | What happens |
|---|---|
| `fake` (default) | Local development: a page of this API with "Approve" and "Ask to retry" stands in for the provider |
| `veriff` | Veriff (set `VERIFF_API_KEY`, `VERIFF_SHARED_SECRET`, and in the Veriff portal the decision webhook URL `<API_URL>/api/v1/webhooks/license-checks`) |

## Payments (Stripe test mode)

Renters save cards in Settings → Payments and pay for trips at checkout (plan:
`docs/payments/payments-v3-plan-stripe-checked.md`). Without any setup the **fake gateway** is used: no provider, no
money, every card is a test Visa ending in 4242 and every hold is authorized at once.

How a trip is paid: at checkout the renter's card gets a **hold** for the trip's price (Booking quotes it, the browser
never sends an amount; 3-D Secure when the bank asks). The booking is placed with that hold. An instant booking is
**charged** at once; a request is charged when the host accepts and **released** when the host declines, the request
expires or the booking is cancelled before it is charged. Holds no booking used are released after 30 minutes.
Every booking needs a hold (`BOOKING_PAYMENT_REQUIRED=false` turns that off for local development only).

A charged booking that is cancelled is **refunded** to the same card: everything when the host cancels, or when the
renter cancels at least 24 hours before the pick-up day starts or within an hour of booking; otherwise everything
except the first day's price. Refunds also follow Stripe's `refund.updated` / `charge.refund.updated` webhooks.

**Host balances** (Balances module): every charged trip earns the host its price minus the platform fee (20 %),
**pending** until the trip ends or is cancelled and **available** 3 days later (`BALANCES_RELEASE_AFTER`, an ISO
duration such as `PT2M` to try it locally). Refunds come out of the fee and the host's share alike. Behind it is an
append-only double-entry ledger (`balances.journal_entries`, `balances.postings`; the database refuses to change or
delete its rows).

**Host payouts**: a host opens a payout account in Settings -> Payouts and finishes the provider's onboarding there
(Stripe's embedded form in our colours; bank and identity details go to Stripe, never to us). Hosts can only be
activated (list cars) once it is ready. Every day at 07:00 (`BALANCES_PAYOUT_CRON`, Europe/Skopje) each available
earning is sent to the host's account (Stripe: a transfer taken from the renter's charge); Stripe then pays the
host's bank on its own schedule. If a host owes money after a refund, their next payouts are reduced by it.

**Disputes**: when a renter's bank disputes a charge (Stripe's `charge.dispute.*` events), the dispute is recorded on
the trip payment, the disputed money is held against the host and their payouts stop until the bank decides. Won:
nothing changes and payouts go on. Lost: the platform bears the loss; the host keeps what the trip earned them and
their payouts go on. Evidence is sent in the Stripe Dashboard for now.

**Reconciliation**: every night at 03:30 (`BALANCES_RECONCILIATION_CRON`) each host balance is checked against the
ledger (and rebuilt from it if they ever differ), Stripe's balance transactions are copied and their fees booked in
the ledger, and every charge, refund, transfer and dispute is matched between Stripe and the ledger. Findings go to
`balances.reconciliation_runs` / `reconciliation_issues` and the log (warnings); there is no staff screen yet.

To use **Stripe in test mode**:

1. In the Stripe Dashboard (test mode) turn on **Connect** (platform / marketplace), then create a **restricted key**
   (`rk_test_...`) with write access to Customers, Setup Intents, Payment Intents, Payment Methods, Refunds,
   Transfers, Accounts (v2) and Account Sessions, and read access to Disputes and Balance transactions, or use the
   test secret key (`sk_test_...`).
2. Forward Stripe's events to the API (prints the webhook signing secret `whsec_...`):

   ```bash
   # Terminal 1: payments (snapshot events)
   stripe listen --events payment_intent.amount_capturable_updated,payment_intent.succeeded,payment_intent.payment_failed,payment_intent.canceled,refund.updated,charge.refund.updated,charge.dispute.created,charge.dispute.updated,charge.dispute.closed,charge.dispute.funds_withdrawn,charge.dispute.funds_reinstated \
     --forward-to localhost:8080/api/v1/webhooks/payments
   # Terminal 2: hosts' payout accounts (thin events; one URL can't receive both kinds)
   stripe listen --events 'v2.core.account[requirements].updated,v2.core.account[configuration.recipient].capability_status_updated' \
     --forward-to localhost:8080/api/v1/webhooks/payout-accounts
   ```
3. Create `.env.local` in the repository root (next to the root `pom.xml`) (Git ignores it; plain `KEY=value` lines, no `export`, no quotes):

   ```properties
   PAYMENTS_GATEWAY=stripe
   STRIPE_SECRET_KEY=rk_test_...
   STRIPE_WEBHOOK_SECRET=whsec_...
   STRIPE_ACCOUNTS_WEBHOOK_SECRET=whsec_...
   BALANCES_PAYOUT_COUNTRY=US
   ```

   Each `stripe listen` prints its `whsec_...`: the first is `STRIPE_WEBHOOK_SECRET`, the second
   `STRIPE_ACCOUNTS_WEBHOOK_SECRET` (often the same value; it doesn't change between restarts).
   `BALANCES_PAYOUT_COUNTRY` (two letters) is **required** with Stripe: Stripe needs the country when a host's payout
   account is opened, and the API refuses to start without it. It must be a country the platform account can open
   transfer-only accounts in: a **US** sandbox platform can only open `US` ones (an EU account is refused with
   `capability_not_available_without_other_capability`), so use `US` there; hosts in the EU need an **EU platform
   account**. If Stripe still refuses to set up an account, the API answers 422 (and logs Stripe's code and request
   id), not 503.
4. In the frontend's `.env.local` set `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY=pk_test_...` and restart both apps.

Test cards: `4242 4242 4242 4242` (works), `4000 0025 0000 3155` (asks for 3-D Secure), `4000 0000 0000 9995`
(declined), `4000 0000 0000 0259` (charged, then disputed as fraudulent: try the dispute flow). Any future expiry, any CVC. The API refuses to start with a live key (`sk_live_`/`rk_live_`) unless
`PAYMENTS_LIVE_MODE=true`, and never logs keys, client secrets or card data.

## Who is calling?

Every request carries a Keycloak access token (`Authorization: Bearer ...`). The API trusts exactly three issuers,
the `renters`, `hosts` and `staff` realms, and checks signature, expiry and audience (`carsharing-api`).

- **Role:** the realm role in the token, `RENTER`, `HOST` or `STAFF`, counted only when it matches the realm that
  issued the token. Endpoint rules are in `SecurityConfig` (renter endpoints need RENTER, host and listing writes
  need HOST, `/admin/**` needs STAFF, search is public).
- **Identity:** the token's `sub` is the account id (`RenterId`/`HostId`). The first login opens the account with
  `PUT /renters/me` or `PUT /hosts/me`; the web app does this for you.
- **Business rules** (verified license, active host, owner of the listing, no overlapping bookings) are checked by
  the aggregates, not by the security layer.
- Every change records who made it as `renter:<sub>`, `host:<sub>` or `staff:<sub>`.

The web app logs in with the authorization code flow. For curl, the realms have a public client
`carsharing-dev-cli` that accepts the password grant (local development only).

## Try the whole flow

```bash
API=http://localhost:8080/api/v1
token() { curl -s -d grant_type=password -d client_id=carsharing-dev-cli -d "username=$2" -d "password=$3" \
  "http://localhost:8180/auth/realms/$1/protocol/openid-connect/token" | jq -r .access_token; }
HOST_TOKEN=$(token hosts ana.host@example.com host-demo-pass)
RENTER_TOKEN=$(token renters bo.renter@example.com renter-demo-pass)
STAFF_TOKEN=$(token staff admin@example.com admin)

# First login opens the accounts
curl -s -X PUT $API/hosts/me -H "Authorization: Bearer $HOST_TOKEN"
RENTER=$(curl -s -X PUT $API/renters/me -H "Authorization: Bearer $RENTER_TOKEN" | jq -r .id)

# Ana onboards as a host: profile photo (an image she uploaded through Media, see "Images"), mobile number, payout
# account (Balances; the fake provider makes it ready at once, Stripe needs its onboarding in the web app), host
# agreement, activation. scripts/seed-demo.sh shows the profile photo upload.
curl -s -X POST $API/hosts/me/phone-verification -H "Authorization: Bearer $HOST_TOKEN" -H 'Content-Type: application/json' \
  -d '{"phoneNumber":"+38970123456"}'
curl -s -X PUT $API/hosts/me/phone-number -H "Authorization: Bearer $HOST_TOKEN" -H 'Content-Type: application/json' \
  -d '{"phoneNumber":"+38970123456","code":"000000"}'   # PHONE_VERIFICATION_FIXED_CODE, or the texted code
curl -s -X PUT $API/balances/me/payout-account -H "Authorization: Bearer $HOST_TOKEN"
curl -s -X POST $API/balances/me/payout-account/refresh -H "Authorization: Bearer $HOST_TOKEN"
curl -s -X POST $API/hosts/me/agreement-acceptance -H "Authorization: Bearer $HOST_TOKEN" -H 'Content-Type: application/json' \
  -d '{"version":"2026-12"}'
curl -s -X POST $API/hosts/me/activation -H "Authorization: Bearer $HOST_TOKEN"

# Bo checks his driver's license; locally the fake provider stands in (open "url" in a browser, or press Approve with curl)
CHECK=$(curl -s -X POST $API/renters/me/license-checks -H "Authorization: Bearer $RENTER_TOKEN" -H 'Content-Type: application/json' \
  -d '{}' | grep -o '"checkId":"[^"]*"' | cut -d'"' -f4)
curl -s -X POST $API/dev/fake-license-checks/$CHECK/decision -d "renterId=$RENTER" -d outcome=APPROVED \
  -d returnUrl=http://localhost:3000/account/verification

# Ana lists a car in one request (the older way; the web app goes step by step, see above) and publishes it (ACTIVE).
# $PHOTO is the id of an image Ana uploaded through Media and that finished processing (see Photos, seed-demo.sh).
LISTING=$(curl -s -X POST $API/listings -H "Authorization: Bearer $HOST_TOKEN" -H 'Content-Type: application/json' -d '{
  "car": {"make":"Toyota","model":"RAV4","year":2022,"plate":"SK-1234-AB","bodyType":"SUV",
          "transmission":"AUTOMATIC","fuelType":"HYBRID","seats":5,"doors":5},
  "features": ["GPS","BLUETOOTH"],
  "rentalTerms": {"minAge":21,"minLicenseYears":2,"dailyMileageLimit":300,"smokingAllowed":false,"petsAllowed":true},
  "location": {"latitude":41.9981,"longitude":21.4254,"address":"Makedonija 1","city":"Skopje"},
  "dailyPrice": {"amount":45,"currency":"EUR"},
  "photoIds": ["'$PHOTO'"]}' | jq -r .id)
curl -s -X POST $API/listings/$LISTING/publication -H "Authorization: Bearer $HOST_TOKEN"

# Bo searches nearby for automatic cars free on those dates (no token needed)
curl -s "$API/listings/search?latitude=42.0&longitude=21.43&radiusKm=5&startDate=2027-01-10&endDate=2027-01-13&transmission=AUTOMATIC"

# Bo saves a card (fake gateway: the setup id is enough), holds the trip's price on it, then books with the hold
SETUP=$(curl -s -X POST $API/payments/me/card-setups -H "Authorization: Bearer $RENTER_TOKEN" | jq -r .setupId)
CARD=$(curl -s -X POST $API/payments/me/payment-methods -H "Authorization: Bearer $RENTER_TOKEN" \
  -H 'Content-Type: application/json' -d '{"setupId":"'$SETUP'"}' | jq -r '.[0].id')
HOLD=$(curl -s -X POST $API/payments/me/trip-authorizations -H "Authorization: Bearer $RENTER_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"listingId":"'$LISTING'","startDate":"2027-01-10","endDate":"2027-01-13","paymentMethodId":"'$CARD'"}' \
  | jq -r .authorizationId)
BOOKING=$(curl -s -X POST $API/bookings -H "Authorization: Bearer $RENTER_TOKEN" -H 'Content-Type: application/json' \
  -d '{"listingId":"'$LISTING'","startDate":"2027-01-10","endDate":"2027-01-13","paymentAuthorizationId":"'$HOLD'"}' \
  | jq -r .id)

# Bo cancels (allowed before the start date)
curl -s -X POST $API/bookings/$BOOKING/cancellation -H "Authorization: Bearer $RENTER_TOKEN"
```

Access tokens live 5 minutes; get a new one with `token` when calls start returning 401. Modules react to each
other's events asynchronously, so give it a moment between activating a host and listing, and between publishing a
listing and booking it.

## Endpoints

| Method and path | Role | What it does |
|---|---|---|
| `PUT /renters/me` | RENTER | Open or update (name, email from the token) the caller's renter account |
| `GET /renters/me` | RENTER | The caller's renter account |
| `POST /renters/me/license-checks` | RENTER | Start an automatic driver's license check; returns the provider's `url` to send the renter to |
| `POST /webhooks/license-checks` | public, signed | The ID verification provider's decision (Veriff: `X-HMAC-SIGNATURE`) |
| `GET /dev/fake-license-checks/{checkId}` | public, `provider=fake` only | Local stand-in for the provider's page (Approve / Ask to retry) |
| `PUT /renters/me/email-preferences` | RENTER | Which optional emails the renter gets (`tripUpdates`, `tipsAndOffers`) |
| `POST /renters/me/closure` | RENTER | Close the account; the renter can no longer book |
| `PUT /renters/me/name` | RENTER | Change the legal name (also in Keycloak) |
| `POST /renters/me/email-change` | RENTER | Ask to change the email (`newEmail`, `currentPassword`); emails a link to the new address (valid 24 h) |
| `POST /renters/me/email-change/confirmation` | RENTER | Confirm with the link's `token`; the new email becomes the login |
| `POST /renters/me/email-change/cancellation` | RENTER | Drop the pending email change |
| `PUT /renters/me/password` | RENTER | Change the password (`currentPassword`, `newPassword`); signs out the other sessions (204) |
| `PUT /hosts/me` | HOST | Open or update the caller's host account (starts ONBOARDING) |
| `GET /hosts/me` | HOST | The caller's host account, with the agreement version to accept |
| `POST /hosts/me/agreement-acceptance` | HOST | Accept the current host agreement |
| `PUT /hosts/me/profile-photo` | HOST | Set the profile photo (`imageId` of a public image the host uploaded) |
| `POST /hosts/me/phone-verification` | HOST | Send a code to a mobile number (202) |
| `PUT /hosts/me/phone-number` | HOST | Confirm the mobile number with the code |
| `PUT /hosts/me/sms-preferences` | HOST | Which text messages the host gets (`tripUpdates`) |
| `POST /hosts/me/activation` | HOST | Activate (needs profile photo, phone, payout account and current agreement); the host can then list |
| `PUT /hosts/me/email-preferences` | HOST | Which optional emails the host gets (`tripUpdates`, `tipsAndOffers`) |
| `POST /hosts/me/closure` | HOST | Close the account; the host's cars are delisted |
| `PUT /hosts/me/name` | HOST | Change the legal name (also in Keycloak) |
| `POST /hosts/me/email-change` | HOST | Ask to change the email (`newEmail`, `currentPassword`); emails a link to the new address (valid 24 h) |
| `POST /hosts/me/email-change/confirmation` | HOST | Confirm with the link's `token`; the new email becomes the login |
| `POST /hosts/me/email-change/cancellation` | HOST | Drop the pending email change |
| `PUT /hosts/me/password` | HOST | Change the password (`currentPassword`, `newPassword`); signs out the other sessions (204) |
| `GET /admin/renters/{id}` | STAFF | Get a renter account |
| `POST /admin/renters/{id}/suspension` | STAFF | Suspend a renter |
| `GET /admin/hosts/{id}` | STAFF | Get a host account |
| `POST /admin/hosts/{id}/suspension` | STAFF | Suspend a host; their cars are delisted |
| `POST /listings/drafts` | HOST | Start a listing step by step (`IN_PROGRESS`) |
| `PUT /listings/{id}/car` | HOST | Step "Your car": make, model, year, VIN, transmission, odometer, clean title, location |
| `PUT /listings/{id}/goals` | HOST | Step "Your goals" (optional) |
| `PUT /listings/{id}/monthly-trips` | HOST | Step "Monthly trips" (optional) |
| `PUT /listings/{id}/availability` | HOST | Step "Car availability": notice, shortest and longest trip, daily price |
| `PUT /listings/{id}/vehicle-details` | HOST | Step "Vehicle details": plate, body, fuel, seats, doors, features, description |
| `PUT /listings/{id}/photos` | HOST | Step "Car photos": ordered image ids (first is the cover) |
| `POST /listings/{id}/safety-standards-acknowledgement` | HOST | Step "Safety & quality standards" |
| `GET /listings/mine/{id}` | HOST | One of the caller's listings in any status, with `completedSteps` and `nextStep` |
| `POST /listings/{id}/pause` | HOST | Pause an active listing (not bookable) |
| `POST /listings/{id}/resumption` | HOST | Resume a paused listing |
| `POST /listings` | HOST | Create a listing in one request (older API, used by the seed script) |
| `GET /listings/{id}` | public | Get an active listing as anyone may see it (`PublicListingResponse`: no host id, plate, VIN, street address or listing steps) |
| `GET /listings/mine` | HOST | The caller's listings |
| `GET /listings/search` | public | Active listings (`PublicListingResponse`) near a point, optionally free for `startDate`–`endDate`, filterable by `bodyType`, `transmission`, `fuelType`, `minSeats`, `maxDailyPrice` |
| `GET /listings/browse` | public | Active listings (`PublicListingResponse`) without a location (home page rows): optional `city`, `bodyTypes`, `fuelTypes` (any of, comma-separated), `minSeats`, `sort` (`NEWEST`, `LOWEST_PRICE`), `limit` (1–50, default 12) |
| `GET /listings/cities` | public | Cities with active listings and how many, most first; same optional filters, `limit` (default 10) |
| `PUT /listings/{id}` | HOST | Revise car details, features, terms, location and photo links (owner) |
| `PUT /listings/{id}/daily-price` | HOST | Change the daily price (owner) |
| `POST /listings/{id}/publication` | HOST | Submit (every required step done), publish or relist (owner) |
| `POST /listings/{id}/delisting` | HOST | Delist (owner) |
| `POST /payments/me/trip-authorizations` | RENTER | Hold the trip's price on a saved card, body `{listingId, startDate, endDate, paymentMethodId}`: `AUTHORIZED`, `ACTION_REQUIRED` (3-D Secure with `clientToken`), `PENDING` or `FAILED` |
| `POST /payments/me/trip-authorizations/{id}/confirmation` | RENTER | After 3-D Secure: read the hold back from the provider |
| `GET /payments/me/trip-payments` | RENTER | The renter's trip payments, newest first, with what was refunded |
| `GET /payments/me/bookings/{bookingId}/cancellation-refund` | RENTER | What cancelling the booking now would pay back |
| `GET /balances/me` | HOST | The host's balance: pending, available, owed, paid out, under dispute, whether payouts are paused |
| `GET /balances/me/earnings` | HOST | The host's latest 100 trip earnings: gross, fee, refunded, net, status, release date |
| `GET /balances/me/payouts` | HOST | Earnings sent to the host's payout account, newest first |
| `GET /balances/me/payout-account` | HOST | The payout account: `NOT_STARTED`, `ONBOARDING`, `READY` or `RESTRICTED`, and the provider |
| `PUT /balances/me/payout-account` | HOST | Open the payout account at the provider (again: the same account) |
| `POST /balances/me/payout-account/onboarding-session` | HOST | `{provider, clientToken}` for the provider's onboarding component (no-store) |
| `POST /balances/me/payout-account/refresh` | HOST | Read the payout account back from the provider |
| `POST /webhooks/payout-accounts` | public, signed | The provider's events about payout accounts (Stripe thin events) |
| `POST /bookings` | RENTER | Book a car (verified license only) with `paymentAuthorizationId` (an authorized hold for this car, these dates and at least the price, at most 20 minutes old): `CONFIRMED` for instant cars (charged), `REQUESTED` for request cars (held) |
| `GET /bookings/{id}` | RENTER, HOST | Get a booking (its renter or host) |
| `GET /bookings/mine?role=RENTER\|HOST&status=` | RENTER, HOST | The caller's bookings, optionally in one status; hosts see `overlapsPendingRequest` |
| `POST /bookings/{id}/acceptance` | HOST | Accept a request (overlapping requests are declined) |
| `POST /bookings/{id}/decline` | HOST | Decline a request, body `{ "message": "..." }` (optional) |
| `POST /bookings/{id}/trip-start` | RENTER | Start the trip, from the pick-up day |
| `POST /bookings/{id}/completion` | RENTER | End the trip, from the return day |
| `POST /bookings/{id}/cancellation` | RENTER, HOST | Cancel a confirmed booking before the start date, body `{ reason?, message? }`; the host must send a `reason` (`CAR_UNAVAILABLE`, `CAR_NEEDS_REPAIR`, `PERSONAL_REASONS`, `PLANS_CHANGED`, `OTHER`). The dates are freed. |
| `GET /car-calendars/{listingId}/unavailable-periods?from&to` | public | Days the car can't be picked up (booked or blocked), merged |
| `GET /host-calendars` | HOST | The host's cars that have a calendar, to pick one |
| `GET /host-calendars/{listingId}?from&to` | HOST, own car | Month view: trips, open requests, blocks |
| `POST /host-calendars/{listingId}/blocks` | HOST, own car | Block days, body `{ startDate, endDate, note? }` (`endDate` is free again) |
| `POST /host-calendars/{listingId}/blocks/{blockId}/removal` | HOST, own car | Unblock (kept as history) |
| `GET /vehicle-catalog/model-years` | any login | Model years offered (at most 20 years old) |
| `GET /vehicle-catalog/makes?year=` | any login | Makes, optionally for a model year |
| `GET /vehicle-catalog/models?make=&year=&query=` | any login | Models of a make and year |
| `GET /vehicle-catalog/vins/{vin}` | any login | Decode a VIN (make, model, year, transmission when known) |
| `POST /media/images` | any login | Announce 1..20 files, get one presigned upload ticket per file |
| `POST /media/images/{id}/completion` | uploader | The file is uploaded; processing starts |
| `GET /media/images/{id}` | public (private: uploader, staff) | Status and variant URLs |
| `GET /media/images?ids=a,b` | public (private: uploader, staff) | Up to 100 images at once |
| `GET /favourites` | RENTER | My saved cars, saved last first, paused and delisted ones marked (`carStatus`) |
| `GET /favourites/listing-ids` | RENTER | Only the ids of my saved cars (to fill in the hearts) |
| `PUT /favourites/{listingId}` | RENTER | Save a listed car (idempotent) |
| `DELETE /favourites/{listingId}` | RENTER | Remove it (idempotent; the row is kept as `REMOVED`) |
| `GET /trip-reviews/to-write` | RENTER or HOST | Trips I can still review |
| `GET /trip-reviews/{bookingId}` | renter or host of the trip | The trip's reviews as I may see them (double-blind until published) |
| `PUT /trip-reviews/{bookingId}/car-review` | RENTER | Write or edit my review of the car and host |
| `PUT /trip-reviews/{bookingId}/renter-review` | HOST | Write or edit my review of the renter |
| `PUT /trip-reviews/{bookingId}/car-review/reply` | HOST | Reply once to the published car review |
| `GET /car-reviews?listingId=&page=&size=` | public | A car's rating, the host's rating and the published reviews |
| `GET /car-reviews/mine`, `GET /car-reviews/mine/rating` | HOST | Reviews of all my cars, and my rating |
| `GET /renter-reviews?bookingId=` | HOST of that booking | What other hosts said about the renter |
| `GET /renter-reviews/mine` | RENTER | What hosts said about me |
| `POST /admin/trip-reviews/{bookingId}/car-review/removal` (and `/renter-review/removal`) | STAFF | Remove a review that breaks the rules (kept, hidden) |
| `POST /admin/media/reprocessing` | STAFF | Regenerate variants after the variant sizes changed |

`endDate` is the return day, so a booking from the 10th to the 13th is 3 days, and the next renter can pick the car up on the 13th.

## Data, history and deletes

- One database, one schema per module: `renters`, `hosts`, `listing`, `booking`, `inspections`, `payments`, `balances`, `favourites`, `messaging`, `reviews`, `media`. Image files live in S3
  (S3Mock locally), never in the database. Keycloak has its own database
  (`keycloak`) in the same PostgreSQL container.
- Nothing is ever hard-deleted: cars are delisted, bookings cancelled, accounts suspended or closed.
- Every row records who created and last changed it (`renter:<sub>`, `host:<sub>`, `staff:<sub>` or `SYSTEM`), and when.
- Every change to every row is kept by Hibernate Envers in a `<table>_aud` table in the module's own schema, with the
  revision (when and who) in `audit.revisions`. For example, the full history of a booking:

```sql
SELECT r.id AS revision, to_timestamp(r.revision_timestamp / 1000) AS changed_at, r.changed_by, b.revtype, b.status
FROM booking.bookings_aud b
JOIN audit.revisions r ON r.id = b.rev
WHERE b.id = '<booking id>'
ORDER BY r.id;
```

- Events between modules are stored in `public.event_publication` and retried on restart if a listener failed.
