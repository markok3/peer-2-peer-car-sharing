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
| API docs | springdoc-openapi (Swagger UI at `/swagger-ui.html`) |
| Tests | **None.** This project does not have tests; do not add test code or test dependencies. |

## 2. Architecture

- **Modular monolith first.** One Spring Boot application built with Spring Modulith. Each bounded context is an application module. Modules stay independent enough to be extracted into separate microservices later.
- **Modules:** `accounts`, `listing`, `booking`, plus the `shared` kernel.
- **Renter and host are separate accounts**, modelled as two aggregates in Accounts: `RenterAccount` (with its `DriverLicense`) and `HostAccount`, each with its own ID (`RenterId`, `HostId`), repository, service (`IRenterAccountService`, `IHostAccountService`), endpoints (`/renters`, `/hosts`), table and events. A renter account never becomes a host account or the other way around. Only renters can book; only hosts can list. Never reintroduce a shared "member" or "user" type that mixes the two.
- **Domain-Driven Design.** Bounded contexts (= modules), aggregates, entities, value objects, domain services, domain events, and a ubiquitous language per module.
- **Layered architecture inside each module** (section 4).
- **Each context names its own view of an account.** Accounts owns `RenterAccount`/`HostAccount`; Listing keeps a local `Host` (may this host list?); Booking keeps a local `Renter` (may this renter book, until when?). Local copies are filled only from Accounts' events.
- **Modules talk through events.** A module reacts to another module's published events and keeps its own local copy of what it needs (for example Booking's `CarCalendar` holds the listing's host and daily price).
- **No CQRS.** One model per module, used for both reads and writes. No separate read models, command/query buses, query handlers, or event-sourced projections. Searches use the same repositories as writes.

## 3. Module boundaries (Spring Modulith)

- Every direct sub-package of `com.carsharing` is a module. A module's **root package is its public API**; everything in its sub-packages (`api`, `application`, `domain`) is internal.
- Exposed to other modules, and nothing else:
  - `<module>.events`: event records other modules may listen to, marked `@NamedInterface("events")` in `package-info.java`.
  - Interfaces in the module root, such as the port `listing.ListingAvailability`.
- Each module declares its allowed dependencies in `package-info.java` with `@ApplicationModule(allowedDependencies = {...})`.
- **Dependency direction (no cycles):** `accounts` ← `listing` ← `booking`.
  - Listing listens to Accounts' host events (`HostRegistered`, `HostDeactivated`) and ignores renters.
  - Booking listens to Accounts' renter events (`DriverLicenseVerified`, `DriverLicenseSubmitted`, `RenterDeactivated`) and ignores hosts, and Listing (`CarListed`, `ListingPriceChanged`, `ListingDelisted`).
  - Listing never depends on Booking. When Listing needs something Booking owns (date availability for search), Listing defines a port in its root package and Booking implements it (dependency inversion).
- `com.carsharing.shared` is the shared kernel (`@ApplicationModule(type = OPEN)`): `BaseEntity`, `BaseAggregateRoot`, `DomainEvent`, `Money`, `DateRange`, domain exceptions, auditing, the global exception handler and `SharedMappingConfig`. Keep it tiny; it never depends on another module.

## 4. Layers inside a module

```
api  ──▶  application  ──▶  domain
```

| Layer | Responsibility | May depend on | Must NOT contain |
|---|---|---|---|
| `api` | REST controllers only: HTTP mapping, `@Valid`, headers, status codes | `application` (services and `dto`), `shared` | Mapping code, domain types, business rules, JPA, repositories |
| `application` | Use cases (application services): take request DTOs, map them to domain values, load the aggregate, call domain behavior, save it (which publishes its events), map the result to a response DTO. Owns transactions. Request/response DTO records (`dto`) and DTO mappers (`mapper`). Listeners for other modules' events. Ports implemented for other modules | `domain`, `shared` | HTTP types, JPA queries, business rules |
| `domain` | Aggregates, entities, value objects, repository interfaces (Spring Data), query specifications, domain exceptions | `shared.domain`, its own `events`, Spring Data (`Repository`, `Specification`), and the persistence annotations listed in section 8a | Web, Jackson, MapStruct, application services, business rules spread outside the aggregates |

