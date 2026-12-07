# Car Sharing Platform: Project Rules

A peer-to-peer car sharing application. Hosts list their cars, renters book them.
This file is the source of truth for how code in this project is structured. Follow it for every change.

## 1. Tech stack

| Concern | Choice |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.2.x |
| Modularity | Spring Modulith 2.2.x (via `spring-modulith-bom`) |
| Build | Maven, a single project with the Maven wrapper (`./mvnw`) |
| Database | PostgreSQL 18, run in Docker (`docker-compose/`) |
| Migrations | Flyway |
| Persistence | Spring Data JPA (Hibernate 7), `ddl-auto: validate` (schema comes only from Flyway) |
| Auditing | Spring Data auditing (who/when) + Hibernate Envers (full change history) |
| Mapping | MapStruct 1.6.x |
| Boilerplate | Lombok (`lombok-mapstruct-binding` keeps it working with MapStruct; processor order in `pom.xml`: Lombok, binding, MapStruct) |
| Security | Spring Security OAuth2 resource server; Keycloak 26.8 in Docker (realms `renters`, `hosts`, `staff`) |
| Object storage | Amazon S3 through the AWS SDK for Java v2 (`software.amazon.awssdk:s3`, BOM); locally S3Mock in Docker |
| Image processing | Thumbnailator (resize, EXIF orientation), TwelveMonkeys `imageio-jpeg`, `webp-imageio` (libwebp, WebP read/write) |
| API docs | springdoc-openapi (Swagger UI at `/swagger-ui.html`, "Authorize" with a bearer token) |
| Tests | **None.** This project does not have tests; do not add test code or test dependencies. |

## 2. Architecture

- **Modular monolith first.** One Spring Boot application built with Spring Modulith. Each bounded context is an application module. Modules stay independent enough to be extracted into separate microservices later.
- **Modules:** `renters`, `hosts`, `listing`, `booking`, `inspections`, `payments`, `balances`, `favourites`, `messaging`, `notifications`, `media`, `vehiclecatalog`, plus the `shared` kernel.
- **Renter and host are separate accounts in separate bounded contexts**, like a delivery app's customer and courier apps. `renters` owns `RenterAccount` (with its `DriverLicense`); `hosts` owns `HostAccount` (hosts are independent contractors: `PayoutAccount`, accepted `ContractorAgreement`, ONBOARDING → ACTIVE). Each has its own Keycloak realm (login), ID (`RenterId`, `HostId` = the Keycloak `sub`), repository, service, endpoints (`/renters/me`, `/hosts/me`), schema and events. A renter account never becomes a host account or the other way around; one person who does both has two accounts. Only renters can book; only hosts can list. Never reintroduce a shared "member" or "user" type that mixes the two.
- **Domain-Driven Design.** Bounded contexts (= modules), aggregates, entities, value objects, domain services, domain events, and a ubiquitous language per module.
- **Layered architecture inside each module** (section 4).
- **Each context names its own view of an account.** Renters owns `RenterAccount`, Hosts owns `HostAccount`; Listing keeps a local `Host` (may this host list?); Booking keeps a local `Renter` (may this renter book, until when?). Local copies are filled only from the owning module's events.
- **Modules talk through events; queries may be synchronous.** Every state change that another module cares about travels as a published event: a module reacts to another module's events and keeps its own local copy of what it needs to make its own decisions (for example Booking's `CarCalendar` holds the listing's host and daily price). Never change another module's state by calling it.
- **Synchronous queries are allowed, through a port the caller owns, one hop only.** When a module needs a live answer that another module owns (which cars are free on these dates, how to reach an account), it may ask synchronously, also while serving a request:
  - the caller defines the port, or the owner publishes a read-only open host service, in a **module root package** (`listing.ListingAvailability`, `renters.RenterContacts`, `hosts.HostContacts`); the caller reaches it through one class of its own (an adapter or the injected port), so after a split only that class becomes a REST client;
  - queries only: a port never changes state;
  - **one hop, no chains:** a module that answers a query answers from its own data and never calls a third module to do so;
  - the port is required (plain constructor injection), never optional: a missing implementation fails at startup instead of silently ignoring part of a request.
- **No CQRS.** One model per module, used for both reads and writes. No separate read models, command/query buses, query handlers, or event-sourced projections. Searches use the same repositories as writes.

## 3. Module boundaries (Spring Modulith)

- Every direct sub-package of `com.carsharing` is a module. A module's **root package is its public API**; everything in its sub-packages (`api`, `application`, `domain`) is internal.
- Exposed to other modules, and nothing else:
  - `<module>.events`: event records other modules may listen to, marked `@NamedInterface("events")` in `package-info.java`.
  - Interfaces in the module root: query ports and open host services (`listing.ListingAvailability`, `listing.ListedCars`, `renters.RenterContacts`, `hosts.HostContacts`, `hosts.HostPhoneVerifier`). See section 2 for when a synchronous query is allowed.
