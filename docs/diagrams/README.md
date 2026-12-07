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

## Frontend counterpart

In the frontend repository, `docs/screenshots/login-v1-double-slider/` holds the
first version of the shared renter/host login page. It is a Keycloakify theme
inspired by the Diprella double slider.