Rules:
- **Mapping happens in the application service, not in the controller.** Controllers receive request records, pass them (with path IDs and the acting account as `UUID`) to a service, and return the response record they get back. Controllers never see an aggregate or a domain value object.
- Controllers call application services only, never repositories or mappers.
- Public application service methods take request DTOs / `UUID`s and return response DTOs, never aggregates or JPA entities. Services used only by event listeners (for example `ICarCalendarService`) take domain values.
- **One model.** The aggregates are the persisted model: there are no separate JPA entity classes, persistence mappers or repository adapters (section 8a). Infrastructure-only code (Spring config, auditing) lives in `shared`.
- The acting account (renter or host) comes from the `X-Account-Id` header (`ApiHeaders.ACCOUNT_ID`) until authentication is added. Controllers pass it to services for permission checks. Auditing never reads it in business code: see section 10.

## 4a. Services behind interfaces, dependency injection and Lombok

- **Every application service is accessed through an interface** (same convention as the course services): `application/service/IListingService` is the access point, `application/service/impl/ListingServiceImpl` implements it and carries `@Service` and `@Transactional`. Controllers, listeners and other services depend only on the `I...Service` interface, never on an `...Impl`.
- **Dependency injection by constructor only.** Beans declare their dependencies as `private final` fields and use Lombok `@RequiredArgsConstructor`. No `@Autowired` fields or setters, and never `new` a service, repository, mapper or other bean.
- **Lombok usage:** `@RequiredArgsConstructor` on Spring beans; `@Getter` on aggregates and entities. Records stay plain records. Persisted aggregates and entities also get `@NoArgsConstructor(access = AccessLevel.PROTECTED)`, for JPA only. Never `@Setter`, `@Data`, `@Builder` or a public no-arg constructor on domain classes.

## 5. Project layout

```
peer-2-peer-car-sharing/
├── CONVENTIONS.md, README.md, pom.xml, mvnw
├── docker-compose/                           PostgreSQL for local development
└── src/main
    ├── java/com/carsharing
    │   ├── CarSharingApplication.java
    │   ├── shared                            open shared kernel
    │   │   ├── domain                        BaseEntity, BaseAggregateRoot, DomainEvent, Money, DateRange, exceptions, Guard
    │   │   ├── api                           GlobalExceptionHandler, ErrorResponse, ApiHeaders
    │   │   ├── audit                         AuditAwareImpl (who performs the action), Envers AuditRevision + listener
    │   │   └── infrastructure/config         SharedMappingConfig, Clock
    │   ├── accounts | listing | booking
    │   │   ├── package-info.java             @ApplicationModule(allowedDependencies = ...)
    │   │   ├── events                        @NamedInterface("events"): published event records
    │   │   ├── api/controller
    │   │   ├── application/{service (I...Service), service/impl (...ServiceImpl), dto, mapper, listener}
    │   │   └── domain/{model,repository,exception}
    └── resources
        ├── application.yml
        └── db/migration/{shared,accounts,listing,booking}
```

## 6. Records

Use Java records for:
- **DTOs**: every request and response body.
- **Value objects**: `Money`, `DateRange`, `Car`, `RentalTerms`, `Location`, `DriverLicense`, and so on, each annotated `@Embeddable`. Typed IDs (`RenterId`, `ListingId`, ...) are `@Embeddable` records that `implements Serializable`. Validate invariants in the compact constructor (use `Guard`) and throw a domain exception when invalid. They are stored as embedded columns of their aggregate's table.
- **Domain events**.
- **Application-layer inputs/outputs** that group domain values (for example `ListingDetails`, `ListingSearch`, `ListingMatch`).