- Each module declares its allowed dependencies in `package-info.java` with `@ApplicationModule(allowedDependencies = {...})`.
- **Dependency direction (no cycles):** `hosts` ← `listing` ← `booking`, and `renters` ← `booking`. `renters` and `hosts` never depend on each other or on anything but `shared`.
  - Listing listens to Hosts' events (`HostActivated` enrolls the host; `HostSuspended`, `HostClosed` stop listing; `HostPublicProfileChanged` fills `HostProfile`, section 20) and ignores renters.
  - Booking listens to Renters' events (`DriverLicenseVerified`, `RenterSuspended`, `RenterClosed`), to Hosts' `HostPublicProfileChanged` only (its `TripHost` copy, section 20) and to Listing (`CarListed`, `ListingPriceChanged`, `ListingBookingTermsChanged`, `ListingSummaryChanged`, `ListingPaused`, `ListingDelisted`), and ignores hosts.
  - Booking listens to its own events: `BookingEventsListener` releases a cancelled booking's dates (`BookingCancelled`), `BookingRequestsListener` declines overlapping open requests (`BookingConfirmed`, `DatesBlocked`), and `BookingRequestExpiryJob` (`@Scheduled`, `shared.infrastructure.config.SchedulingConfig`) expires unanswered ones.
  - Notifications listens to Renters (`RenterRegistered`, `DriverLicenseVerified`, `LicenseCheckNeedsRetry`, `RenterSuspended`), Hosts (`HostRegistered`, `HostActivated`, `HostSuspended`) and Booking (`BookingRequested`, `BookingConfirmed`, `BookingDeclined`, `BookingRequestExpired`, `TripStarted`, `BookingCancelled`, `BookingCompleted`), and looks up how to reach an account through the open host services `renters.RenterContacts` and `hosts.HostContacts` (a synchronous query, section 2). Nothing depends on Notifications.
  - Trip inspections (`inspections`) depends on Booking's root (`booking.Trips`, `booking.TripInspections`), `media :: events` and `shared`; Booking never depends on it. Booking asks its own port `booking.TripInspections` (implemented in `inspections`) before a trip starts or ends; Inspections asks Booking's open host service `booking.Trips` when the renter opens an inspection (section 17).
  - Favourites (`favourites`) depends on Listing's root (`listing.ListedCars`), `listing :: events` and `shared`; nothing depends on it. It keeps its own copy of listed cars from Listing's events and asks `listing.ListedCars` only the first time a renter saves a car it has no copy of (section 18).
  - Messaging (`messaging`) listens to Booking's events (`BookingRequested`, `BookingConfirmed`, `BookingDeclined`, `BookingRequestExpired`, `BookingCancelled`, `TripStarted`, `BookingCompleted`) and asks `renters.RenterContacts` / `hosts.HostContacts` for display names through its own port `IParticipantDirectory` (section 19); hosts' photos come from `HostPublicProfileChanged` (section 20). Nothing depends on it.
  - Media depends only on `shared` and knows no other module. Modules that use images keep only image ids and may listen to `media :: events` (`ImageProcessed`, `ImageRejected`).
  - Hosts and Listing listen to `media :: events` (`ImageProcessed`, `ImageRejected`) and keep local copies of their hosts' processed public images (`hosts.uploaded_images`, `listing.host_images`).
  - Hosts confirms phone numbers through its own port `hosts.HostPhoneVerifier`, implemented in Notifications (`notifications.infrastructure.verification.HostPhoneVerifierAdapter`, on top of `IPhoneVerification`), so Hosts never depends on Notifications (that would be a cycle).
  - Notifications also listens to Booking's `PickUpReminderIssued` and `ReturnReminderIssued` (issued by Booking's `TripReminderJob`, section 13).
  - `vehiclecatalog` depends only on `shared`, has no tables and no events; only the frontend calls it.
  - Listing never depends on Booking. When Listing needs something Booking owns (date availability for search), Listing defines a query port in its root package and Booking implements it (dependency inversion). `ListingServiceImpl` injects `ListingAvailability` as a required dependency; Booking answers from its own calendars only.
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

- **Who may log in where:** three Keycloak realms, three user bases. `renters` (self sign-up), `hosts` (self sign-up), `staff` (no sign-up, accounts created by an admin). Each realm has the client `carsharing-web` (the Next.js app, code flow + PKCE) and `carsharing-dev-cli` (password grant, local scripts only). Realm files: `docker-compose/keycloak/realms/*.json`, imported on the first start.
- **Roles:** each realm gives every user one realm role as its default role: `RENTER`, `HOST` or `STAFF`. `SecurityConfig` trusts exactly the three issuers (explicit allow-list, `JwtIssuerAuthenticationManagerResolver`), checks signature, expiry, issuer and audience `carsharing-api`. `RealmJwtAuthenticationConverter` grants `ROLE_<role>` only when the token carries its own realm's role (`realm_access.roles`), so a role and an issuer that don't match grant nothing.
- **Identity is (issuer, sub), never the email.** The issuer fixes the kind (`AccountKind`), the `sub` is the account id inside it. Emails are not unique across kinds.
- **What goes where:**
  | Question | Where |
  |---|---|
  | Is the token valid, and may this kind of account call this endpoint at all? | `SecurityConfig` URL rules (`/api/v1/renters/**` RENTER, `/api/v1/hosts/**` and listing writes HOST, `/api/v1/admin/**` STAFF, `POST /bookings` RENTER, ...) |
  | Who is calling? | `@CurrentAccount` / `CurrentUser` |
  | Is this the caller's own resource? | the application service now (pure ownership), or the aggregate when ownership is a business rule (`Listing.ensureOwnedBy`) |
  | Does the business allow it (verified license, active host, no overlap)? | the aggregate (`renter.ensureCanRent`, `host.ensureCanList`) |
- **Account linking:** the first login calls `PUT /api/v1/renters/me` or `PUT /api/v1/hosts/me`, which opens the account with id = `sub` (idempotent; later calls copy name and email from the token).
- **Name, email and password are changed through our API, not Keycloak's screens** (`docs/accounts/account-settings-v1-in-app-identity-changes.md`). Keycloak stays the login store; the account modules change it through the shared port `shared.security.ILoginAccounts` (adapter `shared.infrastructure.security.keycloak.KeycloakLoginAccounts`: Admin REST API with the confidential client `carsharing-api-admin` per realm, client-credentials token cached; config `app.security.keycloak.*`). Set the client up with `scripts/keycloak-admin-clients.sh` (idempotent; the realm files only apply on a first import).
  - Each module keeps the rule in its aggregate (`changeName`, `requestEmailChange`, `confirmEmailChange`, `cancelEmailChange`, `passwordChanged`), changes Keycloak after the aggregate accepted the change and saves last, so a Keycloak failure (503, `LoginAccountsUnavailableException`) leaves the account unchanged.
  - Email changes wait for a link: `PendingEmailChange` (new email, SHA-256 of a random 32-byte token, 24 h) on the account; the raw token only travels in `…EmailChangeRequested` to Notifications. Confirming changes the email, username and `emailVerified` in Keycloak (409 there becomes a `newEmail` field error).
  - Sensitive changes need the current password, checked by `ICurrentPasswordCheck` (password grant through the realm's password-only direct grant flow, the session is logged out at once; 5 wrong passwords in 15 minutes per account → 429 with `Retry-After`, in memory). A password change signs out every other session of the account (the token's `sid` is kept).
- **Refresh tokens** are rotated and single-use (`revokeRefreshToken`, max reuse 0). The frontend refreshes them; the API only ever sees access tokens (5 minutes).

## 5. Project layout

