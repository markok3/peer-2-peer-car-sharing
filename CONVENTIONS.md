# Car Sharing Platform: Project Rules

A peer-to-peer car sharing application. Hosts list their cars, renters book them.
This file is the source of truth for how code in this project is structured. Follow it for every change.

## 1. Tech stack

| Concern | Choice |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.2.x |
| Modularity | Spring Modulith 2.2.x (via `spring-modulith-bom`) |
| Build | Maven multi-module (parent `carsharing-parent`: `shared-lib/kernel`, `shared-lib/platform`, `contracts/*`, `gateway`, `services/*`), Maven wrapper (`./mvnw`); run a service with `./mvnw -pl services/trips -am spring-boot:run` (section 5) |
| Gateway | Spring Cloud Gateway Server WebFlux (Spring Cloud 2026.0), port 8080 in front of the services (Trips on 8081, the others on 8082 to 8089; sections 29 and 31) |
| Containers | Jib images `carsharing/gateway`, `carsharing/<service>` locally (`./mvnw -DskipTests package jib:dockerBuild`), `ghcr.io/markok3/carsharing-<name>` from CI (section 32); Compose; Helm charts for every deployable in the separate GitOps repository `../peer-2-peer-car-sharing-gitops`, deployed by Argo CD (checked on a local k3s cluster in step 12; production hardening still to do) |
| Observability | OpenTelemetry (`spring-boot-starter-opentelemetry`, logback appender) to Grafana LGTM, off unless `OTLP_EXPORT_ENABLED=true` (on in Compose and the cluster, step 12 v8: one trace across Kafka, Tempo and Loki in the cluster's Grafana); Micrometer metrics at `/actuator/prometheus` for Prometheus and Grafana in the cluster (step 12 v4) |
| Database | PostgreSQL 18, run in Docker (`deploy/compose/`) |
| Migrations | Flyway |
| Persistence | Spring Data JPA (Hibernate 7), `ddl-auto: validate` (schema comes only from Flyway) |
| Auditing | Spring Data auditing (who/when) + Hibernate Envers (full change history) |
| Mapping | MapStruct 1.6.x |
| Boilerplate | Lombok (`lombok-mapstruct-binding` keeps it working with MapStruct; processor order in `pom.xml`: Lombok, binding, MapStruct) |
| Security | Spring Security OAuth2 resource server; Keycloak 26.8 in Docker (realms `renters`, `hosts`, `staff`) |
| Object storage | Amazon S3 through the AWS SDK for Java v2 (`software.amazon.awssdk:s3`, BOM); locally S3Mock in Docker |
| Image processing | Thumbnailator (resize, EXIF orientation), TwelveMonkeys `imageio-jpeg`, `webp-imageio` (libwebp, WebP read/write) |
| Messaging | Spring Modulith `spring-modulith-events-kafka`; Kafka 4.4 (one KRaft node) and kafbat kafka-ui in Docker (section 28) |
| Shared counters | Redis 8 in Docker (Spring Data Redis): the gateway's rate limits, wrong-password counts, WebSocket tickets (section 29) |
| API docs | springdoc-openapi (Swagger UI at `/swagger-ui.html`, "Authorize" with a bearer token) |
| Tests | **None.** This project does not have tests; do not add test code or test dependencies. |

## 2. Architecture

- **Modular monolith first** (until migration step 11; since then eight deployables, section 31, each still a Spring Modulith application). One Spring Boot application built with Spring Modulith. Each bounded context is an application module. Modules stay independent enough to be extracted into separate microservices later.
- **Modules:** `renters`, `hosts`, `listing`, `booking`, `inspections`, `payments`, `balances`, `favourites`, `messaging`, `reviews`, `support`, `claims`, `notifications`, `media`, `vehiclecatalog`, plus the `shared` kernel.
- **Renter and host are separate accounts in separate bounded contexts**, like a delivery app's customer and courier apps. `renters` owns `RenterAccount` (with its `DriverLicense`); `hosts` owns `HostAccount` (hosts are independent contractors: `PayoutAccount`, accepted `ContractorAgreement`, ONBOARDING → ACTIVE). Each has its own Keycloak realm (login), ID (`RenterId`, `HostId` = the Keycloak `sub`), repository, service, endpoints (`/renters/me`, `/hosts/me`), schema and events. A renter account never becomes a host account or the other way around; one person who does both has two accounts. Only renters can book; only hosts can list. Never reintroduce a shared "member" or "user" type that mixes the two.
- **Domain-Driven Design.** Bounded contexts (= modules), aggregates, entities, value objects, domain services, domain events, and a ubiquitous language per module.
- **Layered architecture inside each module** (section 4).
- **Each context names its own view of an account.** Renters owns `RenterAccount`, Hosts owns `HostAccount`; Listing keeps a local `Host` (may this host list?); Booking keeps a local `Renter` (may this renter book, until when?). Local copies are filled only from the owning module's events.
- **Modules talk through events; queries may be synchronous.** Every state change that another module cares about travels as a published event: a module reacts to another module's events and keeps its own local copy of what it needs to make its own decisions (for example Booking's `CarCalendar` holds the listing's host and daily price). Never change another module's state by calling it.
- **Synchronous queries are allowed, through a port the caller owns, one hop only.** When a module needs a live answer that another module owns (which cars are free on these dates, how to reach an account), it may ask synchronously, also while serving a request:
  - the caller defines the port, or the owner publishes a read-only open host service, in a **module root package** (`listing.ListingAvailability`, `listing.ListedCars`); the caller reaches it through one class of its own (an adapter or the injected port), so after a split only that class becomes a REST client;
  - queries only: a port never changes state;
  - **one hop, no chains:** a module that answers a query answers from its own data and never calls a third module to do so;
  - **one direction per pair (context map decisions v1, `docs/architecture/context-map-decisions-v1-by-the-book.md`):** every pair of modules has one upstream (Evans: Customer/Supplier). The downstream learns the upstream's facts from its events and keeps a local copy; the upstream reaches the downstream only through a port it owns (dependency inversion). Never let the upstream listen to the downstream's events: Spring Modulith counts an event listener as a dependency, so that is a module cycle. Booking (upstream of Inspections) and Hosts (upstream of Balances) follow this: Inspections keeps `Trip`, Balances keeps `PayoutHost`, and neither asks back;
  - **the one Partnership:** Booking ⇄ Payments at checkout. Booking asks `booking.PaymentAuthorizations` (implemented by Payments) and Payments asks `booking.TripQuotes`, because a booking needs a live, authorized hold and a hold needs Booking's live price and bookability; an event would arrive too late. Both stay one hop and query only. Any other two-way pair is a design error;
  - the port is required (plain constructor injection), never optional: a missing implementation fails at startup instead of silently ignoring part of a request.
- **No CQRS.** One model per module, used for both reads and writes. No separate read models, command/query buses, query handlers, or event-sourced projections. Searches use the same repositories as writes.

## 3. Module boundaries (Spring Modulith)

- Every direct sub-package of `com.carsharing` is a module. A module's **root package is its public API**; everything in its sub-packages (`api`, `application`, `domain`) is internal.
- Exposed to other modules, and nothing else:
  - `<module>.events`: event records other modules may listen to, marked `@NamedInterface("events")` in `package-info.java`.
  - Interfaces in the module root: query ports and open host services (`listing.ListingAvailability`, `listing.TripsUnderWay`, `listing.ListedCars`, `hosts.PayoutReadiness`, `inspections.TripDamages`, `claims.ClaimPayments`). See section 2 for when a synchronous query is allowed.
- Each module declares its allowed dependencies in `package-info.java` with `@ApplicationModule(allowedDependencies = {...})`.
- **Dependency direction (no cycles):** `hosts` ← `listing` ← `booking`, and `renters` ← `booking`. `renters` and `hosts` never depend on each other or on anything but `shared`.
  - Listing listens to Hosts' events (`HostActivated` enrolls the host; `HostSuspended`, `HostTerminated`, `HostClosed` stop listing, `HostReinstated` lets the host list again; `HostPublicProfileChanged` fills `HostProfile`, section 20) and ignores renters.
  - Booking listens to Renters' events (`DriverLicenseVerified`, `RenterSuspended`, `RenterTerminated`, `RenterClosed`, `RenterReinstated`), to Hosts' `HostPublicProfileChanged` (its `TripHost` copy, section 20) and `HostTerminated` (ends the host's open trips, section 25) and to Listing (`CarListed`, `ListingPriceChanged`, `ListingBookingTermsChanged`, `ListingSummaryChanged`, `ListingPaused`, `ListingDelisted`, `ListingRemoved`), and ignores hosts. `RemovedCarsListener` cancels a car's upcoming confirmed trips when the host delists it (`ListingDelisted` cause `HOST`) or our team removes it (`ListingRemoved`), car removal v1 (`docs/listing/car-removal-v1-trips-under-way-and-upcoming.md`).
  - Booking listens to its own events: `BookingEventsListener` releases a cancelled booking's dates (`BookingCancelled`) and shortens the reservation of a trip ended early (`TripEndedEarly`), `BookingRequestsListener` declines overlapping open requests (`BookingConfirmed`, `DatesBlocked`), and `BookingRequestExpiryJob` (`@Scheduled`, `shared.infrastructure.config.SchedulingConfig`) expires unanswered ones; `EarlyReturnDayJob` closes early returns whose day has passed.
  - Notifications listens to Renters (`RenterRegistered`, `DriverLicenseVerified`, `LicenseCheckNeedsRetry`, `RenterSuspended`, `RenterTerminated`, `RenterReinstated`), Hosts (`HostRegistered`, `HostActivated`, `HostSuspended`, `HostTerminated`, `HostReinstated`) and Booking (`BookingRequested`, `BookingConfirmed`, `BookingDeclined`, `BookingRequestExpired`, `TripStarted`, `BookingCancelled`, `BookingCompleted`, `EarlyReturnRequested`, `EarlyReturnAccepted`, `EarlyReturnDeclined`, `EarlyReturnMissed`) and Listing (`ListingRemoved`, `ListingRestored`, support v6), and keeps its own copy of how to reach renters, hosts and support agents from their contact snapshot events (`RenterContactDetailsChanged`, `HostContactDetailsChanged`, section 13a, `AgentContactDetailsChanged`); it asks no module. Nothing depends on Notifications.
  - Trip inspections (`inspections`) depends on Booking's root (only to implement `booking.TripInspections`), `booking :: events`, `media :: events` and `shared`; Booking never depends on it. Booking asks its own port `booking.TripInspections` (implemented in `inspections`) before a trip starts or ends; Inspections keeps its own copy of each trip (`Trip`, from `BookingConfirmed`, `TripStarted`, `EarlyReturnAccepted`, `EarlyReturnMissed`, `BookingCancelled`, `BookingCompleted`) and never asks Booking (section 17, context map decisions v1).
  - Favourites (`favourites`) depends on Listing's root (`listing.ListedCars`), `listing :: events` and `shared`; nothing depends on it. It keeps its own copy of listed cars from Listing's events and asks `listing.ListedCars` only the first time a renter saves a car it has no copy of (section 18).
  - Messaging (`messaging`) listens to Booking's events (`BookingRequested`, `BookingConfirmed`, `BookingDeclined`, `BookingRequestExpired`, `BookingCancelled`, `TripStarted`, `BookingCompleted`, `EarlyReturnRequested`, `EarlyReturnAccepted`, `EarlyReturnDeclined`, `EarlyReturnWithdrawn`, `TripEndedEarly`, `EarlyReturnMissed`) and keeps display names from the contact snapshot events (`RenterContactDetailsChanged`, `HostContactDetailsChanged`, section 13a), read through its own port `IParticipantDirectory` (section 19); hosts' photos come from `HostPublicProfileChanged` (section 20). It also listens to `media :: events` (`ImageProcessed`, `ImageRejected`) for photos in messages. Nothing depends on it.
  - Reviews (`reviews`) listens to Booking's `BookingCompleted` (opens the review period), keeps its own copy of each booked trip (`BookedTrip`, `reviews.trips`, from `BookingRequested`, `BookingConfirmed`, `TripEndedEarly`, `BookingCancelled`, `BookingCompleted`; migration step 6, D4) read through its port `ITripDirectory` (it no longer asks `booking.Trips`), and keeps names from the contact snapshot events (`RenterContactDetailsChanged`, `HostContactDetailsChanged`, section 13a) (port `IReviewerDirectory`). Notifications listens to `reviews :: events` (`CarReviewSubmitted`, `RenterReviewSubmitted`, `TripReviewsPublished`). Nothing else depends on it (section 21).
  - Support (`support`) keeps its own copy of each booked trip (`KnownTrip`, `support.trips`, from Booking's events; migration step 7, D4) read through its port `ITripDirectory` (it no longer asks `booking.Trips`), keeps names and emails from the contact snapshot events (`RenterContactDetailsChanged`, `HostContactDetailsChanged`, section 13a) on its `RequesterStanding` (port `IRequesterDirectory`), asks Listing's open host service `listing.ListedCars` (port `ICarDirectory`, `carOnRecord`: any status) for a case about a car (support v6; over HTTP from the support service since step 7, section 31), listens to `payments :: events` (`TripPaymentRefundFailed`, `TripPaymentDisputed`) and `balances :: events` (`PayoutFailed`) to open internal cases, to `claims :: events` and Payments' `ClaimChargePaid` to keep a case following each damage claim (claims v2), and to `renters :: events` / `hosts :: events` (`...Suspended`, `...Terminated`, `...Reinstated`, `...Closed`) to keep each requester's standing and mark its cases. Notifications listens to `support :: events` (`SupportCaseOpened`, `SupportReplyPosted`, `SupportCaseSolved`, `SupportReplyOverdue`) and keeps agents' emails from Support's `AgentContactDetailsChanged` (port `IAgentDirectory`). Nothing else depends on it (section 25).
  - Damage claims (`claims`) asks Booking's open host service `booking.Trips` (port `ITripDirectory`), Inspections' open host service `inspections.TripDamages` (port `ITripDamageDirectory`: the damage a trip's inspections found) and keeps names from the contact snapshot events (`RenterContactDetailsChanged`, `HostContactDetailsChanged`, section 13a) (port `IPartyDirectory`), and listens to `media :: events` for the hosts' photos. It owns the port `claims.ClaimPayments` (what the renter paid), implemented by Payments, so it never depends on Payments. Notifications listens to `claims :: events` (`DamageClaimFiled`, `DamageClaimAnswered`, `DamageClaimDecided`, `DamageClaimWithdrawn`), Support keeps a case for each claim from them, and Payments asks the renter to pay from `DamageClaimAnswered` (accepted) and `DamageClaimDecided` (approved, claims v2). Notifications and Support also listen to Payments' collection events about unpaid claims (claims v3). Nothing depends on the module itself except Payments, which implements its port (section 26).
  - Media depends only on `shared` and knows no other module. Modules that use images keep only image ids and may listen to `media :: events` (`ImageProcessed`, `ImageRejected`).
  - Hosts and Listing listen to `media :: events` (`ImageProcessed`, `ImageRejected`) and keep local copies of their hosts' processed public images (`hosts.uploaded_images`, `listing.host_images`).
  - Hosts verifies phone numbers itself: its own technical port `hosts.application.port.IPhoneVerification` with the adapters in `hosts.infrastructure.verification` (`FakePhoneVerification`, `TwilioVerifyPhoneVerification`; `app.hosts.phone-verification.*`). A generic capability, not another module, so Hosts never calls Notifications (context map decisions v1; the old command port `hosts.HostPhoneVerifier` is gone).
  - Balances listens to Hosts' `HostRegistered` and `HostEmailChanged` (its `PayoutHost` copy: the email the payout provider writes to) and implements Hosts' port `hosts.PayoutReadiness`; it never asks Hosts. Hosts asks `PayoutReadiness` only while the host is onboarding.
  - Notifications also listens to Booking's `PickUpReminderIssued` and `ReturnReminderIssued` (issued by Booking's `TripReminderJob`, section 13).
  - `vehiclecatalog` depends only on `shared`, has no tables and no events; only the frontend calls it.
  - Listing never depends on Booking. When Listing needs something Booking owns (date availability for search), Listing defines a query port in its root package and Booking implements it (dependency inversion). `ListingServiceImpl` injects `ListingAvailability` as a required dependency; Booking answers from its own calendars only. Since migration step 9 the catalog service asks it over HTTP (`POST /internal/v1/car-availability`, one batched question per search, D2); when Booking does not answer in 300 ms the search shows its hits with `datesChecked: false` (Booking still checks the dates at booking, section 31).
- `com.carsharing.shared` is the shared kernel (`@ApplicationModule(type = OPEN)`): `BaseEntity`, `BaseAggregateRoot`, `DomainEvent`, the shared value objects `Money`, `DateRange`, `Email`, `PersonName`, `PhoneNumber`, domain exceptions, auditing, the security setup (`shared.security`, `shared.infrastructure.security`), the global exception handler and `SharedMappingConfig`. Keep it tiny; it never depends on another module.

## 4. Layers inside a module

```
api  ──▶  application  ──▶  domain
```

| Layer | Responsibility | May depend on | Must NOT contain |
|---|---|---|---|
| `api` | REST controllers only: HTTP mapping, `@Valid`, `@CurrentAccount`, status codes | `application` (services and `dto`), `shared` | Mapping code, domain types, business rules, JPA, repositories |
| `application` | Use cases (application services): take request DTOs, map them to domain values, load the aggregate, call domain behavior, save it (which publishes its events), map the result to a response DTO. Owns transactions. Request/response DTO records (`dto`) and DTO mappers (`mapper`). Listeners for other modules' events. Ports implemented for other modules | `domain`, `shared` | HTTP types, JPA queries, business rules |
| `domain` | Aggregates, entities, value objects, repository interfaces (Spring Data), query specifications, domain exceptions | `shared.domain`, its own `events`, Spring Data (`Repository`, `Specification`), and the persistence annotations listed in section 8a | Web, Jackson, MapStruct, application services, business rules spread outside the aggregates |

Rules:
- **Mapping happens in the application service, not in the controller.** Controllers receive request records, pass them (with path IDs and the acting account as `UUID`) to a service, and return the response record they get back. Controllers never see an aggregate or a domain value object.
- Controllers call application services only, never repositories or mappers.
- Public application service methods take request DTOs / `UUID`s and return response DTOs, never aggregates or JPA entities. Services used only by event listeners (for example `ICarCalendarService`) take domain values.
- **One model.** The aggregates are the persisted model: there are no separate JPA entity classes, persistence mappers or repository adapters (section 8a). Infrastructure-only code (Spring config, auditing) lives in `shared`; a module's own technical adapters live in `<module>.infrastructure` (for example the repository fragment `listing.infrastructure.persistence.ListingCityCountsImpl`, section 8).
- The acting account comes from the access token: a controller parameter `@CurrentAccount UUID actor` (the token's `sub`) or `@CurrentAccount AuthenticatedUser user` (id, kind, name, email). Controllers pass it to services. Never read it from a header or the request body. Auditing never reads it in business code: see section 10.

## 4a. Services behind interfaces, dependency injection and Lombok

- **Every application service is accessed through an interface** (same convention as the course services): `application/service/IListingService` is the access point, `application/service/impl/ListingServiceImpl` implements it and carries `@Service` and `@Transactional`. Controllers, listeners and other services depend only on the `I...Service` interface, never on an `...Impl`.
- **Dependency injection by constructor only.** Beans declare their dependencies as `private final` fields and use Lombok `@RequiredArgsConstructor`. No `@Autowired` fields or setters, and never `new` a service, repository, mapper or other bean.
- **Lombok usage:** `@RequiredArgsConstructor` on Spring beans; `@Getter` on aggregates and entities. Records stay plain records. Persisted aggregates and entities also get `@NoArgsConstructor(access = AccessLevel.PROTECTED)`, for JPA only. Never `@Setter`, `@Data`, `@Builder` or a public no-arg constructor on domain classes.

## 4b. Security and roles

One security setup for the whole application, in the shared kernel. No module has its own security code.

- **Who may log in where:** three Keycloak realms, three user bases. `renters` (self sign-up), `hosts` (self sign-up), `staff` (no sign-up, accounts created by an admin). Each realm has the client `carsharing-web` (the Next.js app, code flow + PKCE) and `carsharing-dev-cli` (password grant, local scripts only). Realm files: `deploy/compose/keycloak/realms/*.json`, imported on the first start.
- **Roles:** each realm gives every user one realm role as its default role: `RENTER`, `HOST` or `STAFF`. The staff realm also has `SUPERVISOR` (support v6), given by an admin only (`scripts/keycloak-staff-roles.sh` for an existing Keycloak): supervisors terminate renter and host accounts and read the staff audit log. `AccountKind.extraRoles()` lists such roles; the converter grants `ROLE_SUPERVISOR` only together with the realm's own role. `SecurityConfig` trusts exactly the three issuers (explicit allow-list, `JwtIssuerAuthenticationManagerResolver`), checks signature, expiry, issuer and audience `carsharing-api`. `RealmJwtAuthenticationConverter` grants `ROLE_<role>` only when the token carries its own realm's role (`realm_access.roles`), so a role and an issuer that don't match grant nothing.
- **Identity is (issuer, sub), never the email.** The issuer fixes the kind (`AccountKind`), the `sub` is the account id inside it. Emails are not unique across kinds.
- **What goes where:**
  | Question | Where |
  |---|---|
  | Is the token valid, and may this kind of account call this endpoint at all? | `SecurityConfig` URL rules (`/api/v1/renters/**` RENTER, `/api/v1/hosts/**` and listing writes HOST, `/api/v1/admin/**` STAFF, `POST /bookings` RENTER, ...) |
  | Who is calling? | `@CurrentAccount` / `CurrentUser` |
  | Is this the caller's own resource? | the application service now (pure ownership), or the aggregate when ownership is a business rule (`Listing.ensureOwnedBy`) |
  | Does the business allow it (verified license, active host, no overlap)? | the aggregate (`renter.ensureCanRent`, `host.ensureCanList`) |
- **Account linking:** the first login calls `PUT /api/v1/renters/me` or `PUT /api/v1/hosts/me`, which opens the account with id = `sub` (idempotent; later calls copy name and email from the token).
- **Name, email and password are changed through our API, not Keycloak's screens** (`docs/accounts/account-settings-v1-in-app-identity-changes.md`). Keycloak stays the login store; the account modules change it through the port `shared.security.ILoginAccounts` (adapter `shared.infrastructure.security.keycloak.KeycloakLoginAccounts`: Admin REST API with the confidential client `carsharing-api-admin` per realm, client-credentials token cached; config `app.security.keycloak.*`, bound by `LoginAccountsConfig`). Since migration step 10 these classes live only in the accounts service (step 11 removed the monolith's copy), not in the platform library; `LoginAccountsUnavailableException` is a `ServiceUnavailableException` (503). Set the client up with `scripts/keycloak-admin-clients.sh` (idempotent; the realm files only apply on a first import).
  - Each module keeps the rule in its aggregate (`changeName`, `requestEmailChange`, `confirmEmailChange`, `cancelEmailChange`, `passwordChanged`), changes Keycloak after the aggregate accepted the change and saves last, so a Keycloak failure (503, `LoginAccountsUnavailableException`) leaves the account unchanged.
  - Email changes wait for a link: `PendingEmailChange` (new email, SHA-256 of a random 32-byte token, 24 h) on the account; the raw token only travels in `…EmailChangeRequested` to Notifications. Confirming changes the email, username and `emailVerified` in Keycloak (409 there becomes a `newEmail` field error).
  - Sensitive changes need the current password, checked by `ICurrentPasswordCheck` (password grant through the realm's password-only direct grant flow, the session is logged out at once; 5 wrong passwords in 15 minutes per account → 429 with `Retry-After`, counted in Redis so every replica agrees; without Redis the check goes on uncounted). A password change signs out every other session of the account (the token's `sid` is kept).
- **Refresh tokens** are rotated and single-use (`revokeRefreshToken`, max reuse 0). The frontend refreshes them; the API only ever sees access tokens (5 minutes).

## 5. Project layout

```
peer-2-peer-car-sharing/                      a Maven multi-module build since migration step 1 (tag v1-modular-monolith = the single-module layout)
├── CONVENTIONS.md, README.md, pom.xml (carsharing-parent: versions, BOMs, plugin configuration), mvnw
├── deploy/compose/                           PostgreSQL, Keycloak, Kafka, S3Mock, smtp4dev, Grafana LGTM for local development (keycloak/realms:
│                                             realm imports; docker-compose.apps.yml: the gateway and the services as containers;
│                                             docker-compose.side-by-side.yml: a second Kafka, smtp4dev, Grafana and the apps for the microservices branch)
├── gateway/src/main/java/com/carsharing/gateway   the API gateway (artifact carsharing-gateway), section 29
├── contracts/<module>-events                 events of an extracted service or of a module it follows, in their original
│                                             package (section 31): media, renters, hosts, listing, booking, payments, claims, reviews, support,
│                                             messaging, balances
├── services/media                            the media service (artifact carsharing-media, port 8082), section 31
├── services/notifications                    the notifications service (artifact carsharing-notifications, port 8083), section 31
├── services/community                        Messaging and Reviews (artifact carsharing-community, port 8084, /ws), section 31
├── services/support                          Support and the staff audit log (artifact carsharing-support, port 8086), section 31
├── services/catalog                          Listing, Favourites, the vehicle catalog (artifact carsharing-catalog, port 8088), section 31
├── services/accounts                         Renters and Hosts (artifact carsharing-accounts, port 8089), section 31
├── services/trips                            Booking, Payments, Inspections, Damage claims, Balances (artifact carsharing-trips, port 8081):
│                                             the monolith until step 11 (tag v1-modular-monolith and the ms-step tags keep its history)
├── shared-lib
│   ├── kernel/src/main/java/com/carsharing/shared/domain      BaseEntity, BaseAggregateRoot, DomainEvent, Money, DateRange, exceptions, Guard
│   └── platform/src/main/java/com/carsharing/shared            the rest of the open shared kernel (one Modulith module "shared" with the kernel):
│       ├── package-info.java                 @ApplicationModule(type = OPEN)
│       ├── api                               GlobalExceptionHandler, ErrorResponse
│       ├── audit                             AuditAwareImpl (who performs the action), Envers AuditRevision + listener
│       ├── security                          AccountKind, AuthenticatedUser, @CurrentAccount, CurrentUser
│       └── infrastructure/{config,security,messaging}  SharedMappingConfig, WebConfig, OpenApiConfig; SecurityConfig, converter, properties; Kafka externalization
└── services/<name>/src/main                  every service has the same shape (here the Trips service)
    ├── java/com/carsharing
    │   ├── TripsApplication.java
    │   ├── booking | inspections | payments | balances | claims   (other services: renters, hosts, listing, favourites, vehiclecatalog,
    │   │                                                          media, notifications, messaging, reviews, support)
    │   │   ├── package-info.java             @ApplicationModule(allowedDependencies = ...)
    │   │   ├── events                        @NamedInterface("events"): published event records
    │   │   ├── api/controller
    │   │   ├── application/{service (I...Service), service/impl (...ServiceImpl), dto, mapper, listener}
    │   │   ├── domain/{model,repository,exception}
    │   │   └── infrastructure                technical adapters of the module (storage, providers, repository fragments)
    └── resources
        ├── application.yml
        └── db/migration/{shared,booking,inspections,payments,balances,claims}   (other services: platform/ + their schemas)
```

- Package names never change when code moves between Maven modules (plan v1, rule 9). A library never depends on a service.
- `./mvnw -DskipTests package` builds everything; `./mvnw -pl services/trips -am spring-boot:run` builds the libraries
  and runs the Trips service (`spring-boot.run.skip` is true everywhere but in deployables). `.env.local` is read from
  the service's folder or the repository root.

## 6. Records

Use Java records for:
- **DTOs**: every request and response body.
- **Value objects**: `Money`, `DateRange`, `Car`, `RentalTerms`, `Location`, `DriverLicense`, and so on, each annotated `@Embeddable`. Typed IDs (`RenterId`, `ListingId`, ...) are `@Embeddable` records that `implements Serializable`. Validate invariants in the compact constructor (use `Guard`) and throw a domain exception when invalid. They are stored as embedded columns of their aggregate's table.
- **Domain events**.
- **Application-layer inputs/outputs** that group domain values (for example `ListingDetails`, `ListingSearch`, `ListingMatch`).

Do not use records for:
- **Aggregates and entities**: classes with private (non-final) fields, Lombok `@Getter`, no setters (never `@Setter`, `@Data` or `@Builder`), and behavior methods named in the ubiquitous language (`booking.cancel(...)`, not `booking.setStatus(CANCELLED)`). Write a getter by hand only when it must return a defensive copy (for example `Listing.getFeatures()`, `CarCalendar.getReservations()`).

## 6a. Null checks

- Required values in value objects and aggregates go through `Guard.notNull(x, "x")` (also `Guard.notBlank`, `Guard.isTrue`). A broken invariant is a `BusinessRuleViolationException`, which the client gets as 422.
- Everywhere else, never write `x == null` or `x != null`. Use `java.util.Objects`:
  - `Objects.isNull(x)` / `Objects.nonNull(x)` in conditions, and `Objects::nonNull` in streams;
  - `Objects.requireNonNullElse(x, fallback)` instead of `x == null ? fallback : x`;
  - `Optional` for a value a method may not return.

## 7. Mappers

Mappers sit at the boundary between the API records and the domain. All mappers are **MapStruct** interfaces annotated `@Mapper(config = SharedMappingConfig.class)`:

| Mapper | Lives in | Converts between |
|---|---|---|
| `XxxDtoMapper` | `<module>.application.mapper` (used by the application service) | request DTO → domain values; aggregate → response DTO |

- There is **no persistence mapper**: the aggregate is the persisted model (section 8a).
- `SharedMappingConfig`: Spring component model and `unmappedTargetPolicy = ERROR` (an unmapped field fails the build).
- Mappers never create or change aggregates; aggregates are created by their factory methods and changed by their business methods.
- Typed IDs ↔ `UUID` and `Money` are converted with small `default` methods in the mapper.
- Mappers contain no business logic and no repository calls, and never map another module's types.

## 8. Aggregates and DDD rules

- One repository per aggregate root: an interface in `domain.repository` that extends Spring Data's bare `Repository<Aggregate, AggregateId>`. Spring Data implements it; declare only the methods the domain needs (`save`, `findById`, finders). Repositories have **no delete methods**. Search queries are Spring Data `Specification`s next to the repository (`ListingSpecifications`). A query that a `Specification` cannot express (grouping, counting) is a Spring Data custom fragment: its interface sits in `domain.repository` and the repository extends it (`ListingCityCounts`, returning the record `CityCount`), its implementation `<Fragment>Impl` uses the Criteria API in `<module>.infrastructure.persistence` (`ListingCityCountsImpl`), so the domain still holds no JPA query. Spring Data looks for fragment implementations only in the fragment interface's package, so each one is registered in `src/main/resources/META-INF/spring.factories`, keyed by the repository interface.
- Reference other aggregates by ID, never by object, and never across modules by JPA relationship or foreign key.
- Create aggregates through static factory methods (`Listing.draft(...)`, `Booking.confirm(...)`) that enforce invariants.
- **Business rules live in the aggregates.** Every decision about what is allowed (who may list, who may book, whether a booking can be cancelled, whether dates overlap) is a method on the aggregate that throws a domain exception, for example `renter.ensureCanRent(period)` or `host.ensureCanList()`. Application services never make that decision with their own `if`/`throw`.
- **Services stay thin:** load the aggregate(s), call one business method, save, map the result. Checks that need a repository (email uniqueness) are the only rule-related code allowed in a service.
- **Base classes hold technical concerns only.** `BaseEntity` and `BaseAggregateRoot` contain id-based equality, `version`, created/updated by and at, the soft-delete flag and domain-event recording. Never put business rules or business state in them.
- **Ownership and security checks.** Role checks are Spring Security's (section 4b). A pure ownership check ("is this booking the caller's?") stays in the application service. When ownership is itself a business rule of the aggregate (only the owning host changes a listing: `Listing.ensureOwnedBy`), it lives in the aggregate.
- One aggregate changed per transaction. There are three documented exceptions:
  - `BookingServiceImpl.book` for instant bookings: `CarCalendar` guards the no-overlap rule and the new `Booking` is created from its result, so both commit together. A request (`REQUESTED`) only reads the calendar and saves the new booking.
  - `BookingServiceImpl.accept`, for the same reason: the calendar reserves the requested dates and `Booking.accept` confirms the booking only if it could.
  - Local copies of images, updated from Media's events: Listing's `HostServiceImpl.imageProcessed` saves the `HostImage` and every `Listing` of that host that shows the photo, `HostServiceImpl.imageRejected` every such `Listing`; Hosts' `HostAccountServiceImpl.imageProcessed` saves the `UploadedImage` and the uploader's `HostAccount` (profile photo). They only copy Media's facts into local copies, are idempotent (an older or equal `specVersion` changes nothing) and decide no business rule, so a redelivered event repeats them safely and no use case waits on them.

  - Favourites' `FavouriteServiceImpl.save`, only for a car listed before Favourites existed: it asks `listing.ListedCars` once and stores the `Car` copy with the new `Favourite`. The copy only repeats Listing's facts; Listing's events keep it up to date after that.
  - `ConversationServiceImpl.send` and `BookingNewsServiceImpl.record` (Messaging): the `Conversation` numbers the new `Message` (its sequence) and both are saved together; the conversation row is locked (`findForPosting...`, `PESSIMISTIC_WRITE`) so concurrent messages get consecutive numbers.
  - Support's `SupportCase` and its `CaseEntry`s (`SupportCaseServiceImpl`, `StaffCaseServiceImpl`, `InternalCaseServiceImpl`): the case numbers each new entry (its sequence) and both are saved together, the case row locked (`findForPosting...`, `PESSIMISTIC_WRITE`), like Messaging's `Conversation` and `Message`.
  - Messaging's `ParticipantImageServiceImpl.imageKnown` (after its own `ParticipantImageChanged`): saves every `Message` of that uploader still waiting for the image, only to refresh the `awaitingPhotos` hint and push it again (same kind of local image copy as Listing's and Inspections'); it decides no rule and is idempotent.

  Everything else that touches a second aggregate does it from an event, in its own transaction: cancelling changes only the `Booking`, and Booking's own listener `BookingEventsListener` releases the reservation on the `CarCalendar` when it hears `BookingCancelled` (until then the dates stay blocked, the safe side). Accepting a request or blocking days declines the overlapping open requests one by one, each in its own transaction (`BookingRequestsListener` → `IBookingRequestService`, `REQUIRES_NEW`); the expiry job does the same per request.
- **Keep aggregates bounded.** A child collection that only grows (no deletes) must not be loaded whole forever. `CarCalendar.reservations` loads only reservations that have not ended (`@SQLRestriction("end_date >= current_date - 2")`) and `CarCalendar.blocks` those of the last 25 months (host performance looks back 24 months); older rows stay in the table and history. Past trips are read from `Booking`, never from the calendar.
- Concurrency is protected by optimistic locking (`version`); a conflict returns HTTP 409.
- Entities inside an aggregate (`Reservation` in `CarCalendar`) are created and changed only by their root (package-private methods), and refer to their root by ID, never by object.

## 8a. One model: aggregates are the JPA entities

The aggregates are both the domain model and the JPA model, mapped with plain JPA annotations. There are no separate entity classes, persistence mappers or repository adapters.

- **Aggregate root:** `@Entity @Table(name, schema) @Audited @SQLDelete @SQLRestriction @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)`, `extends BaseAggregateRoot`. The protected no-arg constructor exists only for JPA; code creates aggregates through their static factories.
- **Id:** a typed-ID record as `@EmbeddedId` with `@AttributeOverride(name = "value", column = @Column(name = "id"))`. References to other aggregates are the same records as `@Embedded` with an override (`host_id`, `listing_id`, ...).
- **Value objects:** `@Embeddable` records, used as `@Embedded` fields. Column names come from the record components (`firstName` → `first_name`); rename with `@AttributeOverride` on the field (`Money` as `daily_price_amount`/`daily_price_currency`), or with `@Column`/`@Enumerated(EnumType.STRING)` on the record component when the default is always wrong (`Car.year` → `production_year`, enums as strings). An embedded value whose columns are all NULL loads as `null` (`RenterAccount.driverLicense`).
- **Fields** are private and not `final` (Hibernate sets them when loading). `equals`/`hashCode` come from `BaseEntity` (same type and same id); each class exposes its typed id through `getId()`.
- Collections of plain values and small value objects (features, photos) are JSONB columns with `@JdbcTypeCode(SqlTypes.JSON)`.
- Only these persistence annotations are allowed in `domain`: `jakarta.persistence` mapping annotations, Hibernate `@SQLDelete`, `@SQLRestriction`, `@JdbcTypeCode`, Envers `@Audited`/`@NotAudited`. No JPA queries or `EntityManager` in the domain.
- Invariants are enforced by the factory and business methods, which are the only way to change state.

## 9. Domain events

- Records implementing `shared.domain.DomainEvent` (`eventId`, `occurredAt`), named in the past tense: `CarListed`, `BookingConfirmed`, `HostRegistered`, `DriverLicenseVerified`.
- They live in `<module>.events` and carry IDs and plain values only (plus `Money`).
- Aggregates record events with `registerEvent(...)` (from `BaseAggregateRoot`). Spring Data publishes them when the application service calls `repository.save(aggregate)` (`@DomainEvents` / `@AfterDomainEventPublication`), inside the same transaction. Always save a changed aggregate through its repository, even when it is already managed, so its events are published.
- Other modules listen with `@ApplicationModuleListener` (asynchronous, own transaction, after commit), in `<module>.application.listener`. A module may also listen to its own events to change a second aggregate of its own in a separate transaction (`booking.application.listener.BookingEventsListener`).
- The **Event Publication Registry** (`spring-modulith-starter-jdbc`, table `public.event_publication`) is the outbox: each publication is stored with the business transaction, marked complete when the listener succeeds, and republished on restart if it was not.
- Listeners must be idempotent: an event can be delivered more than once.
- Published events are a contract: never break them silently. When a module is extracted into its own service, its events are externalized to a broker without changing their shape.
- **Externalized events (section 28):** an event that a module in another future service listens to is annotated `@Externalized("carsharing.<module>.<aggregate>::#{<aggregateId>()}")` and mirrored to Kafka. When you add a listener in another future service (`docs/architecture/microservices-grouping-v2-review-media-first.md`) to an event that is not annotated yet, annotate it. Its JSON shape may only grow (section 28).

## 10. No hard deletes, auditing and change history

Every aggregate root extends `shared.domain.BaseAggregateRoot` (which extends `shared.domain.BaseEntity`); entities inside an aggregate extend `BaseEntity`. Each is annotated:

```java
@Entity
@Table(name = "bookings", schema = "booking")
@Audited                                                                   // Envers change history
@SQLDelete(sql = "UPDATE booking.bookings SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")                                         // hide soft-deleted rows
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)                         // for JPA only
public class Booking extends BaseAggregateRoot { ... }
```

- **No hard deletes.** Rows are never physically removed. Business "removal" is a state change in the domain (`Listing.delist()`, `Booking.cancel()`, `RenterAccount.close()`, `HostAccount.suspend()`, a released `Reservation` keeps its row with `active = false`). `@SQLDelete` is the safety net that turns any accidental delete into a soft delete. Child collections (`CarCalendar.reservations`) only ever grow; children are changed in place, never removed (no `orphanRemoval`).
- **Who and when** (same pattern as the course services): `BaseEntity` has `createdAt`/`createdBy` (`updatable = false`) and `updatedAt`/`updatedBy` (`insertable = false`, so they stay empty until the first update), filled by Spring Data auditing (`AuditingEntityListener`). Who performed the action is registered in one place, `shared.audit.AuditAwareImpl` (`@Component("auditAwareImpl") implements AuditorAware<String>`), enabled with `@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")` on `CarSharingApplication`. It returns the principal name of the access token, `<kind>:<sub>` (for example `host:9f8e...`, `staff:...`), `SYSTEM` outside a request (event listeners) and `ANONYMOUS` for an unauthenticated request (public endpoints).
- **Staff audit log** (support v6, `docs/support/support-system-v6-plan-staff-actions-claims-audit.md`): every staff request to `/api/v1/admin/**` is recorded by the filter `shared.infrastructure.audit.StaffActionRecorder` (after Spring Security, after the response, own transaction; a failure to record is logged, never breaks the request) in the append-only `audit.staff_actions` (`StaffAction`; triggers refuse UPDATE, DELETE, TRUNCATE; no Envers; kept by the support service since migration step 7, section 30): who (`staff_id`, name), kind `CHANGE` (any non-GET, with its body cut at 2000 characters), `SEARCH` (GET with `q`, and reading the log itself) or `VIEW` (GET of one thing, once per 10 minutes per staff member and target), the route pattern, target kind and id, the support case it was done for (header `X-Support-Case`, or the case itself), status. Requests Spring Security refuses never reach it. Read by supervisors at `GET /api/v1/admin/audit-log` (`IStaffAuditLog`, filters `staffId`, `targetKind`, `targetId`, `caseId`, `kind`, `from`, `to`, paged).
- **Full change history.** Hibernate Envers writes every version of every row to `<module schema>.<table>_aud` (for example `booking.bookings_aud`), next to the table it tracks, so a module takes its history with it when it is extracted. Each entity names its history table explicitly: `@AuditTable(value = "<table>_aud", schema = "<module>")`. Each version has `revtype` (0 insert, 1 update, 2 delete) and a revision in the shared `audit.revisions` holding the time and `changed_by` (technical, like `public.event_publication`). `AuditRevisionListener` takes `changed_by` from the same `AuditorAware`, so both always agree.
- Every new aggregate or entity needs its table **and** its `<module schema>.<table>_aud` table in the Flyway migration, plus `@AuditTable` on the class.
- `BaseEntity` has getters only; Spring Data auditing, Hibernate and the database fill its fields.

## 11. Naming

- Use the ubiquitous language of each module in class, method, and field names. The same word can mean different things in different modules: do not share domain classes between modules; only `shared` is common.
- **Enums live in an `enums` package of their layer**: `<module>/domain/enums` (`BookingStatus`, `FuelType`), `<module>/application/enums` (`BookingRole`), `shared/<area>/enums` (`shared/security/enums/AccountKind`). Exception: an enum in a module's root package is part of its public API (`notifications.EmailTemplate`) and stays there. Records are not grouped by kind: value objects, DTOs and events stay with the concept they belong to.
- Suffixes: `XxxController`, `IXxxService` / `XxxServiceImpl` (application), `XxxRequest` / `XxxResponse` / `XxxDto` (DTOs), `XxxDtoMapper`, `XxxRepository`, `XxxEventsListener`. Aggregates carry no suffix (`Booking`, not `BookingEntity`).
- Typed IDs as records wrapping `UUID` and annotated `@Embeddable`: `RenterId`, `HostId`, `ListingId`, `BookingId`. Each module defines its own (Renters/Hosts, Listing and Booking each have their own `HostId`/`RenterId` for their own view of that account).
- REST paths: plural nouns, kebab-case, versioned (`/api/v1/bookings`). State changes are sub-resources named as nouns: `POST /listings/{id}/publication`, `POST /bookings/{id}/cancellation`.
- Database: snake_case, plural table names, one schema per module.

## 12. Database and Docker

- One PostgreSQL container with two databases, `carsharing` (the app) and `keycloak`, plus the Keycloak container (port 8180, under `/auth`; the browser reaches it as http://localhost:3000/auth through the frontend, which is also the tokens' issuer), for local development: `docker compose -f deploy/compose/docker-compose.yml up -d`. Keycloak loads the login theme jar built in the frontend repo (`keycloak-theme/`), see README.
- **One schema per module** (`renters`, `hosts`, `listing`, `booking`, `inspections`, `payments`, `balances`, `favourites`, `messaging`, `reviews`, `support`, `claims`, `media`, `notifications`) plus `audit`, which holds only `audit.revisions` (when and who of each Envers revision); each module's `_aud` history tables live in its own schema. Notifications' schema holds only its contact copies (section 13a).
- Kafka (`apache/kafka`, one KRaft node, `localhost:9092`, auto-creation off) and kafbat kafka-ui (http://localhost:8085) carry the externalized events (section 28).
S3Mock (`adobe/s3mock`, port 9090, bucket `carsharing-media` created on start) stands in for Amazon S3 locally; only `app.media.*` differs between S3Mock and AWS. A module's entities map only to its own schema (`@Table(schema = "...")`). No joins, views or foreign keys across module schemas.
- Flyway migrations live in `services/<service>/src/main/resources/db/migration/<module>/` (each service its own history, section 31). In the Trips service version numbers are global (`V16__...`, `V17__...`), whatever the folder. Never edit an applied migration; add a new one.
- **Baselines (migration step 1, fresh database):** the old history V1..V167 was squashed into `shared/V1__platform_baseline.sql` (`audit` schema, `public.event_publication`) and one `<module>/V<n>__<module>_baseline.sql` per module schema (V2 renters ... V15 media), so each module takes one file to its service. New migrations start at V16 (step 3: `shared/V16__shedlock_and_messaging_inbox.sql`, step 6: `reviews/V17__reviews_trip_copies.sql`, step 7: `support/V18__support_trip_copies.sql`, step 11: `shared/V19__retire_extracted_module_schemas.sql` renames the departed modules' schemas to `retired_<module>`, Trips then took V20 to V22 for extra mileage v1 (booking, payments, balances), next free in Trips V23; catalog took `listing/V4`, next free V5). The old migrations (and the version ranges in section 16) are in Git history (tag `v1-modular-monolith`).
- Credentials come from environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`) with local defaults in `application.yml` and `deploy/compose/.env.example`.

## 13. Notifications

Since migration step 5 Notifications runs as its own service (`services/notifications`, section 31); its code left
the monolith in step 11. Change Notifications in the service only.

- **Own contact copies, no queries** (migration step 0b, section 13a). Events carry ids (role-specific: `renterId`, `hostId`); when Notifications sends, it reads its own copy of the account's contact (`notifications.recipient_contacts`, `notifications.agent_contacts`), filled from the owners' snapshot events. Before step 0b it was stateless and asked the owners.
- **Looking up recipients:** through its own ports `application.port.IRecipientDirectory` and `IAgentDirectory`, implemented by `infrastructure.directory.CopiedRecipientDirectory` / `CopiedAgentDirectory` over the copies (`RecipientContact.toRecipient()` builds the `Recipient` value object). A message whose recipient has no copy yet (a welcome email can arrive before the account's first snapshot) fails as a transient `NotificationDeliveryException`; `application.job.UndeliveredNotificationsJob` resubmits Notifications' failed event publications (`app.notifications.retry.*`: every 15 s, pause doubling up to 1 h, at most 10 attempts, then parked as FAILED in `event_publication`).
- **Flow:** event listener (`application.listener`) → `INotificationService.notify(kind, accountId, template, model)` → `IRecipientDirectory` → `IEmailSender` (renders `EmailTemplate` from `resources/notifications/email/*.txt`) → `application.provider.IEmailProvider` (`log` default, `smtp`, `sendgrid`; implementations in `infrastructure.provider`, chosen by `app.notifications.email.provider`).
- **Text messages (SMS)** (`docs/notifications/notifications-v1-sms-twilio.md`): `BookingTextMessagesListener` → `INotificationService.text(kind, accountId, SmsTemplate, model)` → `IRecipientDirectory` → `ISmsTemplateRenderer` (`application.enums.SmsTemplate`, `resources/notifications/sms/*.txt`, plain ASCII, short) → `application.provider.ISmsProvider` (`log` default in `infrastructure.provider`, `twilio` in `infrastructure.twilio`; `app.notifications.sms.provider`). Only to a verified mobile number whose owner kept trip texts on (`Recipient.numberForTripTexts()`). Today only hosts have numbers (`HostAccount.phoneNumber`, `HostAccount.smsPreferences`, `PUT /hosts/me/sms-preferences`; `HostContact.mobileNumber`, `tripUpdateTexts`); renters get emails only. Texts: new request, instant booking, renter's cancellation, pick-up and return tomorrow.
- **Twilio** is reached only from `notifications.infrastructure.twilio` (plain REST with `RestClient`, no SDK): `TwilioSmsProvider` (Messages API, sender `TWILIO_SMS_FROM` alphanumeric ID or `TWILIO_MESSAGING_SERVICE_SID`) and `TwilioVerifyPhoneVerification` (Verify API). Secrets `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_VERIFY_SERVICE_SID` only from the environment (locally `.env.local`); the adapters refuse to start without them. Only 400 answers (number or message refused) and error 21608 (a trial account and a number not verified in its console: `RecipientNotAllowedException`, a clear `phoneNumber` field error) are permanent; other 401/403, 429, 5xx and network errors are transient.
- **Trip reminders** are Booking's decision: `booking.application.job.TripReminderJob` (every 15 minutes, from `app.booking.trip-reminder-hour`, default 10, in `app.booking.zone`) calls `Booking.remindOfPickUp` / `remindOfReturn` per booking in its own transaction; each booking is reminded once (`pick_up_reminded_at`, `return_reminded_at`) and publishes `PickUpReminderIssued` / `ReturnReminderIssued`. Notifications texts the host and emails the renter.
- **One email per listener method** (for example `notifyRenter(BookingConfirmed)` and `notifyHost(BookingConfirmed)`), so each email is its own event publication: a temporary failure is rethrown and only that email is retried by the event publication registry; a permanent failure is logged and dropped. Emails are not deduplicated (no state), so a publication that is redelivered after its email went out sends it again.
- **Public API (root package):** `IEmailSender` + `EmailTemplate` (send a template to an address), `NotificationDeliveryException`. Phone verification moved to Hosts (context map decisions v1): `hosts.application.port.IPhoneVerification`, `app.hosts.phone-verification.provider` (`fake` default, the code is logged and `PHONE_VERIFICATION_FIXED_CODE`, default `000000` locally, makes it fixed; `twilio` = Twilio Verify, same Twilio account variables as the SMS provider). Its adapters turn a refused number into a `phoneNumber` field error (422) and an unreachable provider into `shared.domain.ServiceUnavailableException` (503); too many attempts are `TooManyAttemptsException` (429). Keycloak is not involved.
- **Login changes** (all `ACCOUNT`): `EMAIL_CHANGE_VERIFY` (the link, to the new address), `EMAIL_CHANGE_REQUESTED_NOTICE` and `EMAIL_CHANGED_NOTICE` (to the old address), `PASSWORD_CHANGED`. Emails to an address other than the account's current one go through `INotificationService.notifyAt(kind, accountId, address, template, model)`.
- Enums of the module live in `domain/enums` (`RecipientKind`) and `application/enums` (`SmsTemplate`).
- **Email preferences** (Settings → Notifications) are account data, kept by their owners: `RenterAccount.emailPreferences` and `HostAccount.emailPreferences` (`EmailPreferences`: `tripUpdates` on by default, `tipsAndOffers` off by default; `PUT /renters/me/email-preferences`, `PUT /hosts/me/email-preferences`). The contact snapshot events carry them into Notifications' copy: each `EmailTemplate` has an `EmailCategory` (`ACCOUNT` always sent, `TRIP_UPDATES`, `TIPS_AND_OFFERS`) and `Recipient.wants(category)` decides before sending.

## 13a. Contact copies (migration step 0b)

Plan: `docs/architecture/microservices-migration-plan-v1.md` (D1), as built: `docs/architecture/migration-step-0b-contact-copies-v1.md`.

- **Owners publish snapshots, readers copy them** (event-carried state transfer). `RenterAccount` and `HostAccount`
  register `RenterContactDetailsChanged` / `HostContactDetailsChanged` (the whole contact: email, first and last name,
  email preferences, for hosts the verified mobile number and trip texts, and `closed`) when the account is opened and
  after every change of name, confirmed email, email or SMS preferences, mobile number, a login that brings a different
  name or email, and closing. `SupportAgent` registers `AgentContactDetailsChanged` (name, email) when linked and when a
  sign-in brings a different one. There are no `RenterContacts`, `HostContacts` or `AgentContacts` any more.
- **Topics:** `carsharing.renters.renter-contacts`, `carsharing.hosts.host-contacts`,
  `carsharing.support.agent-contacts`, keyed by the account id and **compacted** (`app.event-topics.compacted-topics`):
  Kafka keeps the latest snapshot of every account for good, so a new service builds its copy from offset 0.
- **Copies, each in its module's own schema, latest `occurredAt` wins:** Notifications `RecipientContact` and
  `AgentContact`; Messaging `ParticipantName`; Reviews `ReviewerName`; Damage claims `PartyName`; Support the name and
  email on `RequesterStanding` (its own `contact_changed_at`). Each module's existing port reads its copy
  (`Copied...Directory` adapters); the display rules ("Ana P.", host first name only) stay in the adapters.
- Notifications, Messaging, Reviews, Damage claims and Support depend on `renters :: events` / `hosts :: events` only,
  never on the account modules' roots. No backfill runner: the microservices branch starts from a fresh database
  (Marko, 2026-12-09), so every account's first snapshot is published when it is opened.

## 14. Media (images)

Since migration step 4 Media runs as its own service (`services/media`, section 31); the module's code left the
monolith in step 11 and its events live in `contracts/media-events`. Change Media in the service only.

Design and reasons: `docs/media/media-module-v1-presigned-s3-webp.md`, then `docs/media/media-module-v2-permanent-public-urls.md` (keep later iterations as new `-v3-...` files).

- **Generic subdomain.** `media` stores images and knows nothing about cars, listings, renters or hosts; it depends only on `shared`. Other modules keep image ids (`UUID`), never files or foreign keys. From `media.events.ImageProcessed` (published after every processing, upsert by `imageId`, ignore a lower `specVersion`) they may store the permanent URLs of **public** images in their own entities, and keep `imageId` + `uploaderId` to check that a caller attaches only their own images. Private images (`url = null`) are stored by id only and read through Media.
- **Own table** `media.images` (aggregate `Image`): uploader (kind + id), access (`PUBLIC`/`PRIVATE`), status `AWAITING_UPLOAD → UPLOADED → READY | REJECTED`, declared and detected format, master size, keys, variants (JSONB), `spec_version`. Image bytes never go into the database.
- **Upload:** `POST /api/v1/media/images` announces 1..20 files (all-or-nothing) and returns one presigned PUT ticket per file; the browser uploads straight to S3; `POST /images/{id}/completion` checks the stored size and registers `ImageUploaded`. Creating several new `Image`s in one transaction is a documented exception to "one aggregate per transaction" (new, independent aggregates).
- **Processing** is asynchronous (`ImageProcessingListener` on Media's internal events in `domain.event`): sniff the format from the content, refuse > 50 MP before decoding, apply EXIF orientation, strip all metadata by re-encoding, write a WebP master and the variants of `VariantSpec.CURRENT` (thumbnail 320, small 640, medium 1280, large 1920; never enlarged). Bad files are `REJECTED` (permanent); storage errors are thrown so the event publication is retried. At most `app.media.processing-megapixels` (default 50) are decoded at once (a fair semaphore, one permit per megapixel, about 8 MB of heap each); more uploads wait their turn, so a batch of photos can't run the service out of memory (`docs/media/media-processing-memory-v1-cluster-oom.md`).
- **Keys are deterministic:** `uploads/<id>` (raw, expired after a day), `masters/<id>.webp`, `public/<id>/v<spec>/<variant>.webp`, `private/<id>/v<spec>/<variant>.webp` (variants immutable, cached forever). To resize existing images, bump `VariantSpec.CURRENT` and call `POST /api/v1/admin/media/reprocessing` (STAFF).
- **Ports:** `application.port.IObjectStorage` (adapter `infrastructure.storage.S3ObjectStorage`, AWS SDK v2) and `application.port.IImageProcessor` (adapter `infrastructure.processing.ImageIoImageProcessor`). Configuration `app.media.*` (`MediaProperties`); static keys only locally, the IAM role in AWS.
- **Reads:** the bucket is private. Public variants have permanent URLs: `app.media.public-base-url` (CloudFront serving only `public/*` in production, S3Mock locally) + key, built by the domain interface `PublicImageUrls`. Private images get presigned GET URLs (1 hour) and only for their uploader and staff (`Image.isViewableBy`); never store those.

## 15. Listing a car step by step

Since migration step 9 Listing, Favourites (section 18) and the vehicle catalog run in the catalog service
(`services/catalog`, section 31); the modules' code left the monolith in step 11. Change them in the service only.

Design and reasons: `docs/listing/listing-wizard-v1-step-by-step.md` (keep later iterations as new `-v2-...` files).

- **Booking happy flow (plan v5, `docs/booking/booking-happy-flow-v5-implementation-plan-no-host-licence.md`).** The host picks per car how renters book (`BookingMode.INSTANT` or `REQUEST`, Listing's availability step; Booking keeps a copy in `CarCalendar.terms`). Instant: `CONFIRMED` at once. Request: `REQUESTED`, holds no dates, the host accepts or declines before `responseDeadline` (24 h, `app.booking.request-response-window`, but at the latest when the pick-up day starts in `app.booking.zone`), otherwise `EXPIRED`; accepting or blocking days declines overlapping requests (`DATES_TAKEN`). The renter starts the trip (`IN_PROGRESS`, from the pick-up day) and ends it (`COMPLETED`, from the return day). Hosts block days in `CarCalendar` (`CalendarBlock`, soft-removed on unblock); blocked and reserved days come back merged from the public `GET /car-calendars/{id}/unavailable-periods`. Dates are `[startDate, endDate)`: `endDate` is the return day. Each booking copies the car (`CarSummary`), the daily price and the renter's first name when placed. No quote endpoint: the frontend prices trips as daily price × days.
- **Host cancels a booking (happy path, no fees).** Days with a confirmed trip can't be blocked (`CarCalendar.block` throws); the host calendar shows the trips in the way and links to them, and the host cancels the trip from its page. `Booking.cancel(actor, reason, message, now, today)` keeps `cancelledBy` (`CancellingParty`), `cancelledAt`, `cancelReason` (`CancellationReason`, required from the host) and `cancelMessage`; `BookingCancelled` frees the dates and emails the renter `BOOKING_CANCELLED_BY_HOST_RENTER`. `HostCalendarResponse.blocks` are the window's active blocks only (mapped explicitly, never from `CarCalendar.blocks`, which keeps unblocked ones).
- **Ending a trip early** (`docs/booking/early-return-v1-research-and-plan.md`, then `early-return-v2-refund-on-return.md`, like Turo's trip change request). During the trip the renter asks to return on an earlier day (`Booking.requestEarlyReturn`: after the pick-up day, today allowed (same-day return), before the booked return day, one open or accepted request at a time; `withdrawEarlyReturn`). The host accepts (`acceptEarlyReturn`, only while the day hasn't passed) or declines (`declineEarlyReturn`). **Accepting only records the agreed day and the refund**: `returnDay()` becomes that day (so `booking.Trips`, the check-out inspection, "End trip" and the return reminder use it), but the dates, the calendar and the payment stay as booked. Only when the renter ends the trip on the agreed day (`complete`) does `period` end on it, the early return become `RETURNED` and `TripEndedEarly` shorten the reservation (`BookingEventsListener` → `CarCalendar.shortenReservation`) and have Payments refund the amount (`TripPayment.refundEarlyReturn`, reason `EARLY_RETURN`, once per payment, V101); Balances takes it from the earning like any refund. If the agreed day passes with the trip under way, `EarlyReturnDayJob` (`app.booking.early-return-check`, 15 minutes) → `earlyReturnDayPassed` marks it `MISSED` (`EarlyReturnMissed`: no refund, the booked return day stands); an unanswered request whose day passed, or still open when the trip ends, is `LAPSED`. Refund cap `refundableForEarlyReturn()` = `pricePerChargedDay()` (total ÷ booked days) × `EarlyReturn.unusedDays()` (full days after the new return day; the return day always counts as used). The latest request is the value object `EarlyReturn` (`early_return_*` columns, V100, statuses widened in V102; earlier ones in `bookings_aud`). Notifications emails the host the request and the renter the answer and a missed return; Messaging posts notices. API: `POST /bookings/{id}/early-return` and `/early-return/withdrawal` (RENTER), `/early-return/acceptance` `{refundAmount?, message?}` and `/early-return/decline` (HOST); `BookingResponse.earlyReturn` (`unusedDays`, `refundPerDay`, `maxRefundAmount`).
- **Driver's licenses are checked automatically, never by staff.** `RenterAccount` keeps the latest `LicenseCheck` (STARTED → IN_REVIEW → APPROVED or RETRY_NEEDED) and only becomes verified in `licenseCheckDecided` (approved, a driver's license, not expired). The provider is behind the port `renters.application.port.ILicenseVerificationProvider`: `FakeLicenseVerificationProvider` + `FakeLicenseProviderController` for local development (`app.renters.license-verification.provider=fake`, a page with Approve / Ask to retry), `VeriffLicenseVerificationProvider` for real (session via Veriff's API, decision webhook `POST /api/v1/webhooks/license-checks` checked with the HMAC signature). Renters never type their license. Local shortcut: `app.renters.license-verification.auto-verify` (env `LICENSE_AUTO_VERIFY`, default true in `application.yml`) approves every renter's license on first login and on "Verify your license" (`LicenseAutoVerification`, through the same aggregate methods); keep it false in production.
- **Same-day booking (testing).** `app.booking.same-day-booking` (env `SAME_DAY_BOOKING`, default true in `application.yml`, false in `BookingProperties`) makes `CarCalendar.ensureBookable`/`reserve` ignore the host's notice, so trips can start today; a same-day request's deadline is the end of the pick-up day. Keep it false in production; the frontend mirrors it with `NEXT_PUBLIC_SAME_DAY_BOOKING`.
- **Same-day return (testing).** `app.booking.same-day-return` (env `SAME_DAY_RETURN`, default true in `application.yml`, false in `BookingProperties`) lets one trip be booked, started, checked out and ended on its pick-up day: `Booking.endableFrom` is the pick-up day instead of `returnDay()` (used by `complete` and by `booking.TripSnapshot.checkOutFrom`, which opens Inspections' check-out), and `requestEarlyReturn` accepts the pick-up day itself. Ended that way without an agreed early return, the dates and price stay as booked; an early return agreed for the pick-up day ends the trip after its first day (`EarlyReturn.endOfTripStartedOn`: a trip keeps at least one day) and refunds what the host gave back for the days after it. Keep it false in production; the frontend mirrors it with `NEXT_PUBLIC_SAME_DAY_RETURN`.
- **Turo's steps, split by owner.** Car steps belong to the `Listing` aggregate (car, goals, monthly trips, availability and price, vehicle details, photos, safety standards, submit). Host steps belong to `HostAccount` and are done once per host (profile photo, mobile number, payout account, agreement). Hosts don't drive the car, so they have no driver's license (dropped in `docs/booking/booking-happy-flow-v5-implementation-plan-no-host-licence.md`). Never copy host data onto a listing.
- **Lifecycle** (`listing.domain.enums.ListingStatus`): `IN_PROGRESS` → `ACTIVE`, or `SUBMITTED` until Listing has seen `HostActivated`; `ACTIVE` ⇄ `PAUSED` (`ListingPaused` closes Booking's calendar, `CarListed` reopens it); `DELISTED` can be relisted. Each step method records itself in `completedSteps`; `nextStep()` is where the wizard resumes; `publish` checks `ListingStep.REQUIRED_FOR_PUBLICATION`.
- **Rules stay in the aggregates and value objects:** car at most 20 years old, clean title, under 200,000 km (`Listing.describeCar`); only active listings are public (`Listing.ensurePubliclyVisible`); search radius above 0 and at most 200 km, bounding box and distance (`listing.domain.model.SearchArea`); 1–20 own, processed photos (`arrangePhotos`); activation needs `missingForActivation()` empty.
- **Images in the entity:** `Listing.photos` (JSONB list of `CarPhoto`: image id, spec version, four permanent URLs) and `HostAccount.profilePhoto`, filled from Media's `ImageProcessed`. Store URLs of public images only.
- **One path to change a listing.** A listing changes only through the step methods. `POST /listings` (`Listing.draft`) still creates a listing in one go for API clients and `scripts/seed-demo.sh`; its `photoIds` are Media images with the same rules as `arrangePhotos` (one photo model: `Listing.photos`, `CarPhoto`; the old column `photo_urls` stays in the table but is no longer mapped); there is no one-go revision (`PUT /listings/{id}` and `Listing.updateCarDetails`/`updateFeatures`/`updateRentalTerms`/`relocate`/`replacePhotos` were removed).
- **Vehicle catalog:** `vehiclecatalog` (generic subdomain) serves model years (current − 20 … current + 1), makes, models and VIN decoding. Port `IVehicleDataSource` (adapter `VpicVehicleDataSource`, NHTSA vPIC, cached) plus `ICuratedCatalog` (`CsvCuratedCatalog`: `resources/vehiclecatalog/{makes,models,wmi}.csv` for EU models and makes). Hosts may always override what it suggests.
- **Phone codes:** a host's mobile number is always confirmed with a code (`HostAccount.confirmPhoneNumber`; the old `app.hosts.phone-verification-required` switch is gone). Locally the `fake` provider logs it and `app.hosts.phone-verification.fixed-code` (`PHONE_VERIFICATION_FIXED_CODE`, default `000000` in `application.yml`) makes every code fixed; production uses `twilio` (section 13).

- **Extra mileage v1 (`docs/payments/extra-mileage-v1-charge-and-dispute.md`).** With a daily km limit the host sets a fee per extra km (`RentalTerms.extraKmFee`, 0.05 to 5.00; no limit, no fee; limit up to 2,000), in the availability step (`SetAvailabilityRequest.mileage`) or `PUT /listings/{id}/mileage`. `CarListed` carries both, `ListingMileageChanged` a change of an active car; Booking keeps its copy in `CarCalendar.mileageTerms` and snapshots it on each booking (`MileageTerms`).

## 16. Payments

Plans: `docs/payments/payments-v1-plan.md`, `payments-v2-plan-host-balances.md`, then `payments-v3-plan-stripe-checked.md` (the one being built; keep later iterations as new `-v4-...` files). Built in slices (v3 section 9); slices 1 (saved cards), 2 (trip payments), 3 (refunds), 4 (host balances), 5 (payout accounts and payouts) and 6 (disputes and reconciliation; 4–6 in section 16a) are done. The staff tools of slice 6 (freeze/unfreeze, manual adjustments, a screen for reconciliation findings) wait until there is a staff app.

- **Own bounded context `payments`**, the renter's side of money: `PaymentProfile` (one per renter, id = renter id, `payments.payment_profiles`) with its `SavedCard` entities (`payments.saved_cards`), and `TripPayment` (`payments.trip_payments`, one per hold on a renter's card). What the platform owes hosts goes into a separate context, `balances` (v3 section 4), which learns everything from Payments' events. Payments depends on `shared`, `booking` (the open host service `booking.TripQuotes`, through its own port `application.port.ITripQuotes` and the anticorruption adapter `infrastructure.booking.BookingTripQuotes`), `booking :: events`, and `claims` / `claims :: events` (claims v2: it implements `claims.ClaimPayments` in `infrastructure.claims.ClaimPaymentsForClaims` and listens to claims' answers and decisions). Booking never depends on Payments: it owns the port `booking.PaymentAuthorizations`, implemented by `payments.infrastructure.booking.PaymentAuthorizationsForBooking`, and `booking.TripDeposits` (section 27), implemented by `payments.infrastructure.booking.TripDepositsForBooking`.
- **The provider is hidden** behind `application.port.IPaymentGateway` (in-house words: payer, card setup, hold, charge, refund). Adapters: `infrastructure.gateway.fake.FakePaymentGateway` (default, no network, no money) and `infrastructure.gateway.stripe.StripePaymentGateway` (`app.payments.gateway=stripe`); only `infrastructure.gateway.stripe` imports `com.stripe.*`. Provider objects are stored as opaque `GatewayReference`s; no provider id, name or type in the API, DTOs or other modules. The only exception is the published events' opaque references (`chargeReference`, `refundReference`, `disputeReference`), which Balances needs to draw payouts on a charge and to reconcile its ledger with the provider's records.
- **Rules in the aggregate:** at most 5 card setups per renter per hour (card testing), at most 10 saved cards, the same card (provider fingerprint) is saved once (a retry returns the saved card), the first card is the default, removing the default promotes the newest other card, a card paying for an unsettled trip can't be removed, a renter only pays with their own non-expired cards (`cardToPayWith`). Cards are never deleted (`removedAt`); a removed card is forgotten at the provider by Payments' own listener (`PaymentMethodRemoved`).
- **Saving a card:** `POST /api/v1/payments/me/card-setups` (opens the payer once, counts the setup, returns `{setupId, clientToken}` with `Cache-Control: no-store`), the browser confirms it in the provider's fields (3-D Secure in the provider's modal), `POST /payments/me/payment-methods {setupId}` re-reads the setup from the provider (must have succeeded and belong to this payer). Also `GET /payments/me/payment-methods`, `PUT /payments/me/default-payment-method`, `POST /payments/me/payment-methods/{id}/removal`, and the public `GET /api/v1/payments/config` (`fake` or `stripe`, no keys).
- **Trip payments (slice 2):** `POST /payments/me/trip-authorizations {listingId, startDate, endDate, paymentMethodId}` asks Booking for the quote (price, host, whether this renter may book now; the browser never sends an amount), counts toward 10 trip payments per renter per hour (`PaymentProfile.startTripPayment`), stores the `TripPayment` as `AUTHORIZING`, then asks the provider for a hold (Stripe: PaymentIntent, `capture_method=manual`, confirmed at once with the saved card, `use_stripe_sdk`) outside any transaction, then stores the answer: `AUTHORIZED`, `ACTION_REQUIRED` (the response carries `clientToken` for `stripe.handleNextAction`, then `POST /trip-authorizations/{id}/confirmation` re-reads the hold) or `FAILED` (the bank's reason). `Amount` is Payments' own money value (minor units + currency), only in the settlement currency (EUR). `POST /api/v1/bookings` needs `paymentAuthorizationId`: Booking asks `PaymentAuthorizations` and `PaymentHold.ensureGuarantees` checks it is the renter's, usable (authorized, chargeable, at most `TripPayment.BOOKING_WINDOW` = 20 minutes old), for exactly this car and these dates, covers the price and is not used by another booking (`booking.bookings.payment_authorization_id` is also unique). `app.booking.payment-required` (default true) can switch this off locally. Booking's events carry `paymentAuthorizationId` and Payments' `BookingPaymentsListener` acts on them: `BookingRequested` links, `BookingConfirmed` links and charges (`capture`), `BookingDeclined`/`BookingRequestExpired` release (`release`), `BookingCancelled` releases or, once charged, refunds (`bookingCancelled`), `TripEndedEarly` refunds what the host gave back (`earlyReturnRefund`). `UnlinkedHoldsJob` (every 5 minutes) releases holds no booking used after 30 minutes and finishes authorizations a crash interrupted (same idempotency key). Webhook events about holds re-read the hold from the provider (`refreshFromProvider`); the aggregate only moves forward, and a lost optimistic-lock race with a webhook is retried. `GET /payments/me/trip-payments` lists payments that a booking used. Events: `TripPaymentAuthorized`, `TripPaymentCaptured` (for Balances), `TripPaymentVoided`, `TripPaymentFailed`. A card holding money for an open trip payment can't be removed.
- **Refunds (slice 3):** `TripPayment` owns its `Refund` entities (`payments.refunds`) and `refundedMinor`; status `CAPTURED → PARTLY_REFUNDED → REFUNDED`. `RefundPolicy` (versioned value object; each payment keeps `refundPolicyVersion`): the host cancels → everything back; the renter cancels at least 24 hours before the pick-up day starts (`app.payments.zone`, same as Booking's) or within 1 hour of being charged → everything back; later → all but the first day's price. `refundCancellation` asks for it once per payment (unique index too) and never more than charged minus refunded; the refund is stored `PENDING`, sent to the provider outside a transaction with its id as idempotency key, and its answer stored (`refundSucceeded` publishes `TripPaymentRefunded` for Balances, `refundFailed` publishes `TripPaymentRefundFailed` for staff). Refund webhooks re-read the refund; `PendingRefundsJob` (every 10 minutes) resends interrupted refunds and re-reads pending ones. `GET /payments/me/bookings/{bookingId}/cancellation-refund` tells the renter what cancelling now would pay back.
- **Disputes (slice 6):** `TripPayment` owns its `Dispute` entities (`payments.disputes`, audited): a renter's bank disputing a charge (a chargeback, or an inquiry before one). Created and changed only from the provider: the payment webhook's `charge.dispute.*` events (kind `DISPUTE_CHANGED`) make `refreshDisputeFromProvider` re-read the dispute (`IPaymentGateway.readDispute`), find the payment by its charge (`findByCharge`) and call `disputeChanged`. Only a charged payment can be disputed, for at most what was charged and in its currency; `OPEN → WON | LOST`, never reopened (Stripe: `won` and `warning_closed` are won, `lost` is lost, everything else, inquiries included, is open). Events: `TripPaymentDisputed`, `TripPaymentDisputeClosed` (both for Balances). Evidence is sent in the Stripe Dashboard for now (no staff app yet). The fake gateway has no disputes.
- **Damage claim charges (claims v2, `docs/claims/damage-claims-v2-resolution-centre-and-payment.md`):** `ClaimCharge` (`payments.claim_charges`, id = the claim id, audited), opened `DUE` by `ClaimPaymentsListener` (bean `paymentsClaimEventsListener`) when the renter accepts a claim or staff approve some of it. Never charged automatically: the renter pays in their Resolution centre with one of their saved cards (`POST /api/v1/payments/me/claim-charges/{claimId}/payment {paymentMethodId}`): `PAYING` → the provider charges at once (Stripe: PaymentIntent, automatic capture, `transfer_group` `claim_<id>`) → `PAID`, `PROCESSING` or `ACTION_REQUIRED` (3-D Secure: `clientToken`, then `POST /{claimId}/confirmation`); a refused card goes back to `DUE` with `lastFailure`. Each attempt has its own idempotency key `claim-charge:<id>:<attempt>` (at most 10); a new attempt first cancels an unfinished 3-D Secure intent; an attempt a crash interrupted is sent again with its key. Payment webhooks about a claim's intent re-read it (`refreshFromProvider`). Paid → `ClaimChargePaid` (for Balances and Support). `GET /payments/me/claim-charges`, `GET /{claimId}`. Claims shows it through its port `claims.ClaimPayments` as `payment` on claim responses.
- **Collecting unpaid claims (claims v3, `docs/claims/damage-claims-v3-unpaid-claims-collection.md`, like Turo's and Airbnb's):** checkout asks for consent: `TripAuthorizationRequest.claimChargesConsent` (required `true`, the sentence under the Book button) is stored on the `TripPayment` (`claim_terms_version`, `claim_terms_accepted_at`), and a claim charge opened for that trip copies it (`auto_charge_allowed`, `auto_charge_card_id` = the trip's card). `ClaimCollectionPolicy` (versioned, `app.payments.claim-collection.*`, counted from `dueSince`): reminder at 5 days (`ClaimChargeReminderIssued`), overdue at 7 (`ClaimChargeOverdue`; `ClaimDebts.ensureNoneOverdue` makes `TripPaymentServiceImpl.authorize` refuse new trips with `UnpaidClaimException`, 422, because Booking can't depend on Payments), then with consent an automatic off-session charge of the trip's card (else the default, `PaymentProfile.cardForAutomaticCharge`; Stripe `off_session=true`; a bank that wants 3-D Secure or a refused card fails the try with `ClaimAutoChargeFailed`, the renter pays in the Resolution centre) every 3 days, at most 3 tries; escalated at 14 days (`ClaimChargeEscalated`: the support case needs a decision, staff may suspend the renter with reason `UNPAID_CLAIM`); at 30 days the platform pays the host (`ClaimChargeCoveredByPlatform`, Balances' protection fund) and the renter still owes it. `ClaimCollectionJob` (`app.payments.claim-collection-check`, 15 minutes) → `IClaimChargeService.collect` per unpaid claim, each step in its own transaction (`ClaimCharge.collectionStep`), the charge outside any transaction with key `claim-charge:<id>:<attempt>`; an interrupted automatic attempt is sent again. `ClaimChargePaid` carries `automatic` and `coveredByPlatform`. Claim charges from before v3 have no consent: never charged automatically, but overdue, escalated and covered like the others. `ClaimChargeResponse` and `claims.ClaimPayment` carry `payBy`, `overdue`, `autoChargeAllowed`, `nextAutomaticChargeAt`, `autoAttempts`, `escalatedAt`, `coveredAt`.
- **Security:** no card data beyond brand, last 4, expiry, fingerprint and the typed name; secrets only from the environment (`STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`; locally `.env.local`, read through `spring.config.import` and ignored by Git); the Stripe adapter refuses to start without them and refuses live keys unless `app.payments.live-mode=true`; every Stripe POST has an idempotency key made from our ids; logs carry ids only. Webhooks: `POST /api/v1/webhooks/payments` (public, signature checked on the raw body with Stripe's 5-minute tolerance, at most 256 KB, live events refused in test mode), every event id stored in `payments.processed_gateway_events` in the same transaction as its effect. Payments' own `api.advice.PaymentsErrorHandler` answers 503 (provider unreachable, nothing charged), 400 (bad webhook) and 429 with `Retry-After` (too many card setups or trip payments) before the shared handler.
- **Database:** one partial unique index keeps a card once per renter; the "one default card" rule is a deferred exclusion constraint (moving the default changes two rows in one transaction). Parallel branches add migrations (`spring.flyway.out-of-order: true`): check main's highest version before adding one (on the microservices branch these were squashed into baselines in step 1, section 12; the history: slice 2 uses V43 in booking and V44 in payments, slice 3 V45, slice 4 V46 in balances, slice 5 V47 in payments and V48 in balances, slice 6 V49 in payments and V80–V81 in balances; payments and balances have V45–V49 and V80–V81, messaging took V50–V59 (V51 photos, V52 photos worked out when read), SMS uses V60 in hosts and V61 in booking, host profile photos use V70–V79, the host dashboard V90–V94 (V90 in booking), reviews V95–V99, ending a trip early V100–V104 (V100 and V102 in booking, V101 in payments), support V120–V129 (V120 and V121 in support), support v6 V130–V139 (V130 shared audit log, V131 renters, V132 hosts, V133 support; slice 2: V134 listing, V135 balances, V137 payments, V138 support; slice 3: V136 claims, V139 inspections), claims v2 V140–V143 (V140 support, V141 payments, V142 balances, V143 support photos), claims v3 V144–V149 (V144 payments, V145 balances), security deposit V150–V159 (V150 listing, V151 booking, V152 payments, V153 balances)).
- Stripe does not onboard businesses registered in North Macedonia; see v1 plan section 3 before going live. Test mode only for now.

- **Extra mileage v1.** `MileageCharge` (id = booking id) opens on `BookingCompleted` with extra km: charged off-session to the trip's card under checkout terms v3 (`ClaimCollectionPolicy.MILEAGE_TERMS_VERSION`), otherwise `DUE` and paid on the trip page. The renter may dispute once within `app.payments.mileage.dispute-window` (14 days); staff decide the amount owed (`POST /admin/mileage-charges/{bookingId}/decision`) and any overpayment is refunded at once. Events on `carsharing.payments.mileage-charges` (Support and Notifications read it).

## 16a. Balances (host earnings and the ledger)

Plan: `docs/payments/payments-v3-plan-stripe-checked.md`, section 4 (slice 4). Own bounded context `balances`, the host's side of money. Depends only on `shared`, `payments :: events` and `booking :: events`; only Support listens to it (`PayoutFailed`, section 25). Payments never asks it anything.

- **Ledger:** `JournalEntry` (`balances.journal_entries` + `balances.postings`) is the source of truth: double entry (debit +, credit −), at least two postings, none zero, one currency, summing to zero (checked by the aggregate and by a deferred database trigger), one entry per fact (`idempotencyKey`, unique: `trip-charged:<tripPayment>`, `trip-refunded:<refund>`, `earning-released:<earning>`, `payout-sent:<payout>`, `dispute-opened|dispute-won|dispute-lost:<dispute>`, `provider-fee:<provider record>`, `claim-paid:<claim>`, `claim-covered:<claim>`, `claim-recovered:<claim>`). Accounts (`LedgerAccount`): `PROVIDER_CLEARING`, `PLATFORM_FEES`, `PROVIDER_FEES`, `PLATFORM_LOSSES`, `PROTECTION_FUND` (claims v3), `HOST_PENDING:<host>`, `HOST_AVAILABLE:<host>`, `HOST_DISPUTED:<host>`. Since slice 6 each entry about a provider object keeps it in `providerReference` (`provider_ref`: the charge, refund, transfer, dispute or provider record; older entries have none, nothing is back-filled). **Append-only:** the documented exception to soft delete; triggers refuse UPDATE, DELETE and TRUNCATE on both tables, a mistake is fixed by a new `ADJUSTMENT` entry, and it is not Envers-audited (it is its own history). Only `LedgerServiceImpl.record` adds entries.
- **`HostBalance`** (`balances.host_balances`, id = host + currency, audited): pending, available (negative = the host owes us after a refund of money already sent; the API shows it as `owed`), paid out, disputed, frozen. `isFrozen()` = frozen by staff or `disputedMinor > 0`: no payouts while a renter's bank disputes one of the host's trips. `rebuild(LedgerTotals)` lets the reconciliation replace the running total with the ledger's sums. Changed only by `apply(JournalEntry)`, in the same transaction as the entry (documented exception to one aggregate per transaction), with the row locked (`findForUpdateById`); the first balance is opened in its own transaction.
- **`HostEarning`** (`balances.host_earnings`, one per charged trip, audited): gross, fee and net by the versioned `FeePolicy` copied onto it (V1 = 20 %, `fee = floor(gross × 2000 / 10000)`, rounding in the host's favour). `PENDING_TRIP → IN_DISPUTE_WINDOW` when the trip ends (`BookingCompleted`) or is cancelled (`BookingCancelled`: a late cancellation still pays the first day), released by `EarningReleaseJob` (`app.balances.release-check`, 15 minutes) `app.balances.release-after` (3 days) later: `AVAILABLE`. Refunds (`TripPaymentRefunded`) are split between fee and host like the fee (the last refund takes exactly what is left) and taken from pending, or from available once released; everything refunded is `REVERSED`. Events: `HostEarningRecorded`, `HostEarningAvailable`.
- **Listeners:** `PaymentsBalancesListener` (`TripPaymentCaptured` → earning + `TRIP_CHARGED`; `TripPaymentRefunded` → `TRIP_REFUNDED`; `TripPaymentDisputed` → `DISPUTE_OPENED`; `TripPaymentDisputeClosed` → `DISPUTE_WON` or `DISPUTE_LOST`; each rethrows when the earning (or the opened dispute) isn't there yet so the event is delivered again), `BookingBalancesListener`. Every step is idempotent.
- **Disputes (slice 6):** opened: `HOST_DISPUTED:<host>` debit, `PROVIDER_CLEARING` credit (the bank took the money from the platform at the provider); the earning counts `openDisputes` and the host's payouts stop. Won: the reverse. Lost: the platform bears the whole loss (Marko's decision, 2026-12-07: hosts are protected from chargebacks): `PLATFORM_LOSSES` debit, `HOST_DISPUTED:<host>` credit; the host keeps their share and their payouts go on (`HostEarning.disputeLost` only closes the dispute). The provider's dispute fee is booked by the reconciliation, like every provider fee.
- **Reconciliation (slice 6):** `ReconciliationJob` (`app.balances.reconciliation-cron`, daily 03:30 in `app.balances.zone`, before payouts) → `ReconciliationServiceImpl`, each step in its own short transaction, over a window of provider records that starts where the last finished run ended (first run: 2 days back, at most 7 days per run, ending an hour ago so webhooks can catch up). (1) Every `HostBalance`, locked, against the sums of its postings (`JournalEntryRepository.totalsOf`); a difference is rebuilt from the ledger (the ledger is the truth) and reported as `BALANCE_REBUILT`. (2) The provider's records (port `application.port.IProviderStatement`; Stripe: balance transactions with `reporting_category` and `source`; fake: none, so only step 1 runs) are copied once into `balances.provider_transactions` (`ProviderTransaction`, id = the provider's id) and each fee is booked as `PROVIDER_FEE` (`PROVIDER_FEES` debit, `PROVIDER_CLEARING` credit; a fee given back is negative; the provider's own fee records count whole). (3) For every charge, refund, transfer and dispute the provider moved money for, the sum of all its records must equal the ledger's `PROVIDER_CLEARING` postings for that `provider_ref` (`NOT_IN_LEDGER`, `AMOUNT_MISMATCH`), and every charge, refund and payout booked in the window must have a provider record (`NOT_AT_PROVIDER`). `ReconciliationRun` (`balances.reconciliation_runs`, audited) keeps counts and up to 500 `ReconciliationIssue`s (`balances.reconciliation_issues`); findings are also logged as warnings. Nothing else is changed automatically: staff tools come later. The platform's own bank payouts from Stripe are not booked.
- **Damage claim money (claims v2):** `ClaimChargePaid` → `HostEarningServiceImpl.claimPaid`: a `HostEarning` of kind `CLAIM` (`kind` `TRIP` or `CLAIM`, `claim_id`, no trip payment; fee policy `FeePolicy.DAMAGE_CLAIMS`: no platform fee, the host gets all of it) starting `IN_DISPUTE_WINDOW`, and ledger entry `CLAIM_PAID` (`PROVIDER_CLEARING` debit, `HOST_PENDING:<host>` credit). It is released and paid out like a trip earning; its transfer's group is `claim_<id>` (`HostEarning.transferGroup()`), a trip's `trip_payment_<id>`. A trip earning is found by booking and kind `TRIP`.
- **Protection fund (claims v3):** `ClaimChargeCoveredByPlatform` → `HostEarningServiceImpl.claimCovered`: the same `CLAIM` earning (no source charge, so its transfer comes from the platform's balance) and ledger entry `CLAIM_COVERED` (`PROTECTION_FUND` debit, `HOST_PENDING:<host>` credit; key `claim-covered:<claim>`). When the renter pays later, `ClaimChargePaid` with `coveredByPlatform` books `CLAIM_RECOVERED` (`PROVIDER_CLEARING` debit, `PROTECTION_FUND` credit; key `claim-recovered:<claim>`) and changes no earning. A debit balance on `PROTECTION_FUND` is what renters still owe the platform.
- **Payout accounts (slice 5):** `PayoutAccount` (`balances.payout_accounts`, id = host id, audited): opaque `reference` at the provider, `ONBOARDING → READY`, or `RESTRICTED` when a ready account stops receiving transfers; changed only by `update(transfersActive, requirementsDue)` from what the provider says (events `PayoutAccountReady`, `PayoutAccountRestricted`). Opened at the provider once per host (idempotency key `payout-account:<host>`), the host's email from Balances' own copy `PayoutHost` (`balances.payout_hosts`, from `HostRegistered` / `HostEmailChanged`; an older email never replaces a newer one; V161 filled it once). The host gives bank and identity details to the provider's **embedded onboarding** component (Stripe Connect embedded components, Midnight Pink appearance), never to us. Balances implements Hosts' port `hosts.PayoutReadiness`: `HostAccount.activate(payoutAccountReady)` needs it (onboarding item `PAYOUT_ACCOUNT`); Hosts' old IBAN placeholder is gone (the `payout_iban` columns stay, unused).
- **Payouts (slice 5):** `Payout` (`balances.payouts`, one per earning, audited): `REQUESTED → SENT`, `FAILED` (tried again next run, at most `MAX_ATTEMPTS` = 5, then `PayoutFailed` for staff) or `OFFSET` (the earning only paid back what the host owed). `PayoutJob` (`app.balances.payout-cron`, daily 07:00 in `app.balances.zone`) → `PayoutServiceImpl.payOut` per available earning: re-reads the account from the provider first, then (1) with the host's balance locked stores the payout and its attempt (amount = the earning's remaining share, at most the host's payable balance minus other unsent payouts), (2) calls the provider outside any transaction with idempotency key `payout:<id>:<attempt>`, (3) stores the answer: sent → earning `PAID_OUT` + ledger `PAYOUT_SENT` (HOST_AVAILABLE debit, PROVIDER_CLEARING credit). A crash between (1) and (3) repeats the same key. Payments now keeps the charge (`TripPayment.charge`, `charge_ref`) and passes it as the opaque `chargeReference` of `TripPaymentCaptured`; the earning keeps it as `sourceCharge`.
- **Provider port** `application.port.IPayoutGateway` (open account, read account, onboarding session, transfer, read webhook). Adapters: `infrastructure.gateway.fake.FakePayoutGateway` (default: a new account is onboarding, read again it is ready; every transfer succeeds) and `infrastructure.gateway.stripe.StripePayoutGateway` (`app.balances.gateway=stripe`, its own `StripeClient` built by `StripeKeys`, same key rules as Payments): Accounts v2 with the `recipient` configuration (`stripe_balance.stripe_transfers` requested), Express dashboard, fees and losses collected by the platform; opened in `app.balances.payout-country` (`BALANCES_PAYOUT_COUNTRY`, two letters, required: `StripeKeys` refuses to start without it; a US sandbox platform can open only `US` transfer-only accounts, EU hosts need an EU platform account); ready = `stripe_transfers` status `active`; Account Session with `account_onboarding`, `notification_banner` and `payouts`; Transfer with `source_transaction` = the trip's charge and `transfer_group` = `trip_payment_<id>`; never `application_fee_amount`. Only that package imports `com.stripe.*`.
- **Webhook:** `POST /api/v1/webhooks/payout-accounts` (public, Stripe thin events `v2.core.account[requirements].updated` and `v2.core.account[configuration.recipient].capability_status_updated`, signature checked with `STRIPE_ACCOUNTS_WEBHOOK_SECRET` on the raw body, at most 256 KB, live events refused in test mode); only the account id is used, the account is re-read; event ids in `balances.processed_gateway_events` (`ProcessedPayoutEvent`). `api.advice.BalancesErrorHandler`: 503 (provider unreachable: network, 429, 5xx), 422 (`PayoutAccountRefusedException`: Stripe refused to open the account or start onboarding with a 4xx, which retrying won't fix; Stripe's code and request id are logged), 400 (bad webhook).
- **API (HOST only):** `GET /api/v1/balances/me` (balance in `app.balances.currency`, zeros before the first trip), `GET /me/earnings` (latest 100), `GET /me/payouts` (latest 100), `GET|PUT /me/payout-account` (`NOT_STARTED`, `ONBOARDING`, `READY`, `RESTRICTED`, plus `provider`), `POST /me/payout-account/onboarding-session` (`{provider, clientToken}`, `Cache-Control: no-store`, never stored or logged), `POST /me/payout-account/refresh`; the host is always the caller. Since slice 6 the balance also has `underDispute` and `frozenReason`, and each earning `underDispute`. Refunds after a payout make the host owe (`owed`), taken from later payouts; transfers are never reversed automatically.
- **Staff (read-only):** `GET /api/v1/admin/balances/hosts/{hostId}` (`StaffHostMoneyResponse`: balance, payout account, latest 100 earnings of both kinds and latest 100 payouts with attempts and failure reason) and `GET /api/v1/admin/balances/earnings?bookingId=` (a trip's earning and its damage claim's), `IStaffBalanceService`, `Cache-Control: no-store`. Staff change nothing here; every read is in the staff audit log (target kind `balances.hosts` / `balances.earnings`).

- **Extra mileage v1.** A paid mileage charge is a `MILEAGE` earning (normal platform fee, ledger `MILEAGE_CHARGED`), not released while the renter's dispute is open (`HostEarning.heldForReview`); a dispute refund books `MILEAGE_REFUNDED`.

## 17. Trip inspections (check-in and check-out)

Scenarios and reasons: `docs/inspections/trip-inspection-v1-scenarios.md`, then `docs/inspections/trip-inspection-v2-scenarios-eight-photos.md` (keep later iterations as new `-v3-...` files).

- **Own bounded context `inspections`.** Before the renter starts a trip (check-in, from the pick-up day) and before they end it (check-out, from the return day) they inspect the car: eight photos: four exterior sides, front seats, back seats, the trunk and the dashboard photo with the odometer (km) and fuel level (eighths, 0 to 8), and damage found (1 to 8 photos, optional note up to 500 characters) or none. Aggregate `TripInspection` (one per booking and stage, `inspections.trip_inspections`), steps in any order, redo allowed until `complete`; afterwards it never changes and publishes `TripInspectionCompleted`. At check-out the odometer cannot be lower than at check-in (`odometerAtPickUpKm`).
- **Who decides what.** `Trip` (a value object built from Booking's answer, not persisted) decides when the car may be inspected and that only the renter does it; `TripInspection` decides the steps; `Booking.startTrip`/`complete` refuse to start or end the trip until `booking.TripInspections` says the check-in (check-out) is completed. Trips started before inspections existed can still check out.
- **Talking to Booking (Booking upstream, one synchronous direction, context map decisions v1).** Inspections keeps its own `Trip` (`inspections.trips`: dates, status `UPCOMING → UNDER_WAY → ENDED` or `NOT_CONFIRMED`, renter, host, delivery, agreed early return day) from Booking's events (`BookingTripsListener` → `ITripCopyService`; statuses only move forward, so late or repeated events change nothing; `BookingConfirmed.delivery` says how the car reaches the renter) and never asks Booking. The check-out opens on `Trip.checkOutFrom(sameDayReturn)` (`app.inspections.same-day-return`, the same `SAME_DAY_RETURN` switch as Booking). Booking reaches Inspections only through its own port `booking.TripInspections`, implemented by `inspections.application.service.impl.TripInspectionsImpl`. V160 filled the copy once for older trips.
- **Photos** are Media images the renter uploads as `PUBLIC` (unguessable permanent URLs, so the host can see them too); the API shows them only to the trip's renter and host. `inspections.renter_images` is the local copy of renters' processed public images from `ImageProcessed`, used to check that a renter attaches only their own images and to fill in URLs (`RenterImageServiceImpl`: same documented exception to one aggregate per transaction as Listing's host images).
- **API** (`TripInspectionController`): `GET /api/v1/trip-inspections/{bookingId}` (renter or host), `GET|PUT /{bookingId}/{stage}` (`check-in`/`check-out`; `PUT` opens or resumes), `PUT /{stage}/photos/{slot}` (`front`, `left`, `back`, `right`, `interior-front`, `interior-back`, `trunk`), `PUT /{stage}/dashboard`, `PUT /{stage}/damage`, `POST /{stage}/completion`. Writes are RENTER only (`SecurityConfig`).
- **Damage register** (`docs/inspections/damage-register-v1-plan.md`). Damage a renter reports is kept on the car: aggregate `CarDamage` (`inspections.car_damages`, status `ACTIVE` → `REPAIRED`, never deleted). In the damage step the renter ticks the car's known damage that is still there (`stillThereDamageIds`, checked against the car's active damage) and/or adds new damage (`NewDamage`: 1 to 8 photos, optional note; at most 8). When the inspection completes, Inspections' own `DamageRegisterListener` creates one `CarDamage` per new damage (same id, `REQUIRES_NEW` per damage, idempotent) and records `seenAgain` on ticked ones; it publishes `CarDamageReported`, and `CarDamage.markRepaired` (only the car's host) publishes `CarDamageRepaired`. `booking.TripSnapshot` carries `listingId`, so an inspection knows its car. API: `GET /api/v1/car-damages?listingId=` (public, known damage), `GET /car-damages/history?listingId=` and `POST /car-damages/{id}/repair` (HOST, own car).
- Not built: an interior video (Marko chose photos only; Media handles images only), notifying the host. Damage claims are their own module (section 26); `inspections.TripDamages` tells them what a trip's inspections found.

- **Extra mileage v1.** Booking reads the odometer through `booking.TripInspections.odometerOf` (dashboard readings of the completed check-in and check-out) when the trip completes, and works out `MileageUsage` (driven, included, extra km, charge) on the booking.

## 18. Favourites (saved cars)

Design and reasons: `docs/favourites/favourites-v1-saved-cars.md` (keep later iterations as new `-v2-...` files).

- **Own bounded context `favourites`**, for renters only (hosts have no favourites). Like Turo's and Airbnb's heart: a renter saves a car from a card, a map popup or the car page and finds it again on `/favourites`.
- **Aggregates.** `Favourite` (one per renter and car, `favourites.favourites`, unique `(renter_id, listing_id)`): `save` / `saveAgain` / `remove`, all idempotent; removing is a state change (`REMOVED`, `removedAt`), saving again brings the same row back. Publishes `CarFavourited` and `CarUnfavourited` (no listener yet). `Car` (`favourites.cars`, id = the listing id) is Favourites' copy of a listed car as a card shows it (`CarDetails`: name, cover thumbnail, city; daily price; `CarStatus` `LISTED` / `PAUSED` / `DELISTED`) and decides `ensureCanBeSaved` (only a listed car can be saved; a saved one stays when it is paused or delisted and is shown as not available).
- **Local copy from Listing's events** (`application.listener.ListingEventsListener`, bean `favouritesListingEventsListener`): `CarListed` copies or relists, `ListingSummaryChanged` and `ListingPriceChanged` update a known copy, `ListingPaused` and `ListingDelisted` mark it. Cars listed before the module existed are copied on first save through the open host service `listing.ListedCars` (implemented by `listing.application.service.impl.ListedCarsImpl`), reached only through `infrastructure.listing.ListingCarDirectory` behind the port `application.port.ICarDirectory`.
- **API** (`FavouriteController`, RENTER only in `SecurityConfig`): `GET /api/v1/favourites` (saved cars with the copy, saved last first), `GET /listing-ids` (ids only, for the hearts), `PUT /{listingId}` (save), `DELETE /{listingId}` (remove, 204).

## 19. Messaging (renter and host chat)

Since migration step 6 Messaging and Reviews run in the community service (`services/community`, section 31); the
modules' code left the monolith in step 11. Change them in the service only.

Plan and scenarios: `docs/messaging/messaging-v1-plan.md`, then `docs/messaging/messaging-v2-photos-and-live-new-chats.md` (keep later iterations as new `-v3-...` files).

- **Own bounded context `messaging`**, schema `messaging`. One `Conversation` per renter and host (unique pair), opened by Booking's `BookingRequested` or `BookingConfirmed` (`BookingNewsListener` → `IBookingNewsService`, idempotent by Booking's event id stored as the notice's `sourceEventId`). Every booking step posts a **system notice** (`SystemNotice`: one wording for the renter, one for the host, a neutral summary for the inbox) and updates the conversation's `trips` (JSONB `TripReference`, a local copy of the booking). Participant names ("Ana P.") come from Messaging's own copy `ParticipantName` (`messaging.participant_names`, from the contact snapshot events, section 13a) through the port `application.port.IParticipantDirectory` (adapter `infrastructure.directory.CopiedParticipantDirectory`), refreshed with each booking.
- **Aggregates:** `Conversation` (both `Participant`s with their read marker, `lastSequence`, inbox preview, trips; `post`, `recordBookingNews`, `markRead` forward only and never past the last message, `unreadFor`, `ensureParticipant`) and `Message` (sequence 1, 2, 3... per conversation, text 1-2000 characters or a notice, `reactions` JSONB: one per participant, only `Reaction.ALLOWED`, none on notices). Actors are `Actor(role, accountId)`; staff are refused.
- **Photos (v2):** a message is text (1-2000 characters), photos or both; at most 10 photos (`Message.MAX_PHOTOS`), each image once, only the sender's own. Photos are Media `PUBLIC` images (like inspection photos). A message keeps only the image ids (`Message.photoIds`, JSONB; the V51 column `photos` is no longer mapped). `ParticipantImage` (`messaging.participant_images`, `READY` with size and URLs or `REJECTED`) is the local copy of Media's answers (`ImageProcessed`, `ImageRejected`; `MediaEventsListener`, bean `messagingMediaEventsListener`). **How a photo shows is worked out whenever a message is read or pushed** (`Message.photosAsShown` → `ShownPhoto`: `PROCESSING` while Media's answer hasn't arrived, `READY`, or `REJECTED` also when the image is not the sender's own), so the message and Media's answer may arrive in either order. When a `ParticipantImage` changes it publishes `ParticipantImageChanged`; after commit `ParticipantImagesListener` (bean `messagingParticipantImagesListener`) → `IParticipantImageService.imageKnown` pushes `MESSAGE_UPDATED` for that uploader's messages still waiting (`awaitingPhotos`, a hint only), and a message committed later is pushed by its own `MessageSent` with the image already known. The frontend never lets a photo go back to processing (`keepKnownPhotos`). A photo-only message previews as "📷 Photo" / "📷 N photos".
- **Events:** published `ConversationStarted`, `MessageSent` (`messaging.events`); internal `ConversationRead`, `MessageReactionChanged`, `MessagePhotosChanged`, `ParticipantImageChanged` (`domain.event`). `MessagingRealtimeListener` pushes the first five after commit.
- **Real time:** STOMP over a plain WebSocket at `/ws` (`infrastructure.config.MessagingWebSocketConfig`, simple broker, heartbeats 10 s). The frontend keeps tokens on the server, so the browser authenticates the CONNECT frame with a **single-use ticket** (header `ticket`, 30 s) from `POST /api/v1/messaging/realtime-tickets` (`RedisRealtimeTickets`, `StompTicketChannelInterceptor`). Clients may only subscribe to `/user/queue/messaging` and never SEND; every command is REST. Pushes are `RealtimeEvent {type, conversationId, payload}`: `MESSAGE_SENT`, `REACTION_CHANGED`, `MESSAGE_UPDATED` (a photo processed or rejected), `CONVERSATION_READ`, `PRESENCE_CHANGED`, `CONVERSATION_STARTED`; principal names are `renter:<id>` / `host:<id>`. The frontend keeps one connection open on every page while a renter or host is signed in (v2), so new chats and messages arrive wherever they are (badges and toasts).
- **Presence** (`InMemoryPresenceTracker`, port `IPresence`): online while an account has an open session (tabs count once), "last seen" when the last closes; changes go to the counterparts of its conversations. Tickets are in Redis (`RedisRealtimeTickets`, `GETDEL`, so any replica redeems them); presence and the broker are in memory: one instance only until a broker relay (then presence moves to Redis behind the same port).
- **API** (`ConversationController`, RENTER or HOST): `GET /api/v1/conversations`, `GET /{id}`, `GET /with/{counterpartId}`, `GET /{id}/messages?before={sequence}&limit=` (cursor = sequence, oldest to newest, `hasMore`, `oldestSequence`), `POST /{id}/messages` (`{text?, photoIds?}`), `PUT|DELETE /{id}/messages/{messageId}/reaction`, `PUT /{id}/read-marker`.
- Not built: files other than images, editing or removing messages, typing indicators, emails or push notifications about messages (listen to `MessageSent`).

## 20. Host profile photos (public profile)

Design and reasons: `docs/accounts/host-profile-photos-v1-public-profile-copies.md` (keep later iterations as new `-v2-...` files).

- **Hosts publishes, the others copy.** `HostAccount` registers `hosts.events.HostPublicProfileChanged(hostId, firstName, photoThumbnailUrl)` when it is opened, when the first name or the profile photo changes and when Media reprocesses the photo. It carries only what anyone may see: the first name and the photo's thumbnail URL (public image), never the last name, email, phone or the host's other image sizes. `public_profile_shared_at` remembers it was published; `hosts.application.job.PublicProfileBackfillJob` publishes it once on startup for accounts opened before the event existed.
- **Local copies, one per module, later events win** (`changedAt`, older or repeated events change nothing): Listing's `HostProfile` (`listing.host_profiles`, kept apart from `Host`, which says who may list), Booking's `TripHost` (`booking.trip_hosts`) and Messaging's `ParticipantPhoto` (`messaging.participant_photos`, one per account with its role, renters have none yet). Each is looked up by id when a response is built and never copied onto a listing, booking or conversation, so a new photo shows everywhere at once.
- **Where it shows:** `PublicListingResponse.host` (`PublicHostResponse(firstName, photoUrl)`, only on `GET /listings/{id}`, `null` in lists and search), `BookingResponse.hostFirstName` / `hostPhotoUrl` (every booking response), `ParticipantResponse.photoUrl` (the counterpart in conversations and the `CONVERSATION_STARTED` push). The host's own `GET /hosts/me` keeps the full `profilePhoto`.
- Renters have no profile photo; the frontend shows initials (shadcn `Avatar`) wherever a photo is missing.

## 21. Reviews (renter and host review each other)

Research and plan: `docs/reviews/reviews-v1-research.md`, `docs/reviews/reviews-v1-plan.md` (keep later iterations as new `-v2-...` files). Built like Airbnb's double-blind reviews.

- **Own bounded context `reviews`**, schema `reviews`. Depends on `shared`, `booking :: events` (its own trip copy `BookedTrip`, migration step 6), `renters :: events` and `hosts :: events` (names only). Nothing depends on it except Notifications through `reviews :: events`. The aggregate boundary is the double-blind rule: both reviews of one trip live in one aggregate, so "publish when both have written" is checked in one transaction.
- **Aggregate `TripReview`** (`reviews.trip_reviews`, id = the booking id, audited): opened when Booking publishes `BookingCompleted` (`BookingTripsListener`, idempotent), or late on the first `GET /trip-reviews/{bookingId}` of a completed trip still in its period. The period closes 14 days after the return day (`app.reviews.period`, `closesAt` = start of the day after `endDate` in `app.reviews.zone` + period). The renter writes the `CarReview` (overall + cleanliness, maintenance, communication, convenience, accuracy), the host the `RenterReview` (overall + communication, cleanliness, rules followed); 1–5 stars, comment at most 1000 characters and required with at least 25 for 3 stars or fewer (`ReviewRules`). Each side may edit until published. Both written → `PUBLISHED`; `ReviewPeriodJob` (`app.reviews.period-check`, 15 minutes) closes ended periods: published with what was written, or `CLOSED` when nothing was. Until then a side sees only its own review (`carReviewSeenBy`/`renterReviewSeenBy`). The host may reply once to a published car review within 30 days (`Reply`).
- **Removal by staff** (`POST /admin/trip-reviews/{bookingId}/car-review|renter-review/removal`, reason `RemovalReason`: irrelevant, personal information, offensive, discrimination, extortion, other policy breach): the review is kept with its `Removal` and its shown flag goes off, so it leaves every list and average. Nothing is deleted.
- **Ratings:** averages over shown reviews only (repository fragment `ReviewRatings`, Criteria API in `infrastructure.persistence.ReviewRatingsImpl`, registered in `spring.factories`). A car's or host's rating is public only from 3 reviews (`CarRatings.MIN_REVIEWS_TO_SHOW`); before that it is `null` and the frontend shows "New".
- **Events** (`reviews.events`): `CarReviewSubmitted`, `RenterReviewSubmitted` (first write only; Notifications emails the other side it may now review), `TripReviewsPublished` (both are emailed), `CarReviewRemoved`, `RenterReviewRemoved` (no listener yet).
- **API:** `GET /api/v1/trip-reviews/to-write`, `GET /trip-reviews/{bookingId}` (renter or host of the trip), `PUT /{bookingId}/car-review` (RENTER), `PUT /{bookingId}/renter-review` and `PUT /{bookingId}/car-review/reply` (HOST); `GET /car-reviews?listingId=&page=&size=` (public: car and host rating, reviews with replies), `GET /car-reviews/mine` and `GET /car-reviews/mine/rating` (HOST: all their cars; the rating is what the host dashboard shows); `GET /renter-reviews?bookingId=` (HOST of that booking: what other hosts said about the renter), `GET /renter-reviews/mine` (RENTER).
- Not built: reviews of trips cancelled by the host (Airbnb's automatic note), photos in reviews, reporting a review by its subject, a staff screen.

## 22. Host dashboard and performance

Research and definitions: `docs/host-portal/host-dashboard-v1-research-and-plan.md` (keep later iterations as new `-v2-...` files).

- **Dashboard = what needs doing now; Performance = how the business goes over time** (Airbnb's Today tab and Turo's host metrics). No backend "dashboard" module: it would have to ask Booking, Listing, Hosts, Balances, Inspections and Messaging, a chain the one-hop rule forbids. The frontend's server action fans out over each module's own endpoints.
- **Booking** answers trips, utilization and reliability: `GET /api/v1/host-performance?months=` (HOST, 1–24, default 12; `HostPerformanceController` → `IHostPerformanceService` → value object `booking.domain.model.HostTrackRecord`, built from the host's bookings and car calendars). Every number is defined there: a trip holds the car's days (confirmed, in progress, completed); bookable days = days since the calendar opened minus active blocks (`CarCalendar.bookableDaysWithin`; paused periods count as bookable, Booking has no history of them); utilization = booked ÷ bookable; acceptance = accepted ÷ (accepted + declined by the host + expired), requests declined because the dates were taken left out; response rate; median response time from `Booking.answeredAt` (V90, set by `accept` and the host's `decline`); cancellation rate = host cancellations ÷ bookings ever confirmed, last 365 days. The window is whole calendar months, the current one to date.
- **Balances** answers money: `GET /api/v1/balances/me/earnings-history?months=` (value object `balances.domain.model.EarningsHistory`: the host's share after fee and refunds, `remainingNetMinor`, by the month of the trip's pick-up day, and by car; this month and last month). `app.balances.zone` is bound in `BalancesProperties.zone`.
- **Reviews** answers ratings: `GET /api/v1/car-reviews/mine/rating` (section 21; `null` until 3 shown reviews, shown as "New"). Listing views and conversion are not recorded yet (plan section 7).

## 23. Map locations (pick-up spot)

Research and plan: `docs/listing/map-location-v1-research-and-plan.md` (later iterations as new `-v2-...` files).
- Listing's `Location` is the car's pick-up spot: the host's pin (`latitude`, `longitude`, confirmed on a map, not a
  geocoder's guess), `address`, `city` and optional `pickupInstructions` (at most 500 characters).
- **The exact spot is private until a trip is confirmed.** Every public response (`PublicLocationResponse`: car page,
  search, home rows) shows `Listing.approximateLocation()`: the pin moved 200 to 500 m in a direction fixed by the
  listing id, with `radiusMeters` 600 that always contains the real spot. Search's `distanceKm` is measured to it too.
  Only the host's own `ListingResponse` has the exact `LocationDto`.
- `CarListed` and `ListingSummaryChanged` carry `pickupLatitude`, `pickupLongitude`, `pickupInstructions`; Booking's
  `CarSummary` copies them (calendar, then each booking as booked). `BookingResponse.pickupSpot` shows them only once
  the trip was confirmed (`Booking.visiblePickupSpot()`), like `pickupAddress`.
- Copies from before v1 have no pin until Listing publishes the car's summary again; `scripts/backfill-pickup-points.sql`
  fills a local database once (a dev script, not a migration, because migrations never read another module's schema).
- Delivery and "where did you leave the car" at check-out: section 24. A different return spot is still to come.

## 24. Delivery (address and airport)

Plans: `docs/booking/delivery-v1-research-and-plan.md` (address within a radius), then
`docs/booking/delivery-v2-airport-handover.md` (airports), then `delivery-v3-search-reach.md` (cars that come to the
searched area show in search). Everything is the host's choice per car.
- **Listing owns the offer:** `DeliveryOffer` (embedded, `NULL` = no address delivery: radius 1 to 50 km, base fee,
  optional fee per km, optional free from 2/3/5/7/14 days) and `AirportDelivery`s (JSONB: an `Airport` from the fixed
  list, fee, `AirportHandover`, instructions). `Listing.changeDelivery` sets both; `ListingDeliveryChanged` and
  `CarListed` carry `DeliveryOptions`. The car's home pin stays its location everywhere; airports are extra handover
  places. Public responses show the terms, never the spot.
- **Search (v3):** besides the cars in the area, results add cars whose delivery radius reaches the searched centre
  (a second query over the area + 50 km, `offersAddressDelivery`, then `Listing.deliveryEstimateTo`) and cars handed
  over at an airport in the area (`delivery_airport_codes` `LIKE '%,SKP,%'`). Each hit carries `airport` and
  `delivery` (`DeliveryEstimate`: whole km and base + per-km fee, the rule Booking quotes; free-from-days not applied).
  The listing's location stays the car's own area. Sorted by reach (`ListingMatch.reachKm`: 0 when delivered, else the
  nearer of car and airport). `delivery=true` keeps hits with an airport or a delivery.
- **Booking prices it:** `CarCalendar` copies the terms (`DeliveryTerms`, `AirportTerms`); `quoteDelivery` checks the
  radius against the pick-up pin (whole km, rounded up) or the airport, and prices it (airport fees are never free by
  trip length). The booking keeps `Delivery`; price = trip price + fee (`Booking.tripPrice()` for per-day maths). Public
  `GET /api/v1/car-calendars/{id}/delivery-quote`. Delivered trips never show the car's own spot.
- **Payments:** the hold is quoted with the delivery place and must match the booking's; `TripPayment.deliveryFeeMinor`.
  A late renter cancellation deducts the first day of the trip price only; cancellations always return the fee.
- **Inspections:** the check-out of a delivered trip asks where the car was left (`ParkingSpot` + `PARKING` photo,
  required at airports; `PUT .../check-out/parking-spot`).

## 25. Support (in-app support cases and the staff console)

Since migration step 7 Support runs as its own service (`services/support`, section 31) and keeps the staff audit log;
its code left the monolith in step 11. Change Support in the service only.

Research and plans: `docs/support/support-system-v1-research.md`, `support-system-v2-plan-in-app-messaging.md`, then
`support-system-v3-separate-staff-app.md`, `support-system-v4-domain-driven-research.md`, then
`support-system-v5-overdue-escalation-accounts.md`, then `support-system-v6-plan-staff-actions-claims-audit.md` (the one
being built, in slices; keep later iterations as new `-v7-...` files).

- **Own bounded context `support`**, schema `support`, built to become its own service: everything it needs from
  others is a port or an event, and it never changes another module (money and account actions stay with their
  owners' admin endpoints).
- **`SupportCase`** (`support.cases`, audited): requester (`Requester`: `RENTER`/`HOST`, account id, name), topic
  (`CaseTopic`), subject (3–120), optional trip (`CaseTrip`, Booking's answer when opened; the trip must be the
  requester's own), origin (`REQUESTER`, `STAFF`, `SYSTEM`), `internal`, priority (`PriorityRules`: safety and trip
  problems around the trip's days are urgent; staff may change it), status `NEW → OPEN | PENDING | ON_HOLD → SOLVED →
  CLOSED`, assignee, SLA due times (`SlaPolicy`, calendar time, `app.support.sla.*`), satisfaction (1–5, once, after
  solved). Rules in the aggregate: at most 5 unsolved cases per requester; a closed case never changes; internal cases
  take no public replies and are never shown to the requester; the requester's message reopens a solved case; a
  public agent reply stops the SLA clock and assigns an unassigned case to that agent; read markers only move forward.
  **v5:** an urgent or high case whose reply is late registers `SupportReplyOverdue` once per due time
  (`reportOverdue`, `overdue_reported_for`); a trip case's priority rises as the trip nears (`raisePriorityForTrip`:
  `PriorityRules` again, only upwards, never after staff chose one, `priority_set_by_staff`; internal system line);
  a suspended or closed account is noted on its unsolved cases (`requesterAccountChanged`, `requester_account_state`),
  a closed account's pending case is solved without an email and a closed account takes notes only (422 on a reply).
  **v6:** `CaseTopic.APPEAL` (HIGH): an appeal of a suspension or termination; the staff member who decided
  (`restricted_by`) can't reply to or take it (`ensureNotTheDecider`).
- **Account actions and appeals (v6, slice 1).** Renters and Hosts own them: `RenterAccount` / `HostAccount`
  `suspend`, `terminate` (also from suspended), `reinstate` (hosts go back to their status before), each with an
  `AccountRestriction` (`restriction_*` columns: `RestrictionKind`, `RestrictionReason`, a statement of reasons 20–2000
  characters, who, when, `appealUntil` = 6 months, EU DSA Articles 17 and 20) and events `...Suspended`,
  `...Terminated`, `...Reinstated` carrying them. Staff API: `GET /api/v1/admin/renters|hosts?q=&status=&page=&size=`
  (name, email or id; `...Specifications.matching`), `GET /{id}`, `POST /{id}/suspension|termination|reinstatement`
  (termination SUPERVISOR). Notifications emails `ACCOUNT_SUSPENDED`, `ACCOUNT_TERMINATED` (reason, statement, appeal
  link `/appeal` or `/host/appeal`, deadline) and `ACCOUNT_REINSTATED`. Support keeps **`RequesterStanding`**
  (`support.requester_standings`, audited, id from kind + account, later events win): a closed account opens no case,
  a terminated one only an `APPEAL`, an appeal needs a restriction still within `appealUntil`.
  **A termination ends the account's open trips** (Booking's `TerminatedAccountsListener`, bean
  `bookingTerminatedAccountsListener`, on `RenterTerminated` and `HostTerminated` → `ITerminatedAccountService`, one
  booking per `REQUIRES_NEW` transaction, idempotent): `Booking.endBecauseAccountTerminated` declines an open request
  (`DeclineReason.ACCOUNT_RESTRICTED`) and cancels a confirmed trip by our team (`CancellingParty.SUPPORT`,
  `CancellationReason.ACCOUNT_RESTRICTED`, the deciding staff member as actor), so Payments refunds everything or lets
  the hold go and any security deposit is released or cancelled (section 27); a trip under way goes on. Notifications
  emails both sides (`BOOKING_CANCELLED_BY_SUPPORT_*`, and `BOOKING_REQUEST_ENDED_BY_SUPPORT_RENTER|_HOST` for a
  request) and Messaging posts a notice. Neither counts in the host's reliability. A suspension cancels nothing.
- **Cars and trips (v6, slice 2).** Each owner keeps its own staff actions; Support only links them to a case.
  - *A case about a car:* `SupportCase.listing` (`CaseListing`: listing id and the car's name when opened,
    `listing_*` columns); a host opens one only about their own car (`aboutCar`, 403 otherwise), staff about any.
    Staff queue filters `listingId` and `bookingId` list a car's or a trip's cases.
  - *Listing:* `ListingStatus.REMOVED` by staff (`Listing.removeByStaff`: `ListingRemovalReason`, a statement of
    reasons 20–2000 characters, who, when and the status before; EU DSA Art. 17) and `restoreByStaff` (back to
    in progress, submitted or delisted when it was, otherwise `PAUSED`, so the host resumes it). A car that was on the market also publishes `ListingDelisted`
    (Booking closes its calendar, Favourites marks it). **Car removal v1:** a car a renter has on a trip can be neither
    removed nor delisted by its host (422; `Listing.removeByStaff` / `delist` take `carOnTrip`, asked through Listing's
    port `listing.TripsUnderWay`, Booking's `GET /internal/v1/trips-under-way/{listingId}`), and Booking cancels the
    car's upcoming confirmed trips: by our team (`LISTING_REMOVED`) on `ListingRemoved`, as the host's cancellations
    (`CAR_DELISTED`, set only by Booking) on `ListingDelisted` with cause `HOST`; a car delisted because its host's
    account ended (cause `HOST_ACCOUNT_ENDED`) is left to the account's events. Events `ListingRemoved` (Notifications emails `LISTING_REMOVED` with a link to
    `/host/support/new?listingId=`, which is how the host asks us to look again) and `ListingRestored`
    (`LISTING_RESTORED`). Staff API `GET /api/v1/admin/listings?q=&hostId=&status=&page=&size=` (make, model, city or
    id; `ListingStaffSpecifications`), `GET /{id}` (the whole listing and its removal), `POST /{id}/removal|restoration`.
  - *Booking:* `Booking.cancelBySupport` (`CancellingParty.SUPPORT`; confirmed trips only, at any date; a trip under
    way is refused: give a goodwill refund instead). Reasons `SAFETY_CONCERN`, `LISTING_REMOVED`,
    `ACCOUNT_RESTRICTED` are staff-only (`CancellationReason.onlyForSupport`, 422 for hosts and renters).
    `BookingCancelled` refunds everything (`RefundPolicy`: `CancellingSide.SUPPORT`) and Notifications emails both
    sides (`BOOKING_CANCELLED_BY_SUPPORT_RENTER|_HOST`). Staff API `GET /api/v1/admin/bookings?bookingId=&renterId=
    &hostId=&listingId=&status=&page=&size=` (`BookingStaffSpecifications`, latest pick-up first), `GET /{id}`,
    `POST /{id}/cancellation` `{reason, message}`.
  - *Payments:* a goodwill refund (`Refund.GOODWILL`, `TripPayment.refundGoodwill`: who, a note for the record, the
    case) of a charged trip, up to what can still go back; an agent may give at most
    `app.payments.goodwill-agent-limit` (`PAYMENTS_GOODWILL_AGENT_LIMIT`, default 100 EUR) per trip, more needs
    `SUPERVISOR` (403). Sent like any refund (outside a transaction, then `finishPendingRefunds`). Staff API
    `GET /api/v1/admin/trip-payments?bookingId=` (refunds, disputes, `agentGoodwillLeft`),
    `POST /{id}/goodwill-refunds` `{amount, note, caseId}`.
  - *Balances:* goodwill is the platform's loss, never the host's: `GOODWILL_REFUNDED` (`PLATFORM_LOSSES` debit,
    `PROVIDER_CLEARING` credit) leaves the earning as it is. A later full refund (a cancellation) takes the rest from
    the host's earning and gives the goodwill back to `PLATFORM_LOSSES` (`tripRefundedAfterGoodwill`), so the earning
    ends `REVERSED` and every account nets to zero.
  - *Inspections:* `GET /api/v1/admin/trip-inspections/{bookingId}` (both inspections) and
    `GET /api/v1/admin/car-damages?listingId=` (the car's whole damage register, repaired too).
- **`CaseEntry`** (`support.case_entries`, audited): sequence per case, author (`REQUESTER`, `AGENT`, `SYSTEM`),
  visibility (`PUBLIC`, `INTERNAL` notes), text up to 5000 and/or up to 10 photos (`EntryBody`: text or photos; V143
  `photo_ids` JSONB). Saved with its locked case (section 8). **Photos** both ways (requesters' messages, staff replies
  and notes) are Media `PUBLIC` images; an entry keeps only their ids. `SupportImage` (`support.images`) is the local
  copy of Media's answers (`MediaEventsListener`, bean `supportMediaEventsListener`), and how each photo shows is
  worked out when the thread is read (`ThreadPhotos` → `ShownPhoto`: `PROCESSING`, `READY`, or `REJECTED` also when the
  image isn't the author's own: the requester's kind and id, or `STAFF` and the agent's id).
  **`SupportAgent`** (`support.agents`, id = the staff `sub`, linked by `PUT /admin/support/agents/me` on the first
  staff login). **`SupportMacro`** (`support.macros`): saved replies, retired, never deleted.
- **A case follows every damage claim (claims v2):** `ClaimEventsListener` (bean `supportClaimEventsListener`) →
  `IClaimCaseService`: `DamageClaimFiled` opens an internal `DAMAGE` case about the host and the trip
  (`SupportCase.openForClaim`, `claim_id` unique, `NORMAL`, `ON_HOLD`); each later step adds a system line
  (`claimProgressed`, idempotent by `case_entries.source_event_id`) and moves it by `ClaimCaseStage`: `WAITING`
  (renter to answer or to pay: on hold, no SLA clock), `NEEDS_DECISION` (disputed or unanswered: open, the reply
  clock starts) and `SETTLED` (paid, denied or withdrawn: solved without an email). A claim filed before claims v2
  gets its case on its next step. Staff `GET /admin/support/cases?claimId=`; staff case responses carry `claimId`.
  Claims v3 adds a line for each collection step (`ClaimCaseStage.UNCHANGED`: overdue, a failed automatic charge,
  the protection fund paying the host), moves it to `NEEDS_DECISION` when Payments escalates an unpaid claim (staff
  consider suspending the renter, reason `UNPAID_CLAIM`), and the paid line says whether the card was charged
  automatically or the fund gets the money back.
- **Internal cases** from other modules' events (`MoneyEventsListener`, bean `supportMoneyEventsListener`, idempotent by
  `source_event_id`): `TripPaymentRefundFailed` (about the renter), `TripPaymentDisputed`, `PayoutFailed` (about the
  host). Account events (`AccountEventsListener`, bean `supportAccountEventsListener`, each case `REQUIRES_NEW`).
  **Housekeeping** (`CaseHousekeepingJob`, `app.support.housekeeping`, 15 minutes), each case in its own transaction:
  trip priorities rechecked (trips starting within a day, through `ITripDirectory`), late replies reported, cases
  pending on the requester for `solve-pending-after` (10 days) solved, solved cases closed after `close-solved-after`
  (7 days).
- **Events** (`support.events`): `SupportCaseOpened`, `SupportReplyPosted`, `SupportCaseSolved`, `SupportReplyOverdue`.
  `SupportAgent` publishes `AgentContactDetailsChanged` (name and email; Notifications keeps a copy). Notifications emails
  the requester (`SUPPORT_CASE_RECEIVED`, `SUPPORT_REPLY`, `SUPPORT_CASE_SOLVED`, all `ACCOUNT`; never for internal
  cases) and alerts the support inbox about urgent cases (`SUPPORT_URGENT_ALERT` to `SUPPORT_ALERTS_EMAIL`, empty =
  none, linking `STAFF_APP_URL` + `/cases/{id}`), and a late reply (`SUPPORT_REPLY_OVERDUE`) to the assigned agent,
  or to `SUPPORT_ALERTS_EMAIL` when unassigned. Staff case responses carry `requesterAccountState`.
- **API:** requesters (RENTER or HOST) `/api/v1/support/**`: `GET|POST /cases`, `GET /cases/{id}`,
  `GET|POST /cases/{id}/messages` (cursor `before`), `PUT /cases/{id}/read-marker` `{upToSequence}`,
  `POST /cases/{id}/resolution`, `PUT /cases/{id}/satisfaction`, `GET /unread`. Staff (STAFF)
  `/api/v1/admin/support/**`: `GET /cases?queue=` (`MINE`, `UNASSIGNED`, `OPEN`, `WAITING`, `SOLVED`, `CLOSED`,
  `INTERNAL`; or `requesterKind` + `requesterId`), `POST /cases`, `GET /cases/{id}`, `GET /cases/{id}/entries`,
  `POST /cases/{id}/replies` `{text, then}`, `POST /cases/{id}/notes`, `PUT /cases/{id}/assignee|priority|status`,
  `GET /stats`, `GET /agents`, `PUT /agents/me`, `GET|POST /macros`, `PUT /macros/{id}`, `POST /macros/{id}/retirement`.
- **Frontends:** renters and hosts in the main app, inside Messages (v6 slice 4: listed with the trip chats under a
  Support filter, the case opens at `/inbox/support/{id}` / `/host/messages/support/{id}`, "Contact support" in a
  dialog; `/support`, `/host/support` and the emails' `/support/{id}` links redirect there; polling, no WebSocket); staff in the
  separate staff console `../peer-2-peer-car-sharing-staff` (port 3001, realm `staff`; the realm's `carsharing-web`
  client redirects there, `scripts/keycloak-staff-app.sh` updates an existing Keycloak). The console's Accounts
  (search, account page with suspend, reinstate and, for supervisors, terminate and the account's staff history) and
  Audit log (supervisors) send `X-Support-Case` when staff act from a case. Cars (search, car page: remove, restore,
  trips, cases, damage history) and Trips (search, trip page: payment and refunds, both inspections side by side,
  cancel, goodwill refund, open a case with the renter or the host) are linked from a case with `?case=`. The main app
  shows a restricted account a notice on every page and its appeal at `/appeal` / `/host/appeal`, and a host a car we
  removed with the reason and "Ask us to look again". Claims (section 26): the queue, a claim's page with the decision,
  and the claims on car, trip and account pages.
- Not built: live push, attachments other than photos, payout freezes
  and ledger adjustments from the console, business-hours SLAs. Before production: OTP for staff logins, `SUPPORT_ALERTS_EMAIL`, `STAFF_APP_URL`.

- **Extra mileage v1.** `MileageChargeDisputed` and `MileageChargeRefundFailed` open internal PAYMENTS cases (`MoneyEventsListener`); staff decide on the trip page of the staff console (Extra kilometres card).

## 26. Damage claims

Plan: `docs/support/support-system-v6-plan-staff-actions-claims-audit.md`, slice 3 (keep later iterations as new files).

- **Own bounded context `claims`**, schema `claims`, like Turo's and Getaround's damage claims: after a trip the host
  claims repair costs, the renter accepts or disputes, our team decides disputed or unanswered claims. Claims v2
  (`docs/claims/damage-claims-v2-resolution-centre-and-payment.md`, like Airbnb's Resolution Center): a support case
  follows each claim (section 25), and what the renter owes is paid by card in the Resolution centre (Payments,
  section 16) and credited to the host without a fee (Balances, section 16a). Claims itself never touches money.
- **`DamageClaim`** (`claims.damage_claims`, one per trip, audited): trip copy (`Trip` from Booking's answer: booking,
  car, host, renter, dates), `ClaimItem`s (JSONB: description 10–1000, estimate up to 50,000 with 2 decimals, up to
  8 linked damages, up to 10 photos; at most 10 items, total at most 50,000), the linked damage as reported
  (`ReportedDamage`, JSONB copy of `inspections.TripDamages`), the claimed `Money`. Status `FILED → ACCEPTED |
  IN_REVIEW → APPROVED | PARTLY_APPROVED | DENIED`, or `WITHDRAWN` while `FILED`/`IN_REVIEW`. Rules in the
  aggregate: only the trip's host files, only for a completed trip, within `app.claims.filing-window` (72 h) after the
  return day ends in `app.claims.zone`; linked damage must be found at check-out of this trip (check-in damage was
  there before); photos must be the host's own processed images (`ClaimPhoto`); the renter answers before
  `answerDueAt` (`app.claims.answer-window`, 48 h; a dispute needs a reason of at least 10 characters); comments from
  both sides while open; staff decide only `IN_REVIEW` claims (amount 0..claimed, `DecisionReason`, a note both sides
  read; the outcome follows from the amount); staff notes at any time, never shown to the host or renter, nor are
  staff names. `ClaimDeadlineJob` (`app.claims.deadline-check`, 15 minutes) sends unanswered claims to review.
- **`ClaimEntry`** (`claims.claim_entries`, audited): the claim's history (filed, accepted, disputed, no answer,
  comment, note, decided, withdrawn), numbered per claim, saved with its locked claim (like Support's entries).
  **`ClaimPhoto`** (`claims.claim_photos`): local copy of Media's public images with their uploader (`ImageProcessed`,
  `ImageRejected`; bean `claimsMediaEventsListener`).
- **Events** (`claims.events`): `DamageClaimFiled`, `DamageClaimAnswered`, `DamageClaimDecided`,
  `DamageClaimWithdrawn`. Notifications emails the renter a new claim and a withdrawal, the host the answer, and both
  the decision (`DAMAGE_CLAIM_*`, all `ACCOUNT`, links `/claims/{id}` and `/host/claims/{id}`).
- **API:** `/api/v1/claims`: `GET /filing?bookingId=` (HOST: can I file, until when, the trip's reported damage),
  `POST /` (HOST), `GET /mine?listingId=` (HOST), `GET /about-me` (RENTER), `GET ?bookingId=`, `GET /{id}`,
  `POST /{id}/answer` `{accept, comment}` (RENTER), `POST /{id}/comments`, `POST /{id}/withdrawal` (HOST). Staff
  `/api/v1/admin/claims`: `GET ?status=` (`IN_REVIEW`, `FILED`, `ACCEPTED`, `DECIDED`, `WITHDRAWN`, `ALL`, or
  `listingId`/`bookingId`/`hostId`/`renterId`), `GET /stats`, `GET /{id}`, `POST /{id}/decision`, `POST /{id}/notes`
  (recorded in the staff audit log like every admin request).
- **Frontends:** the trip page's claim card files one (`/host/claims/new?trip=`) or opens it (`/host/claims/{id}`,
  `/claims/{id}`, also the emails' links). Since claims v2 (Marko, 2026-12-08: "a tab for disputes ... so payment
  happens there") every claim is also listed in the **Resolution centre** (`/resolution-centre` in the renter's
  account menu, `/host/resolution-centre` in the host sidebar; `/claims` and `/host/claims` redirect there) from
  `GET /claims/about-me` and `/claims/mine`, with what to do next; the renter pays there. Staff work the queue at
  `/claims` in the staff console, which links each claim to its support case and shows the payment.
- **Unpaid claims (claims v3):** Payments collects them (section 16): reminder, overdue (no new trips), automatic
  charges of the card the renter booked with when they agreed at checkout, escalation to staff, and the protection
  fund paying the host at 30 days (section 16a). Notifications emails `CLAIM_PAYMENT_REMINDER_RENTER`,
  `CLAIM_PAYMENT_OVERDUE_RENTER`, `CLAIM_AUTO_CHARGE_FAILED_RENTER`, `CLAIM_AUTO_CHARGED_RENTER` and
  `CLAIM_COVERED_HOST` (all `ACCOUNT`, from `payments :: events`, `ClaimCollectionNotificationsListener`).
- Security deposits: section 27. Not built: payment plans, an outside collection agency,
  refunds of a claim payment, evidence from repair shops beyond photos, appeals of a decision, claims by renters
  against hosts.

## 27. Security deposits

Plan: `docs/payments/security-deposit-v1-plan.md` (keep later iterations as new `-v2-...` files). Like Turo's and
Getaround's deposits: a hold on the renter's card during the trip, never a charge unless a damage claim needs it.

- **Listing owns the offer:** `Listing.securityDeposit` (`Money`, `NULL` = none, whole amounts from
  `MIN_SECURITY_DEPOSIT` 50 to `MAX_SECURITY_DEPOSIT` 3000, V150), `changeSecurityDeposit` from
  `PUT /api/v1/listings/{id}/security-deposit {amount}` (HOST, own car); `ListingSecurityDepositChanged` and `CarListed`
  carry it, `PublicListingResponse.securityDeposit` shows it before booking. Trips already booked keep theirs.
- **Booking copies it:** `CarCalendar` keeps the car's deposit, each `Booking` copies it when placed
  (`security_deposit_*`, V151, `BookingResponse.securityDepositAmount`) and `BookingConfirmed` carries it.
  `Booking.startTrip` refuses to start a trip with a deposit until Booking's own port `booking.TripDeposits` (implemented
  by `payments.infrastructure.booking.TripDepositsForBooking`) says it is held.
- **Payments holds it:** `SecurityDeposit` (`payments.security_deposits`, id = the booking id, audited, V152), opened
  `AWAITING_HOLD` from `BookingConfirmed` (`SecurityDepositsListener`, bean `paymentsSecurityDepositsListener`). The renter
  holds it from the trip page from the day before the pick-up day (`POST /api/v1/payments/me/trip-deposits/{bookingId}/hold
  {paymentMethodId}`, 3-D Secure through `/confirmation`); Stripe: a separate manual-capture PaymentIntent. Statuses
  `AWAITING_HOLD → (ACTION_REQUIRED) → HELD`, then `RELEASED`, or for a claim `CAPTURING → APPLIED` (`CHARGED` while the
  claim is still open), `LAPSED` when the card network let the hold go first, `CANCELLED` with the booking.
  `SecurityDepositJob` (`app.payments.deposit-check`, 15 minutes) → `ISecurityDepositService`, each step in its own
  transaction, provider calls outside, idempotency key per attempt:
  - **renews** a hold `app.payments.deposit.renew-before` (24 h) before it ends (Stripe card holds last 7 days;
    `extended-authorization` asks for up to 30, needs IC+ pricing), off-session with the renter's consent from checkout;
    a bank that refuses is left to the renter (`SecurityDepositRenewalFailed`, email);
  - **releases** it `app.payments.deposit.release-after` (24 h) after the trip ends (`BookingCompleted`, `releaseAt`)
    unless the host filed a claim by then (`DamageClaimFiled` keeps it: `SecurityDepositKeptForClaim`); hosts keep
    their 72-hour filing window, and a claim filed after the release is collected by card as before (section 16);
  - **uses** it for a settled claim: `ClaimCharge` (accepted or approved) takes what it can from the hold by partial
    capture (`SecurityDepositCaptured`, the rest of the hold goes back), `SecurityDepositApplied` tells Payments' own
    `ClaimCharge` what is still `due` (paid in the Resolution centre as before, `fromDeposit` on
    `ClaimChargeResponse` and `claims.ClaimPayment`); a hold about to end under an open claim is captured first
    (`CHARGED`) and what the claim doesn't need is refunded (`SecurityDepositRefunded`); a withdrawn or zero claim lets
    it go. `ClaimChargePaid` with amount 0 means the deposit paid it all.
- **Balances** (V153): `RENTER_DEPOSITS` ledger account; `DEPOSIT_CAPTURED` (`PROVIDER_CLEARING` debit,
  `RENTER_DEPOSITS` credit), `DEPOSIT_APPLIED` (`RENTER_DEPOSITS` debit, `HOST_PENDING:<host>` credit, with a
  `HostEarning` of kind `DEPOSIT`: no fee, transfer from the deposit's charge, group `claim_<id>`) and
  `DEPOSIT_REFUNDED` (`RENTER_DEPOSITS` debit, `PROVIDER_CLEARING` credit); keys `deposit-captured|applied|refunded:<booking>`.
- **Notifications** emails the renter (`DEPOSIT_HELD_RENTER`, `DEPOSIT_RENEWAL_FAILED_RENTER`, `DEPOSIT_RELEASED_RENTER`,
  `DEPOSIT_KEPT_FOR_CLAIM_RENTER`, `DEPOSIT_APPLIED_RENTER`, all `ACCOUNT`); **Support** adds lines to the claim's case.
- **API:** `GET /api/v1/payments/trip-deposits/{bookingId}` (the trip's renter or host), the renter's hold and
  confirmation above, staff `GET /api/v1/admin/trip-deposits/{bookingId}`. Frontends: the host's car menu "Deposit"
  (`/host/vehicles/{id}/deposit`), the car page and checkout, the trip page's deposit card (both sides), the staff
  console's trip page.
- Not built: deposits taken for unpaid trip extras (fuel, tolls), a deposit waived for trusted renters.

## 28. Kafka (microservices step 0)

Decisions and reasons: `docs/architecture/kafka-step0-v1.md` (keep later iterations as new `-v2-...` files). Nothing is
extracted and nothing reads the topics yet: Kafka only mirrors events, so later services can start from them.

- **Selection rule:** an event is `@Externalized` when a module in another of the eight future services (grouping v1/v2)
  listens to it: 77 event types today. Events listened to only inside the same future service (`DatesBlocked`,
  `TripPaymentAuthorized`, ...) or by nobody stay in-process.
- **Topics:** one per publishing module and aggregate, `carsharing.<module>.<aggregate-plural>` (14 today, for example
  `carsharing.booking.bookings`, `carsharing.renters.renter-accounts`); **key = the aggregate's id** (`bookingId`,
  `renterId`, ...), so all events of one aggregate share a partition. The `...EmailChangeRequested` events carry the
  confirmation token and go to their own topics `carsharing.renters|hosts.email-change-requests` with 1 day retention.
  The topic is named only in the annotation: `shared.infrastructure.messaging.ExternalizedEventTypes` scans them and
  creates the topics (`app.event-topics.*`: 3 partitions, replication 1 locally).
- **Message:** JSON of the event record (the application's Jackson mapper; `Money` as `{amount, currency}` only), headers
  `event-type` (the record's simple name, unique), `event-id` (its `eventId`) and Spring's `__TypeId__` set to the same
  simple name, never a Java package.
- **Contract changes (D6):** add fields only (optional, consumers ignore unknown fields); never rename, remove or change
  the type or meaning of a field or the record's name. A breaking change is a new event type (`BookingConfirmedV2`)
  published next to the old one until no consumer reads the old one; a new key or partitioning is a new topic.
- **Outbox and failures:** the Kafka externalizer is one more listener of the event publication registry, so the send is
  recorded with the business transaction and in-process listeners never wait for Kafka. If Kafka is down the API
  starts anyway (topics created later), a send fails after `max.block.ms` (2 s), the entry stays incomplete and
  `ExternalizationResendJob` (`app.event-topics.resend-every`, 1 minute) creates missing topics and resends only the
  externalizer's entries. Order on a topic is not guaranteed (async sends, resends): consumers use `occurredAt`,
  `event-id` and forward-only rules, as in-process listeners already do. `EVENTS_EXTERNALIZATION_ENABLED=false` turns
  it off.

## 29. Gateway, containers and observability (microservices step 2)

As built: `docs/architecture/migration-step-2-gateway-v1.md` (keep later iterations as new `-v2-...` files).

- **The gateway is the only way in.** `gateway/` (Spring Cloud Gateway Server WebFlux) listens on 8080; the Trips
  service runs on 8081 (`SERVER_PORT`), the others on their own ports. Each service has a route with its own paths and
  `<SERVICE>_URL` (`TRIPS_URL`, `MEDIA_URL`, ...). Since step 11 there is no catch-all: a path no route names is a 404
  at the gateway, so a new endpoint under a new path needs its route. `/internal/**` is always 404
  (`InternalPathsFilter`): service-to-service endpoints never go through the gateway.
- **Tokens:** the gateway checks signature, expiry, issuer (the same three realms) and audience and answers 401 for a
  bad token; requests without one go on. It decides no roles: every service keeps its own `SecurityConfig` rules.
- **CORS** is answered by the gateway (`CORS_ALLOWED_ORIGINS`); the Trips service still answers it too, for the rollback
  (Trips alone on 8080, as the monolith ran), and `DedupeResponseHeader` keeps one header. New services answer no CORS.
- **Resilience:** connect 1 s, response 30 s, GET retried on 502/503/504, a Resilience4j circuit breaker per route
  falling back to a 503 in the `ErrorResponse` shape (`FallbackController`). Every answer carries `X-Trace-Id`.
  Pooled connections idle for 15 s are dropped; the services keep idle connections 60 s
  (`server.tomcat.keep-alive-timeout`), so the gateway never sends on a connection a service already closed (step 11).
- **Rate limits** (`docs/architecture/redis-rate-limits-v1.md`): `RequestRateLimiter` with Redis token buckets, keyed by
  `RateLimitConfig.accountOrAddressKeyResolver` (the token's issuer and `sub`, else the client address from
  `X-Forwarded-For`, `app.rate-limits.trusted-proxies`). Every route: 20/s, burst 60 (`RATE_LIMIT_DEFAULT_*`);
  stricter routes listed first in `application.yml` (search, upload announcements, password and email changes).
  Over the limit: 429 with `Retry-After` (`RetryAfterFilter`). Redis down: requests go through. A new expensive
  endpoint gets its own route with a bucket, above the service's general route.
- **Services behind it** set `server.forward-headers-strategy: framework`, expose `/actuator/health/liveness` and
  `/readiness` (public), and get OpenTelemetry from the platform library: traces and logs over OTLP when
  `OTLP_EXPORT_ENABLED=true` (`OTLP_TRACES_URL`, `OTLP_LOGS_URL`), one trace from the gateway through the service.
- **One trace across services and Kafka** (`docs/architecture/migration-step-12-kubernetes-v8-tracing-and-logs.md`):
  every service sets `spring.kafka.template.observation-enabled` and `listener.observation-enabled` (the inbound
  relay's own container factory turns observation on in code), so an event carries `traceparent` and its consumers
  continue the trace; `spring.task.execution.propagate-context: true` carries it into `@ApplicationModuleListener`s
  (a service with executors of its own, like Community's WebSocket broker, also needs `spring.task.execution.mode:
  force`). Build HTTP clients from the injected `RestClient.Builder` (traced), never `RestClient.builder()`. No traces
  of `/actuator/**` or Spring Security's filters (`TraceNoiseConfig`). In the cluster: `otel-lgtm` in the platform
  chart (volume), URLs in `global.otel`, `otelEnabled` per chart; Tempo and Loki are data sources of the cluster's
  Grafana; find a request by its `X-Trace-Id`.
- **Images** are built with Jib (no Dockerfiles): set `jib.skip` false and `jib.image.name` in a deployable's pom. CI pushes them to GitHub Container Registry on a release (section 32).
- **Running:** IDE (each service with `./mvnw -pl services/<name> -am spring-boot:run`, plus `./mvnw -pl gateway spring-boot:run`); containers
  with `docker compose -f deploy/compose/docker-compose.yml -f deploy/compose/docker-compose.apps.yml up -d`
  (Grafana http://localhost:3030); the microservices branch side by side with
  `docker compose -f deploy/compose/docker-compose.side-by-side.yml --profile apps up -d` (gateway 8090, Trips
  8091, the other services 8092 to 8099, Grafana 3031).
- **Kubernetes** (since step 12 v5 in its own repository `../peer-2-peer-car-sharing-gitops`, before that `deploy/k8s`;
  Helm like the course; `docs/architecture/migration-step-12-kubernetes-v1.md`): one
  chart per deployable on the library chart `carsharing-common` (Deployment, Service, the deployable's own Secret
  `<name>-secrets` from `secrets` or `existingSecret`), `carsharing-platform` (shared ConfigMap, Ingress, and locally
  Postgres with one database per service, Kafka, Keycloak, S3Mock, smtp4dev). A new service gets a chart and an entry in
  `postgres.databases` and `scripts/local-cluster.sh` (both in the gitops repository). The JVM heap is `jvm.maxRamPercentage` of the memory limit (default 60;
  Media 50 with 1536 Mi): at 75 % the media service was OOM-killed processing photos. `local-cluster.sh` installs the services one at a time. Checked on k3s in
  Docker (Ingress on :8070); production hardening (Strimzi, CloudNativePG, NetworkPolicies, HPA, dashboards) is the
  next iteration. k9s is installed for monitoring (context `carsharing-k3s`).
- **The whole app on one address** (`migration-step-12-kubernetes-v2-frontend-one-address.md`): the web app runs in
  the cluster (chart `frontend`, image from the frontend repo's `Dockerfile`) and the Ingress sends `/api/auth` and
  every unrouted path to it, `/api` and `/ws` to the gateway, `/auth` to Keycloak. **One value, `global.appPublicUrl`**,
  decides Keycloak's public URL and issuer (`<appPublicUrl>/auth`), the login theme's links, `AUTH_URL`, CORS, the
  WebSocket origin and the image URLs; the realm files read it as `${CARSHARING_APP_URL:http://localhost:3000}`
  (Compose sets the same variable). Never hard-code `localhost:3000` or `:8070` anywhere else. The gateway drops
  `Cookie` before the services and accepts 64 KB of headers (the web app's login cookies); its WebSocket origins are
  `CORS_ALLOWED_ORIGINS`. Provider keys for a local cluster come from this repository's `.env.local`
  through the gitops repository's `scripts/local-secrets.sh` (`--apply`: the Secrets `<name>-local`, never in Git).
- **The staff console in the cluster** (`migration-step-12-kubernetes-v3-staff-console.md`): chart `staff` (image
  `carsharing/staff` from the staff repo's `Dockerfile`) with its own Ingress on its own host, **`global.staffPublicUrl`**
  (locally `http://staff.localhost:8070`), so its login cookies stay apart and production can put an allow-list on it
  alone. It calls the gateway (`API_INTERNAL_BASE_URL`) and Keycloak by Service name; the same value is the staff
  realm's redirect (`${CARSHARING_STAFF_APP_URL:http://localhost:3001}`) and Notifications' `STAFF_APP_URL`.
  An upgrade of `carsharing-platform` must repeat `--set keycloak.themeJarHostPath=...`, or Keycloak loses the theme.
- **GitOps and monitoring** (`migration-step-12-kubernetes-v4-argocd-and-monitoring.md`, then
  `migration-step-12-kubernetes-v5-gitops-repository.md`): the charts, the environments' values and the Argo CD
  Applications live in the private repository `peer-2-peer-car-sharing-gitops` (local checkout next to this one);
  Argo CD (http://argocd.localhost:8070) deploys from its `main` on GitHub, so a chart change reaches the cluster only
  after it is pushed. This repository only builds images (`carsharing/<name>:latest`, imported into the node, then
  `kubectl rollout restart`). Prometheus and Grafana (kube-prometheus-stack, http://grafana.localhost:8070) scrape
  every deployable's `/actuator/prometheus` (Micrometer: `micrometer-registry-prometheus` in the platform library and
  the gateway; permitted in `SecurityConfig`, never routed by the gateway); dashboards for the services, the gateway
  (rate limits as 429 per route), circuit breakers and Kafka lag are in the gitops repository. A new deployable adds
  `prometheus` to its exposure list and its name to `carsharing-monitoring`'s `springServices`. No Config Server:
  configuration is Helm values in Git, applied by Argo CD.

## 30. Platform plumbing for services (microservices step 3)

As built: `docs/architecture/migration-step-3-platform-plumbing-v1.md`; how a new service uses it:
`shared-lib/platform/README.md` (keep later iterations as new `-v2-...` files).

- **Owned modules:** `app.events.owned-modules` (empty = every module, as the monolith ran; a module switched off with
  `app.modules.<module>.enabled=false` is never owned) limits which events a deployable
  sends to Kafka and which topics it creates; the shared kernel is always owned. Relayed events are never sent back.
- **Inbound relay (inbox):** `app.events.inbound.enabled` / `.topics` (off when a deployable runs every module). `InboundEventRelay` reads
  the topics (group `carsharing-<spring.application.name>`), stores `event-id` in `public.messaging_inbox` and
  republishes the event in-process in one transaction, so `@ApplicationModuleListener`s work unchanged. Unknown types
  are skipped; unreadable records go to `<topic>.dlt` after 3 tries; other failures are retried without limit.
- **ShedLock:** every `@Scheduled` job also has `@SchedulerLock(name = "<module>.<Job>", lockAtMostFor = ...)`
  (`public.shedlock`, database time). A new job needs one too, with `lockAtMostFor` well above its run time.
- **Module switch:** `app.modules.<module>.enabled=false` leaves the module's beans out (its tables stay); used to
  switch a module off in the monolith once its service ran (until step 11 removed their code).
- **Staff audit log port (D10):** `StaffActionRecorder` → `shared.audit.IStaffActionSink`
  (`app.audit.staff-actions.sink`): `jpa` writes `audit.staff_actions` and stores `StaffActionRecorded` arriving from
  the others; `kafka` publishes `StaffActionRecorded` to `carsharing.audit.staff-actions` through the outbox. Since
  step 7 the support service keeps the log (`jpa`, reads the topic) and every other deployable, Trips included,
  sends (`kafka`); `GET /api/v1/admin/audit-log` is routed to Support.
- **New services:** Flyway starts from `shared-lib/platform/migration-template/V1__platform.sql`; HTTP clients follow
  the README's conventions (`@HttpExchange`, `spring.http.serviceclient.<target>.*`, Resilience4j, client-credentials
  token, `/internal/**`).

## 31. Extracted services (microservices step 4 onwards)

As built: `docs/architecture/migration-step-4-media-service-v1.md`, `migration-step-5-notifications-service-v1.md`,
`migration-step-6-community-service-v1.md`, `migration-step-7-support-service-v1.md`,
`migration-step-9-catalog-service-v1.md`, `migration-step-10-accounts-service-v1.md`,
`migration-step-11-trips-service-v1.md` (step 8, Balances as a service, skipped: D17)
(keep later iterations as new `-v2-...` files).

- **One deployable per service** in `services/<name>`: application class in `com.carsharing`, a copy of the module's
  packages (names never change), its own `application.yml`, Jib image `carsharing/<name>`, a route in the gateway
  with its paths (no catch-all since step 11) and `<NAME>_URL`. How to set one up: `shared-lib/platform/README.md`.
- **Its events** move to `contracts/<name>-events` (`git mv`, same package); producer and consumers depend on that jar.
  So do the events of the modules it listens to (step 5: eight libraries); Trips depends on those it publishes or listens to.
- **Its own database and user** (`carsharing_<name>`, `deploy/compose/postgres/init/03-create-service-databases.sh`)
  and Flyway history: `db/migration/platform/V1__platform.sql` from the template, then its schema's baseline as V2.
  Its migrations continue there, never in another service.
- **In the monolith (steps 4 to 10):** `app.modules.<name>.enabled: false` and the relay on for the service's topics;
  the listeners stayed as they were. Step 11 removed the switched-off code (the step tags keep it for a rollback) and
  archived its schemas as `retired_<module>` (`V19`).
- **No data moves** (Marko, 2026-12-09): from step 5 on a service starts on an empty database, without cutover or
  copy scripts; local copies fill from the compacted topics. Only Media's data was moved
  (`scripts/cutover-media-service.sh`, kept as history).
- **Stuck listener entries:** a service whose listeners are fed by the relay sets
  `spring.modulith.events.staleness.processing` and resubmits its failed entries (`shared-lib/platform/README.md`).
- **Media** (`services/media`, port 8082, database `carsharing_media`): publishes `carsharing.media.images`, sends its
  staff actions over Kafka to the audit log (Support's since step 7), listens to nothing.
- **Notifications** (`services/notifications`, port 8083, database `carsharing_notifications`, no HTTP API, no gateway
  route): reads 14 topics (56 event types, the three contact topics from the start), sends emails and texts,
  publishes nothing.
- **Community** (`services/community`, port 8084, database `carsharing_community` with the schemas `messaging` and
  `reviews`): Messaging and Reviews, routes `/api/v1/conversations/**`, `/messaging/**`, `/car-reviews/**`,
  `/renter-reviews/**`, `/trip-reviews/**`, `/admin/trip-reviews/**` and the WebSocket `/ws`; one instance only
  (presence and the STOMP broker are in memory, D5 part two not done; tickets are in Redis). Reads bookings, media images,
  host-accounts and the two contact topics; publishes `carsharing.reviews.trip-reviews` (Notifications) and its staff
  actions.
- **Support** (`services/support`, port 8086, database `carsharing_support`): support cases (routes
  `/api/v1/support/**`, `/admin/support/**`) and the staff audit log (`/admin/audit-log`, `audit.staff_actions` from
  the platform template, append-only). Reads bookings (its trip copies), media images, the account and contact topics,
  trip payments, claim charges, security deposits, payouts, damage claims and `carsharing.audit.staff-actions`;
  publishes `carsharing.support.*` (Notifications). Asks Listing over HTTP (below).
- **Failed listener entries** are sent again by the platform's `FailedListenersRetryJob` (`app.events.retry`, on in
  Trips, Community and Support; Notifications has its own job), stale `PROCESSING` entries count as failed after
  `spring.modulith.events.staleness.processing` (2 minutes).
- **Catalog** (`services/catalog`, port 8088, database `carsharing_catalog` with the schemas `listing` and
  `favourites`): Listing, Favourites and the vehicle catalog, routes `/api/v1/listings/**`, `/admin/listings/**`,
  `/favourites/**`, `/vehicle-catalog/**`. Reads host accounts and media images; publishes
  `carsharing.listing.listings` (Trips' relay reads it for Booking's copies). Answers Support's listed cars on
  `/internal/v1/listed-cars` (Support's `LISTING_URL` points here) and asks Booking which cars are free
  (`listing.infrastructure.booking.HttpListingAvailability`: 300 ms, circuit breaker `booking`, no retry; when Booking
  does not answer, search hits carry `datesChecked: false`) and, before a car is delisted or removed, whether it is on a
  trip (`HttpTripsUnderWay`: client group `booking-trips`, 500 ms, one retry, circuit breaker `booking-trips`; no answer
  is a 503).
- **Accounts** (`services/accounts`, port 8089, database `carsharing_accounts` with the schemas `renters` and `hosts`):
  renter and host accounts, their logins in Keycloak (`ILoginAccounts`), the license check and the hosts' phone codes,
  routes `/api/v1/renters/**`, `/hosts/**`, `/admin/renters/**`, `/admin/hosts/**`, `/webhooks/license-checks`,
  `/dev/fake-license-checks/**`. Wrong-password counts are in Redis, so it can run more than one replica. Publishes the account topics,
  the compacted contact topics and the email change topics; reads media images. Asks Balances (Trips) whether an
  onboarding host's payout account is ready (`hosts.infrastructure.balances.HttpPayoutReadiness`, D3: circuit breaker
  `balances`; activation fails closed with 503, the account's own responses show the payout account as not ready).
  Trips' relay reads the account and contact topics (Booking, Balances, Damage claims).
- **When a deployable starts reading a topic it used to publish** (a module moved out), or reads under a new group
  name, set its consumer group to the end of those topics first, with it stopped
  (`kafka-consumer-groups.sh --reset-offsets --to-latest`), so it does not replay its own old events (step 10: an old
  `RenterTerminated` would end trips again; step 11: the group `carsharing-monolith` became `carsharing-trips`).
- **Trips** (`services/trips`, port 8081, the monolith's database, `carsharing` / `carsharing_ms_s1` side by side):
  Booking, Payments, Trip inspections, Damage claims and Balances, what the monolith became in step 11 (grouping v2
  keeps them together: they call each other on write paths). Routes `/api/v1/bookings`, `/car-calendars`,
  `/host-calendars`, `/host-performance`, `/trip-inspections`, `/car-damages`, `/payments`, `/claims`, `/balances`,
  their `/admin/...` paths and `/webhooks/payments|payout-accounts`. Answers `/internal/v1/car-availability` (catalog)
  and `/internal/v1/payout-readiness` (accounts) and `/internal/v1/trips-under-way/{listingId}` (catalog, car removal v1). Publishes the booking, payment, inspection, claim and balance topics;
  reads listings, accounts, contacts and media images.
- **Service-to-service queries (D13, first in step 7):** the owner answers on `/internal/v1/**` (Listing:
  `InternalListedCarsController`, `GET /internal/v1/listed-cars/{listingId}`, through `listing.ListedCars`; Booking:
  `InternalCarAvailabilityController`, `POST /internal/v1/car-availability`, step 9; Balances:
  `InternalPayoutReadinessController`, `GET /internal/v1/payout-readiness/{hostId}`, step 10). The
  platform's `internalCallsFilterChain` accepts there only tokens of the Keycloak realm `services` with the audience
  `carsharing-internal` (user tokens get 401; a services token gets 401 on `/api/**`); the gateway never routes
  `/internal/**`. Each caller has its own confidential client in that realm (`carsharing-support`, `carsharing-catalog`, `carsharing-accounts`;
  `scripts/keycloak-services-realm.sh`, `deploy/compose/keycloak/realms/services-realm.json`). The caller's adapter
  (`support.infrastructure.listing`: `ListedCarsClient` `@HttpExchange`, `ListingClientConfig` with the
  client-credentials `OAuth2ClientHttpRequestInterceptor`, `HttpCarDirectory`) wraps the call in a Resilience4j retry
  (one more try) and circuit breaker `listing` (`/actuator/circuitbreakers`), timeouts 500 ms; when the owner does not
  answer the use case fails with 503 (`ServiceUnavailableException`), never with stale or guessed data. Data a case
  already holds (`CaseListing`, `CaseTrip`) never needs the owner.

## 32. Commits, releases and images (CI/CD, step 12 v7)

As built: `docs/architecture/migration-step-12-kubernetes-v7-ci-cd-release-please-and-ghcr.md`.

- **Every commit message is a Conventional Commit** (`commitlint.config.mjs`, checked by `.github/workflows/ci.yml`):
  `<type>(<scope>): <subject>`. The type decides the version: `feat` minor, `fix` / `perf` patch, `feat!:` or a
  `BREAKING CHANGE:` footer major; `docs`, `chore`, `refactor`, `build`, `ci`, `style`, `test` release nothing. Use the
  component as the scope when one is touched (`trips`, `catalog`, `gateway`, `shared-lib`, `contracts`, ...), for
  example `feat(trips): extra km charges`, `fix(shared-lib): audit user on system jobs`, `docs: step 12 v7`. Local
  merge commits stay `Merge: <what>` (ignored by commitlint). A design doc or CONVENTIONS.md change is `docs`.
- **Components** (`release-please-config.json`, `.release-please-manifest.json`): `gateway`, each `services/<name>`,
  `shared-lib`, `contracts`; each has `version.txt` and `CHANGELOG.md`, maintained by release-please only (never edit
  them by hand). A commit belongs to every component whose folder it touches. Maven versions stay
  `0.0.1-SNAPSHOT`: the version is the tag and the image tag, not the pom's.
- **Releases:** pushes to `main` make release-please update one Release PR ("chore: release main"); merging it on
  GitHub tags the changed components (`trips-v1.5.0`), and `.github/workflows/release.yml` builds only their images
  with Jib (`ghcr.io/markok3/carsharing-<name>:<version>` and `:<version>-<short sha>`), rebuilds every deployable that
  depends on a released `shared-lib` or `contracts` (`.github/scripts/plan-images.sh`), and commits the
  `<version>-<short sha>` tags to the GitOps repository (`environments/local/images.yaml`, `bump-gitops.sh`, secret
  `GITOPS_DEPLOY_KEY`). Argo CD deploys them. The Release workflow's "Run workflow" builds chosen deployables at their
  current version (first images; a change to the parent pom, which no component owns).
- **A new deployable** gets a package in `release-please-config.json` and `.release-please-manifest.json`, a
  `version.txt`, an entry in `DEPLOYABLES` of `plan-images.sh`, a chart in the GitOps repository with
  `image.repository: ghcr.io/markok3/carsharing-<name>`, and an Argo CD Application.