Do not use records for:
- **Aggregates and entities**: classes with private (non-final) fields, Lombok `@Getter`, no setters (never `@Setter`, `@Data` or `@Builder`), and behavior methods named in the ubiquitous language (`booking.cancel(...)`, not `booking.setStatus(CANCELLED)`). Write a getter by hand only when it must return a defensive copy (for example `Listing.getFeatures()`, `CarCalendar.getReservations()`).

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

- One repository per aggregate root: an interface in `domain.repository` that extends Spring Data's bare `Repository<Aggregate, AggregateId>`. Spring Data implements it; declare only the methods the domain needs (`save`, `findById`, finders). Repositories have **no delete methods**. Search queries are Spring Data `Specification`s next to the repository (`ListingSpecifications`).
- Reference other aggregates by ID, never by object, and never across modules by JPA relationship or foreign key.
- Create aggregates through static factory methods (`Listing.draft(...)`, `Booking.confirm(...)`) that enforce invariants.
- **Business rules live in the aggregates.** Every decision about what is allowed (who may list, who may book, whether a booking can be cancelled, whether dates overlap) is a method on the aggregate that throws a domain exception, for example `renter.ensureCanRent(period)` or `host.ensureCanList()`. Application services never make that decision with their own `if`/`throw`.
- **Services stay thin:** load the aggregate(s), call one business method, save, map the result. Checks that need a repository (email uniqueness) are the only rule-related code allowed in a service.
- **Base classes hold technical concerns only.** `BaseEntity` and `BaseAggregateRoot` contain id-based equality, `version`, created/updated by and at, the soft-delete flag and domain-event recording. Never put business rules or business state in them.
- **Ownership and security checks.** A pure access check ("is the caller this account?", as in the account services) stays in the application service for now and moves to Spring Security when authentication is added. When ownership is itself a business rule of the aggregate (only the owning host changes a listing: `Listing.ensureOwnedBy`), it lives in the aggregate.
- One aggregate changed per transaction. The single documented exception is `BookingServiceImpl.book`: `CarCalendar` guards the no-overlap rule and the new `Booking` is created from its result, so both commit together.
- Concurrency is protected by optimistic locking (`version`); a conflict returns HTTP 409.
- Entities inside an aggregate (`Reservation` in `CarCalendar`) are created and changed only by their root (package-private methods), and refer to their root by ID, never by object.

## 8a. One model: aggregates are the JPA entities

The aggregates are both the domain model and the JPA model, mapped with plain JPA annotations. There are no separate entity classes, persistence mappers or repository adapters.

- **Aggregate root:** `@Entity @Table(name, schema) @Audited @SQLDelete @SQLRestriction @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)`, `extends BaseAggregateRoot`. The protected no-arg constructor exists only for JPA; code creates aggregates through their static factories.
- **Id:** a typed-ID record as `@EmbeddedId` with `@AttributeOverride(name = "value", column = @Column(name = "id"))`. References to other aggregates are the same records as `@Embedded` with an override (`host_id`, `listing_id`, ...).
- **Value objects:** `@Embeddable` records, used as `@Embedded` fields. Column names come from the record components (`firstName` → `first_name`); rename with `@AttributeOverride` on the field (`Money` as `daily_price_amount`/`daily_price_currency`), or with `@Column`/`@Enumerated(EnumType.STRING)` on the record component when the default is always wrong (`Car.year` → `production_year`, enums as strings). An embedded value whose columns are all NULL loads as `null` (`RenterAccount.driverLicense`).
- **Fields** are private and not `final` (Hibernate sets them when loading). `equals`/`hashCode` come from `BaseEntity` (same type and same id); each class exposes its typed id through `getId()`.
- Collections of plain values (features, photo URLs) are JSONB columns with `@JdbcTypeCode(SqlTypes.JSON)`.
- Only these persistence annotations are allowed in `domain`: `jakarta.persistence` mapping annotations, Hibernate `@SQLDelete`, `@SQLRestriction`, `@JdbcTypeCode`, Envers `@Audited`/`@NotAudited`. No JPA queries or `EntityManager` in the domain.
- Invariants are enforced by the factory and business methods, which are the only way to change state.

## 9. Domain events