```
peer-2-peer-car-sharing/
├── CONVENTIONS.md, README.md, pom.xml, mvnw
├── docker-compose/                           PostgreSQL and Keycloak for local development (keycloak/realms: realm imports)
└── src/main
    ├── java/com/carsharing
    │   ├── CarSharingApplication.java
    │   ├── shared                            open shared kernel
    │   │   ├── domain                        BaseEntity, BaseAggregateRoot, DomainEvent, Money, DateRange, exceptions, Guard
    │   │   ├── api                           GlobalExceptionHandler, ErrorResponse
    │   │   ├── audit                         AuditAwareImpl (who performs the action), Envers AuditRevision + listener
    │   │   ├── security                      AccountKind, AuthenticatedUser, @CurrentAccount, CurrentUser
    │   │   └── infrastructure/{config,security}  SharedMappingConfig, WebConfig, OpenApiConfig; SecurityConfig, converter, properties
    │   ├── renters | hosts | listing | booking | inspections | payments | balances | favourites | messaging | notifications | media | vehiclecatalog
    │   │   ├── package-info.java             @ApplicationModule(allowedDependencies = ...)
    │   │   ├── events                        @NamedInterface("events"): published event records
    │   │   ├── api/controller
    │   │   ├── application/{service (I...Service), service/impl (...ServiceImpl), dto, mapper, listener}
    │   │   ├── domain/{model,repository,exception}
    │   │   └── infrastructure                technical adapters of the module (storage, providers, repository fragments)
    └── resources
        ├── application.yml
        └── db/migration/{shared,renters,hosts,listing,booking,inspections,payments,balances,favourites,messaging,media}
```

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

  Everything else that touches a second aggregate does it from an event, in its own transaction: cancelling changes only the `Booking`, and Booking's own listener `BookingEventsListener` releases the reservation on the `CarCalendar` when it hears `BookingCancelled` (until then the dates stay blocked, the safe side). Accepting a request or blocking days declines the overlapping open requests one by one, each in its own transaction (`BookingRequestsListener` → `IBookingRequestService`, `REQUIRES_NEW`); the expiry job does the same per request.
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

