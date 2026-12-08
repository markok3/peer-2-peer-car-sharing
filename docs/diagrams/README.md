# Diagrams: iterations

Nothing in this folder is overwritten or deleted. When a design changes, the new
version gets a new file whose name and title say which iteration it is. The older
files stay, so the folder doubles as a record of how the design evolved.

Naming: `NN-topic-vX-short-reason.{excalidraw,png}`. The title inside each
diagram starts with the same `vX reason ·` prefix.

Open the `.excalidraw` files at https://excalidraw.com (File > Open) or with the
Excalidraw plugin in IntelliJ. The `.png` files are renders of the same content.

## Iteration 0: the initial domain model (00–06)

Domain-Driven Design starting point, before authentication was designed.

| File | What it shows |
|------|---------------|
| 00-all-diagrams | All of 01–06 on one canvas |
| 01-context-map | Three bounded contexts (Accounts, Listing, Booking) as three Spring Modulith modules, talking only through domain events |
| 02-accounts | The Accounts module (`com.carsharing.accounts`) |
| 03-listing | The Listing module (`com.carsharing.listing`) |
| 04-booking | The Booking module (`com.carsharing.booking`) |
| 05-module-layers | Layers inside one module (api, application, domain, infrastructure), Listing as the example |
| 06-build-order-flow | Build order and the first end-to-end flow: a host lists a car, a renter searches and books |

## v1 one login: first Keycloak design

Question asked: "How would auth work with Keycloak, and how does it change the domain?"

- One Keycloak login per person.
- The Accounts module (`Account`, keyed by the Keycloak `sub`) is only the identity link.
- Renting and hosting are optional profiles in two new modules: `RenterProfile` in renters and `HostProfile` in hosts. Both are keyed by the same UUID as the account.
- Staff role was still called ADMIN.

| File | Status |
|------|--------|
| 10-accounts-renters-hosts-v1-one-login | Kept |
| 07, 08, 09 v1 one login | Lost: v2 overwrote them before versioning started, and they were never committed |