- Records implementing `shared.domain.DomainEvent` (`eventId`, `occurredAt`), named in the past tense: `CarListed`, `BookingConfirmed`, `HostRegistered`, `DriverLicenseVerified`.
- They live in `<module>.events` and carry IDs and plain values only (plus `Money`).
- Aggregates record events with `registerEvent(...)` (from `BaseAggregateRoot`). Spring Data publishes them when the application service calls `repository.save(aggregate)` (`@DomainEvents` / `@AfterDomainEventPublication`), inside the same transaction. Always save a changed aggregate through its repository, even when it is already managed, so its events are published.
- Other modules listen with `@ApplicationModuleListener` (asynchronous, own transaction, after commit), in `<module>.application.listener`.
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

- **No hard deletes.** Rows are never physically removed. Business "removal" is a state change in the domain (`Listing.delist()`, `Booking.cancel()`, `RenterAccount.deactivate()`, `HostAccount.deactivate()`, a released `Reservation` keeps its row with `active = false`). `@SQLDelete` is the safety net that turns any accidental delete into a soft delete. Child collections (`CarCalendar.reservations`) only ever grow; children are changed in place, never removed (no `orphanRemoval`).
- **Who and when** (same pattern as the course services): `BaseEntity` has `createdAt`/`createdBy` (`updatable = false`) and `updatedAt`/`updatedBy` (`insertable = false`, so they stay empty until the first update), filled by Spring Data auditing (`AuditingEntityListener`). Who performed the action is registered in one place, `shared.audit.AuditAwareImpl` (`@Component("auditAwareImpl") implements AuditorAware<String>`), enabled with `@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")` on `CarSharingApplication`. It returns the `X-Account-Id` of the current request, `SYSTEM` outside a request (event listeners) and `ANONYMOUS` when the header is missing. When Spring Security is added, only `AuditAwareImpl` changes.
- **Full change history.** Hibernate Envers writes every version of every row to `audit.<table>_aud`, with `revtype` (0 insert, 1 update, 2 delete) and a revision in `audit.revisions` holding the time and `changed_by`. `AuditRevisionListener` takes `changed_by` from the same `AuditorAware`, so both always agree.
- Every new aggregate or entity needs its table **and** its `audit.<table>_aud` table in the Flyway migration.
- `BaseEntity` has getters only; Spring Data auditing, Hibernate and the database fill its fields.

## 11. Naming

- Use the ubiquitous language of each module in class, method, and field names. The same word can mean different things in different modules: do not share domain classes between modules; only `shared` is common.
- Suffixes: `XxxController`, `IXxxService` / `XxxServiceImpl` (application), `XxxRequest` / `XxxResponse` / `XxxDto` (DTOs), `XxxDtoMapper`, `XxxRepository`, `XxxEventsListener`. Aggregates carry no suffix (`Booking`, not `BookingEntity`).
- Typed IDs as records wrapping `UUID` and annotated `@Embeddable`: `RenterId`, `HostId`, `ListingId`, `BookingId`. Each module defines its own (Accounts, Listing and Booking each have their own `HostId`/`RenterId` for their own view of that account).
- REST paths: plural nouns, kebab-case, versioned (`/api/v1/bookings`). State changes are sub-resources named as nouns: `POST /listings/{id}/publication`, `POST /bookings/{id}/cancellation`.
- Database: snake_case, plural table names, one schema per module.

## 12. Database and Docker

- One PostgreSQL container and one database (`carsharing`) for local development: `docker compose -f docker-compose/docker-compose.yml up -d`.
- **One schema per module** (`accounts`, `listing`, `booking`) plus `audit` (Envers history). A module's entities map only to its own schema (`@Table(schema = "...")`). No joins, views or foreign keys across module schemas.
- Flyway migrations live in `src/main/resources/db/migration/<module>/`. Version numbers are global (`V5__...`, `V6__...`), whatever the folder. Never edit an applied migration; add a new one.
- Credentials come from environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`) with local defaults in `application.yml` and `docker-compose/.env.example`.