- One PostgreSQL container with two databases, `carsharing` (the app) and `keycloak`, plus the Keycloak container (port 8180, under `/auth`; the browser reaches it as http://localhost:3000/auth through the frontend, which is also the tokens' issuer), for local development: `docker compose -f docker-compose/docker-compose.yml up -d`. Keycloak loads the login theme jar built in the frontend repo (`keycloak-theme/`), see README.
- **One schema per module** (`renters`, `hosts`, `listing`, `booking`, `inspections`, `payments`, `balances`, `favourites`, `messaging`, `media`) plus `audit`, which holds only `audit.revisions` (when and who of each Envers revision); each module's `_aud` history tables live in its own schema. Notifications is stateless and has no schema.
- S3Mock (`adobe/s3mock`, port 9090, bucket `carsharing-media` created on start) stands in for Amazon S3 locally; only `app.media.*` differs between S3Mock and AWS. A module's entities map only to its own schema (`@Table(schema = "...")`). No joins, views or foreign keys across module schemas.
- Flyway migrations live in `src/main/resources/db/migration/<module>/`. Version numbers are global (`V5__...`, `V6__...`), whatever the folder. Never edit an applied migration; add a new one.
- Credentials come from environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`) with local defaults in `application.yml` and `docker-compose/.env.example`.

## 13. Notifications

- **Stateless.** `notifications` has no tables and keeps no copy of anyone's data. Events carry ids (role-specific: `renterId`, `hostId`); when Notifications sends, it asks the owner of the account for the contact details by id.
- **Looking up recipients (Vernon, IDDD ch. 13):** Renters and Hosts publish an open host service in their root package, `RenterContacts.contactOf(renterId)` / `HostContacts.contactOf(hostId)` returning plain records (`RenterContact`, `HostContact`). Notifications reaches them only through its own port `application.port.IRecipientDirectory`, implemented by the anticorruption layer `infrastructure.directory.AccountModulesRecipientDirectory`, which translates them into its own `Recipient` value object. When the modules are split, that adapter becomes a REST client and nothing else changes.
- **Flow:** event listener (`application.listener`) → `INotificationService.notify(kind, accountId, template, model)` → `IRecipientDirectory` → `IEmailSender` (renders `EmailTemplate` from `resources/notifications/email/*.txt`) → `application.provider.IEmailProvider` (`log` default, `smtp`, `sendgrid`; implementations in `infrastructure.provider`, chosen by `app.notifications.email.provider`).
- **Text messages (SMS)** (`docs/notifications/notifications-v1-sms-twilio.md`): `BookingTextMessagesListener` → `INotificationService.text(kind, accountId, SmsTemplate, model)` → `IRecipientDirectory` → `ISmsTemplateRenderer` (`application.enums.SmsTemplate`, `resources/notifications/sms/*.txt`, plain ASCII, short) → `application.provider.ISmsProvider` (`log` default in `infrastructure.provider`, `twilio` in `infrastructure.twilio`; `app.notifications.sms.provider`). Only to a verified mobile number whose owner kept trip texts on (`Recipient.numberForTripTexts()`). Today only hosts have numbers (`HostAccount.phoneNumber`, `HostAccount.smsPreferences`, `PUT /hosts/me/sms-preferences`; `HostContact.mobileNumber`, `tripUpdateTexts`); renters get emails only. Texts: new request, instant booking, renter's cancellation, pick-up and return tomorrow.
- **Twilio** is reached only from `notifications.infrastructure.twilio` (plain REST with `RestClient`, no SDK): `TwilioSmsProvider` (Messages API, sender `TWILIO_SMS_FROM` alphanumeric ID or `TWILIO_MESSAGING_SERVICE_SID`) and `TwilioVerifyPhoneVerification` (Verify API). Secrets `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_VERIFY_SERVICE_SID` only from the environment (locally `.env.local`); the adapters refuse to start without them. Only 400 answers are permanent (number or message refused); 401/403, 429, 5xx and network errors are transient.
- **Trip reminders** are Booking's decision: `booking.application.job.TripReminderJob` (every 15 minutes, from `app.booking.trip-reminder-hour`, default 10, in `app.booking.zone`) calls `Booking.remindOfPickUp` / `remindOfReturn` per booking in its own transaction; each booking is reminded once (`pick_up_reminded_at`, `return_reminded_at`) and publishes `PickUpReminderIssued` / `ReturnReminderIssued`. Notifications texts the host and emails the renter.
- **One email per listener method** (for example `notifyRenter(BookingConfirmed)` and `notifyHost(BookingConfirmed)`), so each email is its own event publication: a temporary failure is rethrown and only that email is retried by the event publication registry; a permanent failure is logged and dropped. Emails are not deduplicated (no state), so a publication that is redelivered after its email went out sends it again.
- **Public API (root package):** `IEmailSender` + `EmailTemplate` (send a template to an address), `IPhoneVerification` (send / check a one-time code; `app.notifications.phone-verification.provider`: `fake` default, the code is logged and `PHONE_VERIFICATION_FIXED_CODE`, default `000000` locally, makes it fixed; `twilio` = Twilio Verify), `NotificationDeliveryException`. Keycloak is not involved in either. `HostPhoneVerifierAdapter` turns a refused number into a `phoneNumber` field error (422) and an unreachable provider into `shared.domain.ServiceUnavailableException` (503); too many attempts are `TooManyAttemptsException` (429).
- **Login changes** (all `ACCOUNT`): `EMAIL_CHANGE_VERIFY` (the link, to the new address), `EMAIL_CHANGE_REQUESTED_NOTICE` and `EMAIL_CHANGED_NOTICE` (to the old address), `PASSWORD_CHANGED`. Emails to an address other than the account's current one go through `INotificationService.notifyAt(kind, accountId, address, template, model)`.
- Enums of the module live in `domain/enums` (`RecipientKind`) and `application/enums` (`SmsTemplate`).
- **Email preferences** (Settings → Notifications) are account data, kept by their owners: `RenterAccount.emailPreferences` and `HostAccount.emailPreferences` (`EmailPreferences`: `tripUpdates` on by default, `tipsAndOffers` off by default; `PUT /renters/me/email-preferences`, `PUT /hosts/me/email-preferences`). `RenterContact`/`HostContact` carry them, so Notifications stays stateless: each `EmailTemplate` has an `EmailCategory` (`ACCOUNT` always sent, `TRIP_UPDATES`, `TIPS_AND_OFFERS`) and `Recipient.wants(category)` decides before sending.

## 14. Media (images)

Design and reasons: `docs/media/media-module-v1-presigned-s3-webp.md`, then `docs/media/media-module-v2-permanent-public-urls.md` (keep later iterations as new `-v3-...` files).

- **Generic subdomain.** `media` stores images and knows nothing about cars, listings, renters or hosts; it depends only on `shared`. Other modules keep image ids (`UUID`), never files or foreign keys. From `media.events.ImageProcessed` (published after every processing, upsert by `imageId`, ignore a lower `specVersion`) they may store the permanent URLs of **public** images in their own entities, and keep `imageId` + `uploaderId` to check that a caller attaches only their own images. Private images (`url = null`) are stored by id only and read through Media.
- **Own table** `media.images` (aggregate `Image`): uploader (kind + id), access (`PUBLIC`/`PRIVATE`), status `AWAITING_UPLOAD → UPLOADED → READY | REJECTED`, declared and detected format, master size, keys, variants (JSONB), `spec_version`. Image bytes never go into the database.
- **Upload:** `POST /api/v1/media/images` announces 1..20 files (all-or-nothing) and returns one presigned PUT ticket per file; the browser uploads straight to S3; `POST /images/{id}/completion` checks the stored size and registers `ImageUploaded`. Creating several new `Image`s in one transaction is a documented exception to "one aggregate per transaction" (new, independent aggregates).
- **Processing** is asynchronous (`ImageProcessingListener` on Media's internal events in `domain.event`): sniff the format from the content, refuse > 50 MP before decoding, apply EXIF orientation, strip all metadata by re-encoding, write a WebP master and the variants of `VariantSpec.CURRENT` (thumbnail 320, small 640, medium 1280, large 1920; never enlarged). Bad files are `REJECTED` (permanent); storage errors are thrown so the event publication is retried.
- **Keys are deterministic:** `uploads/<id>` (raw, expired after a day), `masters/<id>.webp`, `public/<id>/v<spec>/<variant>.webp`, `private/<id>/v<spec>/<variant>.webp` (variants immutable, cached forever). To resize existing images, bump `VariantSpec.CURRENT` and call `POST /api/v1/admin/media/reprocessing` (STAFF).
- **Ports:** `application.port.IObjectStorage` (adapter `infrastructure.storage.S3ObjectStorage`, AWS SDK v2) and `application.port.IImageProcessor` (adapter `infrastructure.processing.ImageIoImageProcessor`). Configuration `app.media.*` (`MediaProperties`); static keys only locally, the IAM role in AWS.
- **Reads:** the bucket is private. Public variants have permanent URLs: `app.media.public-base-url` (CloudFront serving only `public/*` in production, S3Mock locally) + key, built by the domain interface `PublicImageUrls`. Private images get presigned GET URLs (1 hour) and only for their uploader and staff (`Image.isViewableBy`); never store those.

## 15. Listing a car step by step

Design and reasons: `docs/listing/listing-wizard-v1-step-by-step.md` (keep later iterations as new `-v2-...` files).

- **Booking happy flow (plan v5, `docs/booking/booking-happy-flow-v5-implementation-plan-no-host-licence.md`).** The host picks per car how renters book (`BookingMode.INSTANT` or `REQUEST`, Listing's availability step; Booking keeps a copy in `CarCalendar.terms`). Instant: `CONFIRMED` at once. Request: `REQUESTED`, holds no dates, the host accepts or declines before `responseDeadline` (24 h, `app.booking.request-response-window`, but at the latest when the pick-up day starts in `app.booking.zone`), otherwise `EXPIRED`; accepting or blocking days declines overlapping requests (`DATES_TAKEN`). The renter starts the trip (`IN_PROGRESS`, from the pick-up day) and ends it (`COMPLETED`, from the return day). Hosts block days in `CarCalendar` (`CalendarBlock`, soft-removed on unblock); blocked and reserved days come back merged from the public `GET /car-calendars/{id}/unavailable-periods`. Dates are `[startDate, endDate)`: `endDate` is the return day. Each booking copies the car (`CarSummary`), the daily price and the renter's first name when placed. No quote endpoint: the frontend prices trips as daily price × days.
- **Host cancels a booking (happy path, no fees).** Days with a confirmed trip can't be blocked (`CarCalendar.block` throws); the host calendar shows the trips in the way and links to them, and the host cancels the trip from its page. `Booking.cancel(actor, reason, message, now, today)` keeps `cancelledBy` (`CancellingParty`), `cancelledAt`, `cancelReason` (`CancellationReason`, required from the host) and `cancelMessage`; `BookingCancelled` frees the dates and emails the renter `BOOKING_CANCELLED_BY_HOST_RENTER`. `HostCalendarResponse.blocks` are the window's active blocks only (mapped explicitly, never from `CarCalendar.blocks`, which keeps unblocked ones).
- **Driver's licenses are checked automatically, never by staff.** `RenterAccount` keeps the latest `LicenseCheck` (STARTED → IN_REVIEW → APPROVED or RETRY_NEEDED) and only becomes verified in `licenseCheckDecided` (approved, a driver's license, not expired). The provider is behind the port `renters.application.port.ILicenseVerificationProvider`: `FakeLicenseVerificationProvider` + `FakeLicenseProviderController` for local development (`app.renters.license-verification.provider=fake`, a page with Approve / Ask to retry), `VeriffLicenseVerificationProvider` for real (session via Veriff's API, decision webhook `POST /api/v1/webhooks/license-checks` checked with the HMAC signature). Renters never type their license. Local shortcut: `app.renters.license-verification.auto-verify` (env `LICENSE_AUTO_VERIFY`, default true in `application.yml`) approves every renter's license on first login and on "Verify your license" (`LicenseAutoVerification`, through the same aggregate methods); keep it false in production.
- **Same-day booking (testing).** `app.booking.same-day-booking` (env `SAME_DAY_BOOKING`, default true in `application.yml`, false in `BookingProperties`) makes `CarCalendar.ensureBookable`/`reserve` ignore the host's notice, so trips can start today; a same-day request's deadline is the end of the pick-up day. Keep it false in production; the frontend mirrors it with `NEXT_PUBLIC_SAME_DAY_BOOKING`.
- **Turo's steps, split by owner.** Car steps belong to the `Listing` aggregate (car, goals, monthly trips, availability and price, vehicle details, photos, safety standards, submit). Host steps belong to `HostAccount` and are done once per host (profile photo, mobile number, payout account, agreement). Hosts don't drive the car, so they have no driver's license (dropped in `docs/booking/booking-happy-flow-v5-implementation-plan-no-host-licence.md`). Never copy host data onto a listing.
- **Lifecycle** (`listing.domain.enums.ListingStatus`): `IN_PROGRESS` → `ACTIVE`, or `SUBMITTED` until Listing has seen `HostActivated`; `ACTIVE` ⇄ `PAUSED` (`ListingPaused` closes Booking's calendar, `CarListed` reopens it); `DELISTED` can be relisted. Each step method records itself in `completedSteps`; `nextStep()` is where the wizard resumes; `publish` checks `ListingStep.REQUIRED_FOR_PUBLICATION`.
- **Rules stay in the aggregates and value objects:** car at most 20 years old, clean title, under 200,000 km (`Listing.describeCar`); only active listings are public (`Listing.ensurePubliclyVisible`); search radius above 0 and at most 200 km, bounding box and distance (`listing.domain.model.SearchArea`); 1–20 own, processed photos (`arrangePhotos`); activation needs `missingForActivation()` empty.
- **Images in the entity:** `Listing.photos` (JSONB list of `CarPhoto`: image id, spec version, four permanent URLs) and `HostAccount.profilePhoto`, filled from Media's `ImageProcessed`. Store URLs of public images only.
- **One path to change a listing.** A listing changes only through the step methods. `POST /listings` (`Listing.draft`) still creates a listing in one go for API clients and `scripts/seed-demo.sh`; its `photoIds` are Media images with the same rules as `arrangePhotos` (one photo model: `Listing.photos`, `CarPhoto`; the old column `photo_urls` stays in the table but is no longer mapped); there is no one-go revision (`PUT /listings/{id}` and `Listing.updateCarDetails`/`updateFeatures`/`updateRentalTerms`/`relocate`/`replacePhotos` were removed).
- **Vehicle catalog:** `vehiclecatalog` (generic subdomain) serves model years (current − 20 … current + 1), makes, models and VIN decoding. Port `IVehicleDataSource` (adapter `VpicVehicleDataSource`, NHTSA vPIC, cached) plus `ICuratedCatalog` (`CsvCuratedCatalog`: `resources/vehiclecatalog/{makes,models,wmi}.csv` for EU models and makes). Hosts may always override what it suggests.
- **Phone codes:** a host's mobile number is always confirmed with a code (`HostAccount.confirmPhoneNumber`; the old `app.hosts.phone-verification-required` switch is gone). Locally the `fake` provider logs it and `app.notifications.phone-verification.fixed-code` (`PHONE_VERIFICATION_FIXED_CODE`, default `000000` in `application.yml`) makes every code fixed; production uses `twilio` (section 13).

## 16. Payments

Plans: `docs/payments/payments-v1-plan.md`, `payments-v2-plan-host-balances.md`, then `payments-v3-plan-stripe-checked.md` (the one being built; keep later iterations as new `-v4-...` files). Built in slices (v3 section 9); slices 1 (saved cards), 2 (trip payments), 3 (refunds) and 4 (host balances, see section 16a) are done.

- **Own bounded context `payments`**, the renter's side of money: `PaymentProfile` (one per renter, id = renter id, `payments.payment_profiles`) with its `SavedCard` entities (`payments.saved_cards`), and `TripPayment` (`payments.trip_payments`, one per hold on a renter's card). What the platform owes hosts goes into a separate context, `balances` (v3 section 4), which learns everything from Payments' events. Payments depends on `shared`, `booking` (the open host service `booking.TripQuotes`, through its own port `application.port.ITripQuotes` and the anticorruption adapter `infrastructure.booking.BookingTripQuotes`) and `booking :: events`. Booking never depends on Payments: it owns the port `booking.PaymentAuthorizations`, implemented by `payments.infrastructure.booking.PaymentAuthorizationsForBooking`.
- **The provider is hidden** behind `application.port.IPaymentGateway` (in-house words: payer, card setup, hold, charge, refund). Adapters: `infrastructure.gateway.fake.FakePaymentGateway` (default, no network, no money) and `infrastructure.gateway.stripe.StripePaymentGateway` (`app.payments.gateway=stripe`); only `infrastructure.gateway.stripe` imports `com.stripe.*`. Provider objects are stored as opaque `GatewayReference`s; no provider id, name or type in the API, events, DTOs or other modules.
- **Rules in the aggregate:** at most 5 card setups per renter per hour (card testing), at most 10 saved cards, the same card (provider fingerprint) is saved once (a retry returns the saved card), the first card is the default, removing the default promotes the newest other card, a card paying for an unsettled trip can't be removed, a renter only pays with their own non-expired cards (`cardToPayWith`). Cards are never deleted (`removedAt`); a removed card is forgotten at the provider by Payments' own listener (`PaymentMethodRemoved`).
- **Saving a card:** `POST /api/v1/payments/me/card-setups` (opens the payer once, counts the setup, returns `{setupId, clientToken}` with `Cache-Control: no-store`), the browser confirms it in the provider's fields (3-D Secure in the provider's modal), `POST /payments/me/payment-methods {setupId}` re-reads the setup from the provider (must have succeeded and belong to this payer). Also `GET /payments/me/payment-methods`, `PUT /payments/me/default-payment-method`, `POST /payments/me/payment-methods/{id}/removal`, and the public `GET /api/v1/payments/config` (`fake` or `stripe`, no keys).
- **Trip payments (slice 2):** `POST /payments/me/trip-authorizations {listingId, startDate, endDate, paymentMethodId}` asks Booking for the quote (price, host, whether this renter may book now; the browser never sends an amount), counts toward 10 trip payments per renter per hour (`PaymentProfile.startTripPayment`), stores the `TripPayment` as `AUTHORIZING`, then asks the provider for a hold (Stripe: PaymentIntent, `capture_method=manual`, confirmed at once with the saved card, `use_stripe_sdk`) outside any transaction, then stores the answer: `AUTHORIZED`, `ACTION_REQUIRED` (the response carries `clientToken` for `stripe.handleNextAction`, then `POST /trip-authorizations/{id}/confirmation` re-reads the hold) or `FAILED` (the bank's reason). `Amount` is Payments' own money value (minor units + currency), only in the settlement currency (EUR). `POST /api/v1/bookings` needs `paymentAuthorizationId`: Booking asks `PaymentAuthorizations` and `PaymentHold.ensureGuarantees` checks it is the renter's, usable (authorized, chargeable, at most `TripPayment.BOOKING_WINDOW` = 20 minutes old), for exactly this car and these dates, covers the price and is not used by another booking (`booking.bookings.payment_authorization_id` is also unique). `app.booking.payment-required` (default true) can switch this off locally. Booking's events carry `paymentAuthorizationId` and Payments' `BookingPaymentsListener` acts on them: `BookingRequested` links, `BookingConfirmed` links and charges (`capture`), `BookingDeclined`/`BookingRequestExpired` release (`release`), `BookingCancelled` releases or, once charged, refunds (`bookingCancelled`). `UnlinkedHoldsJob` (every 5 minutes) releases holds no booking used after 30 minutes and finishes authorizations a crash interrupted (same idempotency key). Webhook events about holds re-read the hold from the provider (`refreshFromProvider`); the aggregate only moves forward, and a lost optimistic-lock race with a webhook is retried. `GET /payments/me/trip-payments` lists payments that a booking used. Events: `TripPaymentAuthorized`, `TripPaymentCaptured` (for Balances), `TripPaymentVoided`, `TripPaymentFailed`. A card holding money for an open trip payment can't be removed.
- **Refunds (slice 3):** `TripPayment` owns its `Refund` entities (`payments.refunds`) and `refundedMinor`; status `CAPTURED → PARTLY_REFUNDED → REFUNDED`. `RefundPolicy` (versioned value object; each payment keeps `refundPolicyVersion`): the host cancels → everything back; the renter cancels at least 24 hours before the pick-up day starts (`app.payments.zone`, same as Booking's) or within 1 hour of being charged → everything back; later → all but the first day's price. `refundCancellation` asks for it once per payment (unique index too) and never more than charged minus refunded; the refund is stored `PENDING`, sent to the provider outside a transaction with its id as idempotency key, and its answer stored (`refundSucceeded` publishes `TripPaymentRefunded` for Balances, `refundFailed` publishes `TripPaymentRefundFailed` for staff). Refund webhooks re-read the refund; `PendingRefundsJob` (every 10 minutes) resends interrupted refunds and re-reads pending ones. `GET /payments/me/bookings/{bookingId}/cancellation-refund` tells the renter what cancelling now would pay back.
- **Security:** no card data beyond brand, last 4, expiry, fingerprint and the typed name; secrets only from the environment (`STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`; locally `.env.local`, read through `spring.config.import` and ignored by Git); the Stripe adapter refuses to start without them and refuses live keys unless `app.payments.live-mode=true`; every Stripe POST has an idempotency key made from our ids; logs carry ids only. Webhooks: `POST /api/v1/webhooks/payments` (public, signature checked on the raw body with Stripe's 5-minute tolerance, at most 256 KB, live events refused in test mode), every event id stored in `payments.processed_gateway_events` in the same transaction as its effect. Payments' own `api.advice.PaymentsErrorHandler` answers 503 (provider unreachable, nothing charged), 400 (bad webhook) and 429 with `Retry-After` (too many card setups or trip payments) before the shared handler.
- **Database:** one partial unique index keeps a card once per renter; the "one default card" rule is a deferred exclusion constraint (moving the default changes two rows in one transaction). Parallel branches add migrations (`spring.flyway.out-of-order: true`): check main's highest version before adding one (slice 2 uses V43 in booking and V44 in payments, slice 3 V45, slice 4 V46 in balances; payments and balances have V45–V49, messaging took V50, SMS uses V60 in hosts and V61 in booking, host profile photos use V70–V79).
- Stripe does not onboard businesses registered in North Macedonia; see v1 plan section 3 before going live. Test mode only for now.

## 16a. Balances (host earnings and the ledger)

Plan: `docs/payments/payments-v3-plan-stripe-checked.md`, section 4 (slice 4). Own bounded context `balances`, the host's side of money. Depends only on `shared`, `payments :: events` and `booking :: events`; nothing depends on it. Payments never asks it anything.

- **Ledger:** `JournalEntry` (`balances.journal_entries` + `balances.postings`) is the source of truth: double entry (debit +, credit −), at least two postings, none zero, one currency, summing to zero (checked by the aggregate and by a deferred database trigger), one entry per fact (`idempotencyKey`, unique: `trip-charged:<tripPayment>`, `trip-refunded:<refund>`, `earning-released:<earning>`). Accounts (`LedgerAccount`): `PROVIDER_CLEARING`, `PLATFORM_FEES`, `HOST_PENDING:<host>`, `HOST_AVAILABLE:<host>`. **Append-only:** the documented exception to soft delete; triggers refuse UPDATE, DELETE and TRUNCATE on both tables, a mistake is fixed by a new `ADJUSTMENT` entry, and it is not Envers-audited (it is its own history). Only `LedgerServiceImpl.record` adds entries.
- **`HostBalance`** (`balances.host_balances`, id = host + currency, audited): pending, available (negative = the host owes us after a refund of money already sent; the API shows it as `owed`), paid out, frozen. Changed only by `apply(JournalEntry)`, in the same transaction as the entry (documented exception to one aggregate per transaction), with the row locked (`findForUpdateById`); the first balance is opened in its own transaction.
- **`HostEarning`** (`balances.host_earnings`, one per charged trip, audited): gross, fee and net by the versioned `FeePolicy` copied onto it (V1 = 20 %, `fee = floor(gross × 2000 / 10000)`, rounding in the host's favour). `PENDING_TRIP → IN_DISPUTE_WINDOW` when the trip ends (`BookingCompleted`) or is cancelled (`BookingCancelled`: a late cancellation still pays the first day), released by `EarningReleaseJob` (`app.balances.release-check`, 15 minutes) `app.balances.release-after` (3 days) later: `AVAILABLE`. Refunds (`TripPaymentRefunded`) are split between fee and host like the fee (the last refund takes exactly what is left) and taken from pending, or from available once released; everything refunded is `REVERSED`. Events: `HostEarningRecorded`, `HostEarningAvailable`.
- **Listeners:** `PaymentsBalancesListener` (`TripPaymentCaptured` → earning + `TRIP_CHARGED`; `TripPaymentRefunded` → `TRIP_REFUNDED`, rethrows when the earning isn't there yet so the event is delivered again), `BookingBalancesListener`. Every step is idempotent.
- **API (HOST only):** `GET /api/v1/balances/me` (balance in `app.balances.currency`, zeros before the first trip) and `GET /api/v1/balances/me/earnings` (latest 100), both `Cache-Control: no-store`; the host is always the caller. Payouts (Stripe connected accounts, `PAYOUT_SENT`) come in slice 5.

## 17. Trip inspections (check-in and check-out)

Scenarios and reasons: `docs/inspections/trip-inspection-v1-scenarios.md`, then `docs/inspections/trip-inspection-v2-scenarios-eight-photos.md` (keep later iterations as new `-v3-...` files).

- **Own bounded context `inspections`.** Before the renter starts a trip (check-in, from the pick-up day) and before they end it (check-out, from the return day) they inspect the car: eight photos: four exterior sides, front seats, back seats, the trunk and the dashboard photo with the odometer (km) and fuel level (eighths, 0 to 8), and damage found (1 to 8 photos, optional note up to 500 characters) or none. Aggregate `TripInspection` (one per booking and stage, `inspections.trip_inspections`), steps in any order, redo allowed until `complete`; afterwards it never changes and publishes `TripInspectionCompleted`. At check-out the odometer cannot be lower than at check-in (`odometerAtPickUpKm`).
- **Who decides what.** `Trip` (a value object built from Booking's answer, not persisted) decides when the car may be inspected and that only the renter does it; `TripInspection` decides the steps; `Booking.startTrip`/`complete` refuse to start or end the trip until `booking.TripInspections` says the check-in (check-out) is completed. Trips started before inspections existed can still check out.
- **Talking to Booking (one hop each way, no module cycle).** Inspections reaches Booking only through `infrastructure.booking.BookingTripDirectory` (anticorruption layer over `booking.Trips`, behind its own port `application.port.ITripDirectory`); Booking reaches Inspections only through its own port `booking.TripInspections`, implemented by `inspections.application.service.impl.TripInspectionsImpl`.
- **Photos** are Media images the renter uploads as `PUBLIC` (unguessable permanent URLs, so the host can see them too); the API shows them only to the trip's renter and host. `inspections.renter_images` is the local copy of renters' processed public images from `ImageProcessed`, used to check that a renter attaches only their own images and to fill in URLs (`RenterImageServiceImpl`: same documented exception to one aggregate per transaction as Listing's host images).
- **API** (`TripInspectionController`): `GET /api/v1/trip-inspections/{bookingId}` (renter or host), `GET|PUT /{bookingId}/{stage}` (`check-in`/`check-out`; `PUT` opens or resumes), `PUT /{stage}/photos/{slot}` (`front`, `left`, `back`, `right`, `interior-front`, `interior-back`, `trunk`), `PUT /{stage}/dashboard`, `PUT /{stage}/damage`, `POST /{stage}/completion`. Writes are RENTER only (`SecurityConfig`).
- **Damage register** (`docs/inspections/damage-register-v1-plan.md`). Damage a renter reports is kept on the car: aggregate `CarDamage` (`inspections.car_damages`, status `ACTIVE` → `REPAIRED`, never deleted). In the damage step the renter ticks the car's known damage that is still there (`stillThereDamageIds`, checked against the car's active damage) and/or adds new damage (`NewDamage`: 1 to 8 photos, optional note; at most 8). When the inspection completes, Inspections' own `DamageRegisterListener` creates one `CarDamage` per new damage (same id, `REQUIRES_NEW` per damage, idempotent) and records `seenAgain` on ticked ones; it publishes `CarDamageReported`, and `CarDamage.markRepaired` (only the car's host) publishes `CarDamageRepaired`. `booking.TripSnapshot` carries `listingId`, so an inspection knows its car. API: `GET /api/v1/car-damages?listingId=` (public, known damage), `GET /car-damages/history?listingId=` and `POST /car-damages/{id}/repair` (HOST, own car).
- Not built: an interior video (Marko chose photos only; Media handles images only), damage claims, notifying the host.

## 18. Favourites (saved cars)

Design and reasons: `docs/favourites/favourites-v1-saved-cars.md` (keep later iterations as new `-v2-...` files).

- **Own bounded context `favourites`**, for renters only (hosts have no favourites). Like Turo's and Airbnb's heart: a renter saves a car from a card, a map popup or the car page and finds it again on `/favourites`.
- **Aggregates.** `Favourite` (one per renter and car, `favourites.favourites`, unique `(renter_id, listing_id)`): `save` / `saveAgain` / `remove`, all idempotent; removing is a state change (`REMOVED`, `removedAt`), saving again brings the same row back. Publishes `CarFavourited` and `CarUnfavourited` (no listener yet). `Car` (`favourites.cars`, id = the listing id) is Favourites' copy of a listed car as a card shows it (`CarDetails`: name, cover thumbnail, city; daily price; `CarStatus` `LISTED` / `PAUSED` / `DELISTED`) and decides `ensureCanBeSaved` (only a listed car can be saved; a saved one stays when it is paused or delisted and is shown as not available).
- **Local copy from Listing's events** (`application.listener.ListingEventsListener`, bean `favouritesListingEventsListener`): `CarListed` copies or relists, `ListingSummaryChanged` and `ListingPriceChanged` update a known copy, `ListingPaused` and `ListingDelisted` mark it. Cars listed before the module existed are copied on first save through the open host service `listing.ListedCars` (implemented by `listing.application.service.impl.ListedCarsImpl`), reached only through `infrastructure.listing.ListingCarDirectory` behind the port `application.port.ICarDirectory`.
- **API** (`FavouriteController`, RENTER only in `SecurityConfig`): `GET /api/v1/favourites` (saved cars with the copy, saved last first), `GET /listing-ids` (ids only, for the hearts), `PUT /{listingId}` (save), `DELETE /{listingId}` (remove, 204).

## 19. Messaging (renter and host chat)

Plan and scenarios: `docs/messaging/messaging-v1-plan.md` (keep later iterations as new `-v2-...` files).

- **Own bounded context `messaging`**, schema `messaging`. One `Conversation` per renter and host (unique pair), opened by Booking's `BookingRequested` or `BookingConfirmed` (`BookingNewsListener` → `IBookingNewsService`, idempotent by Booking's event id stored as the notice's `sourceEventId`). Every booking step posts a **system notice** (`SystemNotice`: one wording for the renter, one for the host, a neutral summary for the inbox) and updates the conversation's `trips` (JSONB `TripReference`, a local copy of the booking). Participant names ("Ana P.") are a local copy from `RenterContacts`/`HostContacts` through the port `application.port.IParticipantDirectory` (adapter `infrastructure.directory.AccountModulesParticipantDirectory`), refreshed with each booking.
- **Aggregates:** `Conversation` (both `Participant`s with their read marker, `lastSequence`, inbox preview, trips; `post`, `recordBookingNews`, `markRead` forward only and never past the last message, `unreadFor`, `ensureParticipant`) and `Message` (sequence 1, 2, 3... per conversation, text 1-2000 characters or a notice, `reactions` JSONB: one per participant, only `Reaction.ALLOWED`, none on notices). Actors are `Actor(role, accountId)`; staff are refused.
- **Events:** published `ConversationStarted`, `MessageSent` (`messaging.events`); internal `ConversationRead`, `MessageReactionChanged` (`domain.event`). `MessagingRealtimeListener` pushes all four after commit.
- **Real time:** STOMP over a plain WebSocket at `/ws` (`infrastructure.config.MessagingWebSocketConfig`, simple broker, heartbeats 10 s). The frontend keeps tokens on the server, so the browser authenticates the CONNECT frame with a **single-use ticket** (header `ticket`, 30 s) from `POST /api/v1/messaging/realtime-tickets` (`InMemoryRealtimeTickets`, `StompTicketChannelInterceptor`). Clients may only subscribe to `/user/queue/messaging` and never SEND; every command is REST. Pushes are `RealtimeEvent {type, conversationId, payload}`: `MESSAGE_SENT`, `REACTION_CHANGED`, `CONVERSATION_READ`, `PRESENCE_CHANGED`, `CONVERSATION_STARTED`; principal names are `renter:<id>` / `host:<id>`.
- **Presence** (`InMemoryPresenceTracker`, port `IPresence`): online while an account has an open session (tabs count once), "last seen" when the last closes; changes go to the counterparts of its conversations. Tickets, presence and the broker are in memory: one API instance only (Redis and a broker relay behind the same ports to scale out).
- **API** (`ConversationController`, RENTER or HOST): `GET /api/v1/conversations`, `GET /{id}`, `GET /with/{counterpartId}`, `GET /{id}/messages?before={sequence}&limit=` (cursor = sequence, oldest to newest, `hasMore`, `oldestSequence`), `POST /{id}/messages`, `PUT|DELETE /{id}/messages/{messageId}/reaction`, `PUT /{id}/read-marker`.
- Not built: attachments, editing or removing messages, typing indicators, emails or push notifications about messages (listen to `MessageSent`).

## 20. Host profile photos (public profile)

Design and reasons: `docs/accounts/host-profile-photos-v1-public-profile-copies.md` (keep later iterations as new `-v2-...` files).

- **Hosts publishes, the others copy.** `HostAccount` registers `hosts.events.HostPublicProfileChanged(hostId, firstName, photoThumbnailUrl)` when it is opened, when the first name or the profile photo changes and when Media reprocesses the photo. It carries only what anyone may see: the first name and the photo's thumbnail URL (public image), never the last name, email, phone or the host's other image sizes. `public_profile_shared_at` remembers it was published; `hosts.application.job.PublicProfileBackfillJob` publishes it once on startup for accounts opened before the event existed.
- **Local copies, one per module, later events win** (`changedAt`, older or repeated events change nothing): Listing's `HostProfile` (`listing.host_profiles`, kept apart from `Host`, which says who may list), Booking's `TripHost` (`booking.trip_hosts`) and Messaging's `ParticipantPhoto` (`messaging.participant_photos`, one per account with its role, renters have none yet). Each is looked up by id when a response is built and never copied onto a listing, booking or conversation, so a new photo shows everywhere at once.
- **Where it shows:** `PublicListingResponse.host` (`PublicHostResponse(firstName, photoUrl)`, only on `GET /listings/{id}`, `null` in lists and search), `BookingResponse.hostFirstName` / `hostPhotoUrl` (every booking response), `ParticipantResponse.photoUrl` (the counterpart in conversations and the `CONVERSATION_STARTED` push). The host's own `GET /hosts/me` keeps the full `profilePhoto`.
- Renters have no profile photo; the frontend shows initials (shadcn `Avatar`) wherever a photo is missing.