Why it changed: hosting is a contractor relationship (payouts, agreements), and
renting is a customer relationship (driver's license). These are two different
kinds of user, like a delivery app's customers and couriers. Marko decided they
should be fully separated.

## v2 separate logins: the design

- Three Keycloak realms: `renters`, `hosts`, and `staff`. Each realm has its own login, sign-up and users.
- The Accounts context is split into two bounded contexts:
  - Renters, with `RenterAccount`.
  - Hosts, with `HostAccount`.
- The same human can have both accounts. Nothing in the system links them.
- The backend trusts the issuer (which realm signed the token) to tell renters, hosts and staff apart.

| File | What it shows |
|------|---------------|
| 07-keycloak-auth-flow-v2-separate-logins | Login, token, and API call flow for each realm |
| 08-context-map-keycloak-v2-separate-logins | Context map with Keycloak as an upstream identity provider |
| 09-auth-responsibilities-v2-separate-logins | Which check lives where (Keycloak, Spring Security, application service, aggregate) |
| 10-renters-and-hosts-v2-separate-logins | The Renters and Hosts contexts side by side |

## v3 as built: after research and implementation

An online review of the v2 design (Spring Security and Keycloak docs) led to these
changes. They are what the code does today.

- Roles are explicit:
  - Each realm issues a realm role (`RENTER`, `HOST`, `STAFF`) in `realm_access.roles`.
  - The backend grants `ROLE_<role>` only when that role matches the issuer's realm. This is a cross-check: issuer and role must agree.
- The backend accepts tokens only from an explicit allow-list of issuers. The tokens must also carry the `carsharing-api` audience.
- Identity is keyed by (issuer, sub), never by email.
- `Email` and `PersonName` moved to the shared kernel, because both contexts use them.
- Staff role renamed from ADMIN to STAFF.
- Accounts can be closed: there is a `CLOSED` status with `RenterClosed` and `HostClosed` events. Host tax details were dropped.

| File | What changed from v2 |
|------|----------------------|
| 09-auth-responsibilities-v3-roles-as-built | Adds a roles panel (realm → realm role → `ROLE_*` → endpoints) and shows that roles live in the shared kernel |
| 10-renters-and-hosts-v3-as-built | Matches the code: CLOSED status, closed events, no tax, activation rule |

07 and 08 did not change in v3, so v2 is still current for them.

## v4 all modules: DDD overview of the system as built

Question asked: "Give me new diagrams with the bounded contexts, so I can see a
high-level overview of the system as DDD."

Drawn from the code after Notifications, Media, the listing wizard and the vehicle
catalog were added. Nothing older changed; 01–04 (iteration 0) and 08 (v2) are the
earlier context maps.

- Seven bounded contexts, one Spring Modulith module each: Renters, Hosts, Listing,
  Booking, Notifications, Media, Vehicle catalog. The shared kernel is technical only.
- Subdomains:
  - Core: Listing, Booking.
  - Supporting: Renters, Hosts.
  - Generic: Media, Notifications, Vehicle catalog, and Keycloak (external).
- Relationships:
  - Customer/supplier through events: Renters → Booking, Hosts → Listing, Listing → Booking.
  - Open host service / published language: Media → Hosts and Listing.
  - Conformist: Renters and Hosts take the Keycloak JWT `sub` as their id.
  - Anticorruption layers: Notifications over `RenterContacts` / `HostContacts`, and over
    the email providers; Media over S3; Vehicle catalog over NHTSA vPIC.
- Ports with an inverted dependency:
  - Listing owns `ListingAvailability`, which Booking implements.
  - Hosts owns `HostPhoneVerifier`, which Notifications implements.
  - These are the synchronous seams to replace when splitting into services.

| File | What it shows |
|------|---------------|
| 11-context-map-v4-all-modules | All contexts, their subdomain type, the relationships and every domain event between them, the shared kernel and the schemas |
| 12-core-domain-listing-booking-v4-all-modules | Listing and Booking: aggregates, local copies, rules, events published and consumed |
| 13-supporting-renters-hosts-v4-all-modules | Renters and Hosts as built now, with host onboarding (photo, phone, license) and `UploadedImage` |
| 14-generic-media-notifications-catalog-v4-all-modules | Media, Notifications and Vehicle catalog: model, ports, rules, events |

These files were generated from the code and rendered with the Excalidraw library,
so they open and edit in Excalidraw like the others.

## v5 twelve modules: the DDD overview after payments, messaging and inspections

Question asked: "Create an update of the Excalidraw with the latest sketches."

Redrawn from `main` after these were added: Trip inspections with a damage register,
Favourites, Messaging (WebSocket), Payments (Stripe behind a gateway port), Balances
(double-entry ledger for host earnings), SMS and phone verification (Twilio behind ports),
and in-app account settings through the Keycloak Admin API. The v4 files stay as they were.

- Twelve bounded contexts, one Spring Modulith module each.
- Subdomains:
  - Core: Listing, Booking, Trip inspections.
  - Supporting: Renters, Hosts, Payments, Balances, Messaging, Favourites.
  - Generic: Media, Notifications, Vehicle catalog, and Keycloak (external).
- What changed since v4:
  - Booking now has request-to-book, trips (`IN_PROGRESS`), blocked days and reminders.
    It owns two more ports: `PaymentAuthorizations`, which Payments implements, and
    `TripInspections`, which Trip inspections implements. It also offers the open host
    services `Trips` and `TripQuotes`.
  - Listing offers the open host service `ListedCars`, which Favourites asks through an ACL.
  - Payments listens to Booking. Balances listens to Payments and Booking, and keeps an
    append-only ledger.
  - Messaging listens to Booking and reads `RenterContacts` / `HostContacts` for names.
  - Renters' licenses are checked by Veriff behind `ILicenseVerificationProvider`. Renters
    and Hosts change name, email and password through the shared kernel's `ILoginAccounts`
    (Keycloak Admin API).
  - The host's driver's license step was dropped.
- Synchronous seams, all one hop through a port or an open host service: `ListingAvailability`,
  `PaymentAuthorizations`, `TripQuotes`, `Trips`, `TripInspections`, `ListedCars`,
  `RenterContacts` / `HostContacts`, `HostPhoneVerifier`. Everything else crosses module
  borders through events.

| File | What it shows |
|------|---------------|
| 11-context-map-v5-twelve-modules | All twelve contexts, their subdomain type, every relationship and domain event, the shared kernel and the schemas |
| 12-core-domain-listing-booking-inspections-v5-twelve-modules | Listing, Booking and Trip inspections: aggregates, local copies, rules, events, ports |
| 13-supporting-renters-hosts-v5-twelve-modules | Renters and Hosts with Veriff, account settings and SMS preferences |
| 14-generic-media-notifications-catalog-v5-twelve-modules | Media, Notifications (email, SMS, phone verification) and Vehicle catalog |
| 15-supporting-money-payments-balances-v5-twelve-modules | New: Payments (cards, holds, charges, refunds) and Balances (ledger, host earnings) |
| 16-supporting-messaging-favourites-v5-twelve-modules | New: Messaging (conversations, messages, real-time) and Favourites |
| diagrams-viewer-v2-all-iterations.html | Opens in a browser: every diagram above as a tab, newest first, with "Copy for Excalidraw" |

The first viewer (`diagrams-viewer.html`, iteration 0 only) is still in the project folder, unchanged.

## v6 by the book: the context map after the DDD review

Question asked: "Make updates on those diagrams, new versions."

Redrawn from `main` on 8 December 2026 (15 modules, after damage claims v3, the context map
decisions and security deposits), following `architecture-review-v3-ddd-fresh-eyes` and `context-map-decisions-v1-by-the-book`.
Every pair of contexts now has one upstream (Evans); the one two-way pair is a named
Partnership. The v4 and v5 files stay as they were.

- Fifteen bounded contexts, one Spring Modulith module each.
- Subdomains:
  - Core: Listing, Booking, Trip inspections.
  - Supporting: Renters, Hosts, Payments, Balances, Damage claims, Support, Reviews,
    Messaging, Favourites.
  - Generic: Media, Notifications, Vehicle catalog, Keycloak (external), phone verification.
- New since v5 (already on `main`): Damage claims, Support, Reviews, early return, delivery,
  disputes, payouts and reconciliation, account restrictions (`TERMINATED`, reinstate),
  staff removal of listings (`REMOVED`).
- The five context map decisions (merge `3bb20b3`, context map decisions v1):
  1. Booking → Trip inspections is customer / supplier: Inspections keeps a local `Trip`
     from Booking's events and no longer asks `booking.Trips`.
  2. Hosts → Balances is customer / supplier: Balances keeps a local `PayoutHost` from
     `HostRegistered` and `HostEmailChanged` and no longer asks `HostContacts`. It still
     implements Hosts' port `PayoutReadiness`.
  3. Phone verification is a technical port inside Hosts (`IPhoneVerification`, Twilio Verify
     or a fake). `hosts.HostPhoneVerifier` and Notifications' `IPhoneVerification` are gone.
  4. Booking ⇄ Payments stays two-way and is named a Partnership. In code Booking owns the
     ports and Payments implements them, so there is no module cycle.
  5. `CarCalendar` loads only reservations that haven't ended (two days' margin) and blocks of
     the last 25 months; older rows stay in their tables, out of the aggregate.
- Security deposit (merge `66dfdc6`, security deposit v1): a host may ask for a deposit per
  car (none, or 50 to 3000 in the car's currency). Payments holds it on the renter's card
  before the trip (`SecurityDeposit`, port `booking.TripDeposits`) and releases it 24 hours
  after the return, unless a damage claim is filed; then it pays the claim first. Balances
  books it in the ledger.

| File | What it shows |
|------|---------------|
| 11-context-map-v6-by-the-book | All fifteen contexts, subdomain types, one upstream per pair, the Partnership, the shared kernel and where each v6 change lives |
| 18-event-flows-v6-by-the-book | New: every upstream → downstream pair with its relationship and the events or queries that cross it |
| 12-core-domain-listing-booking-inspections-v6-by-the-book | Listing (security deposit, delivery, `REMOVED`), Booking (archived calendar, early return, `TripDeposits`), Trip inspections (local `Trip`) |
| 13-supporting-renters-hosts-v6-by-the-book | Renters and Hosts with restrictions, phone verification inside Hosts, `PayoutReadiness` |
| 14-generic-media-notifications-catalog-v6-by-the-book | Media, Notifications (no phone verification, about 50 events) and Vehicle catalog |
| 15-supporting-money-payments-balances-v6-by-the-book | Payments (trip payments, claim charges, security deposits) and Balances (ledger, payouts, reconciliation, local `PayoutHost`) |
| 16-supporting-messaging-favourites-reviews-v6-by-the-book | Messaging, Favourites and, new, Reviews (double-blind) |
| 17-supporting-claims-support-v6-by-the-book | New: Damage claims and Support |
| diagrams-viewer-v3-v6-by-the-book.html | Opens in a browser: every diagram, v6 first, with "Copy for Excalidraw". The v2 viewer is unchanged |

## Microservices grouping v1: how the contexts would become services

Question asked: "How would you group the contexts into microservices if that is the next step?"

A proposal drawn from the v6 context map and event flows. Nothing is split.
The reasoning, the sources (Vernon, Newman, Microsoft's DDD guide, Team Topologies) and four open decisions are in
`docs/architecture/microservices-grouping-v1-by-the-book.md`.

- The fifteen contexts become eight services. One context never spans two services, and each context keeps its own schema.
- Trips (Booking, Payments, Trip inspections, Damage claims) stays together. The reasons are the Booking ⇄ Payments
  Partnership and the dependency path Booking → Trip inspections → Damage claims → Payments.
- Suggested extraction order:
  1. Notifications
  2. Media
  3. Community (Messaging + Reviews)
  4. Support
  5. Host payouts (Balances)
  6. Catalog (Listing, Favourites, Vehicle catalog)
  7. Accounts (Renters, Hosts)

| File | What it shows |
|------|---------------|
| 19-microservices-grouping-v1-by-the-book | The eight services, the contexts inside each, the events and the synchronous calls between them, the extraction order and the open decisions |
| diagrams-viewer-v4-microservices-grouping-v1.html | Every diagram, with the grouping as the first tab. The v3 viewer is unchanged |

## Microservices grouping v2: an independent review (Media first)

Question asked: "Use the books and research again whether you would move it like that."

Checked against Newman, Evans and Vernon, Richardson, Fowler and Dehghani, and Team Topologies, and against the
runtime calls on main. The verdict is in `docs/architecture/microservices-grouping-v2-review-media-first.md`.

- The eight services stay as in v1. Trips keeps Booking, Payments, Trip inspections and Damage claims. The reason
  is that all three two-way pairs inside it (Booking ⇄ Payments, Booking ⇄ Inspections, Claims ⇄ Payments) are on
  write paths at runtime.
- The order changes: step 0 (broker and contact copies) inside the monolith, then Media first and Notifications
  second. Notifications is not a pure consumer: it makes three contact lookups and follows 53 event types.
- Host payouts needs an audit driver. It uses the same Stripe key as Payments, so security is not a reason.
- Two new open decisions: D5 (Messaging presence in memory) and D6 (broker and event contracts).

| File | What it shows |
|------|---------------|
| 19-microservices-grouping-v2-review-media-first | The same eight services with the v2 order, the runtime reasons behind Trips, step 0 and the decisions D1 to D6 |
| diagrams-viewer-v5-microservices-grouping-v2-review.html | Every diagram, with the v2 review as the first tab. The v4 viewer is unchanged |

## Microservices migration roadmap v1: the plan for approval

Question asked: "Make a detailed, step-by-step plan for moving out into microservices that I can read and approve."

The plan is in `docs/architecture/microservices-migration-plan-v1.md`. Nothing is built yet.

- A strangler fig in the same repository, which becomes a monorepo: first the tag `v1-modular-monolith`, then a
  parent pom with `monolith/`, `services/<name>/`, `gateway/`, `shared-lib/`, `contracts/` and `deploy/`.
- Step 0b (contact copies) first. Then the platform steps: monorepo, gateway, messaging plumbing. Then Media,
  Notifications, Community, Support, Host payouts (optional), Catalog and Accounts. The monolith becomes Trips last.
  Production hardening in Kubernetes comes at the end.
- Each step gives its goal, exact changes, data migration, what happens to the synchronous ports, a rollback, a
  verification and a size. One shared extraction recipe covers steps 4 to 10.
- New open decisions D7 to D17, each with a recommendation, and seventeen risks.

| File | What it shows |
|------|---------------|
| 20-microservices-migration-roadmap-v1 | The steps 0a to 12 in order, with sizes and how the monolith shrinks, the extraction recipe, where it ends, the decisions D1 to D17 and the rules for every step |
| diagrams-viewer-v6-migration-roadmap.html | Every diagram, with the roadmap as the first tab. The v5 viewer is unchanged |

## Frontend counterpart

In the frontend repository, `docs/screenshots/login-v1-double-slider/` holds the
first version of the shared renter/host login page. It is a Keycloakify theme
inspired by the Diprella double slider.
