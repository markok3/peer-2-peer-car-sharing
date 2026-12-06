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

- Every direct sub-package of `com.carsharing` is a module. A module's **root package is its public API**; everything in its sub-packages (`api`, `application`, `domain`, `infrastructure`) is internal.
- Exposed to other modules, and nothing else:
  - `<module>.events`: event records other modules may listen to, marked `@NamedInterface("events")` in `package-info.java`.
  - Interfaces in the module root, such as the port `listing.ListingAvailability`.
- Each module declares its allowed dependencies in `package-info.java` with `@ApplicationModule(allowedDependencies = {...})`.
- **Dependency direction (no cycles):** `accounts` ← `listing` ← `booking`.
  - Listing listens to Accounts' host events (`HostRegistered`, `HostDeactivated`) and ignores renters.
  - Booking listens to Accounts' renter events (`DriverLicenseVerified`, `DriverLicenseSubmitted`, `RenterDeactivated`) and ignores hosts, and Listing (`CarListed`, `ListingPriceChanged`, `ListingDelisted`).
  - Listing never depends on Booking. When Listing needs something Booking owns (date availability for search), Listing defines a port in its root package and Booking implements it (dependency inversion).
- `com.carsharing.shared` is the shared kernel (`@ApplicationModule(type = OPEN)`): `AggregateRoot`, `DomainEvent`, `Money`, `DateRange`, domain exceptions, `BaseEntity`, auditing, the global exception handler and `SharedMappingConfig`. Keep it tiny; it never depends on another module.

## 4. Layers inside a module

```
api  ──▶  application  ──▶  domain  ◀──  infrastructure
```

| Layer | Responsibility | May depend on | Must NOT contain |
|---|---|---|---|
| `api` | REST controllers only: HTTP mapping, `@Valid`, headers, status codes | `application` (services and `dto`), `shared` | Mapping code, domain types, business rules, JPA, repositories |
| `application` | Use cases (application services): take request DTOs, map them to domain values, load aggregate, call domain behavior, save, publish events, map the result to a response DTO. Owns transactions. Request/response DTO records (`dto`) and DTO mappers (`mapper`). Listeners for other modules' events. Ports implemented for other modules | `domain`, `shared` | HTTP types, JPA entities, business rules |
| `domain` | Aggregates, entities, value objects, repository interfaces, domain exceptions | `shared.domain` and its own `events` only | Spring, JPA, Jackson, or any framework annotations (Lombok `@Getter` is the only annotation allowed) |
| `infrastructure` | JPA entities, Spring Data repositories, repository adapters implementing domain repository interfaces, persistence mappers | `domain`, `shared` | Business rules |

Rules:
- **Mapping happens in the application service, not in the controller.** Controllers receive request records, pass them (with path IDs and the acting account as `UUID`) to a service, and return the response record they get back. Controllers never see an aggregate or a domain value object.
- Controllers call application services only, never repositories or mappers.
- Public application service methods take request DTOs / `UUID`s and return response DTOs, never aggregates or JPA entities. Services used only by event listeners (for example `ICarCalendarService`) take domain values.
- The domain model is never annotated for persistence. JPA entities live in `infrastructure` and are mapped to and from domain objects.
- The acting account (renter or host) comes from the `X-Account-Id` header (`ApiHeaders.ACCOUNT_ID`) until authentication is added. Controllers pass it to services for permission checks. Auditing never reads it in business code: see section 10.

## 4a. Services behind interfaces, dependency injection and Lombok

- **Every application service is accessed through an interface** (same convention as the course services): `application/service/IListingService` is the access point, `application/service/impl/ListingServiceImpl` implements it and carries `@Service` and `@Transactional`. Controllers, listeners and other services depend only on the `I...Service` interface, never on an `...Impl`.
- **Dependency injection by constructor only.** Beans declare their dependencies as `private final` fields and use Lombok `@RequiredArgsConstructor`. No `@Autowired` fields or setters, and never `new` a service, repository, mapper or other bean.
- **Lombok usage:** `@RequiredArgsConstructor` on Spring beans; `@Getter` on aggregates; `@Getter @Setter @NoArgsConstructor` on JPA entities. Records stay plain records. No `@Data` or `@Setter` on domain classes.

## 5. Project layout

```
peer-2-peer-car-sharing/
├── CONVENTIONS.md, README.md, pom.xml, mvnw
├── docker-compose/                           PostgreSQL for local development
└── src/main
    ├── java/com/carsharing
    │   ├── CarSharingApplication.java
    │   ├── shared                            open shared kernel
    │   │   ├── domain                        AggregateRoot, DomainEvent, Money, DateRange, exceptions, Guard
    │   │   ├── application                   DomainEventPublisher
    │   │   ├── api                           GlobalExceptionHandler, ErrorResponse, ApiHeaders
    │   │   ├── audit                         AuditAwareImpl (who performs the action), Envers AuditRevision + listener
    │   │   └── infrastructure                BaseEntity, SharedMappingConfig, Clock
    │   ├── accounts | listing | booking
    │   │   ├── package-info.java             @ApplicationModule(allowedDependencies = ...)
    │   │   ├── events                        @NamedInterface("events"): published event records
    │   │   ├── api/controller
    │   │   ├── application/{service (I...Service), service/impl (...ServiceImpl), dto, mapper, listener}
    │   │   ├── domain/{model,repository,exception}
    │   │   └── infrastructure/persistence/{entity,repository,mapper}
    └── resources
        ├── application.yml
        └── db/migration/{shared,accounts,listing,booking}
```

## 6. Records

Use Java records for:
- **DTOs**: every request and response body.
- **Value objects**: typed IDs, `Money`, `DateRange`, `Car`, `RentalTerms`, `Location`, `DriverLicense`, and so on. Validate invariants in the compact constructor (use `Guard`) and throw a domain exception when invalid.
- **Domain events**.
- **Application-layer inputs/outputs** that group domain values (for example `ListingDetails`, `ListingSearch`, `ListingMatch`).

Do not use records for:
- **Aggregates and entities**: classes with private fields, Lombok `@Getter`, no setters (never `@Setter`, `@Data` or `@Builder`), and behavior methods named in the ubiquitous language (`booking.cancel(...)`, not `booking.setStatus(CANCELLED)`). Write a getter by hand only when it must return a defensive copy (for example `Listing.getFeatures()`).
- **JPA entities**: mutable classes (Lombok `@Getter @Setter @NoArgsConstructor`).

## 7. Mappers

There is a mapper at every layer boundary. All mappers are **MapStruct** interfaces annotated `@Mapper(config = SharedMappingConfig.class)`:

| Mapper | Lives in | Converts between |
|---|---|---|
| `XxxDtoMapper` | `<module>.application.mapper` (used by the application service) | request DTO → domain values; domain object → response DTO |
| `XxxPersistenceMapper` | `<module>.infrastructure.persistence.mapper` | domain aggregate ↔ JPA entity |

- `SharedMappingConfig`: Spring component model, `unmappedTargetPolicy = ERROR` (an unmapped field fails the build), and it ignores the `BaseEntity` columns, which only Spring Data and Hibernate set.
- Aggregate → entity: a generated `toEntity(...)` for new rows and `updateEntity(..., @MappingTarget ...)` for existing rows, so audit columns and `version` are preserved.
- Entity → aggregate: a `default toDomain(...)` method that calls the aggregate's `rehydrate(...)` factory (aggregates have no setters, and rehydration raises no events). Its value objects are produced by generated methods where possible.
- Typed IDs ↔ `UUID` and `Money` are converted with small `default` methods in the mapper.
- Mappers contain no business logic and no repository calls, and never map another module's types.

## 8. Aggregates and DDD rules

- One repository per aggregate root, defined as an interface in `domain.repository` and implemented by a `XxxRepositoryAdapter` in `infrastructure`. Repositories have **no delete methods**.
- Reference other aggregates by ID, never by object, and never across modules by JPA relationship or foreign key.
- Create aggregates through static factory methods (`Listing.draft(...)`, `Booking.confirm(...)`) that enforce invariants.
- Business rules live in the domain. Application services orchestrate; they do not decide.
- One aggregate changed per transaction. The single documented exception is `BookingServiceImpl.book`: `CarCalendar` guards the no-overlap rule and the new `Booking` is created from its result, so both commit together.
- Concurrency is protected by optimistic locking (`version`); a conflict returns HTTP 409.

## 9. Domain events

- Records implementing `shared.domain.DomainEvent` (`eventId`, `occurredAt`), named in the past tense: `CarListed`, `BookingConfirmed`, `HostRegistered`, `DriverLicenseVerified`.
- They live in `<module>.events` and carry IDs and plain values only (plus `Money`).
- Aggregates record events with `registerEvent(...)`; the application service saves the aggregate and then calls `DomainEventPublisher.publishEventsOf(aggregate)` in the same transaction.
- Other modules listen with `@ApplicationModuleListener` (asynchronous, own transaction, after commit), in `<module>.application.listener`.
- The **Event Publication Registry** (`spring-modulith-starter-jdbc`, table `public.event_publication`) is the outbox: each publication is stored with the business transaction, marked complete when the listener succeeds, and republished on restart if it was not.
- Listeners must be idempotent: an event can be delivered more than once.
- Published events are a contract: never break them silently. When a module is extracted into its own service, its events are externalized to a broker without changing their shape.

## 10. No hard deletes, auditing and change history

Every JPA entity extends `shared.infrastructure.persistence.BaseEntity` and is annotated:

```java
@Entity
@Table(name = "bookings", schema = "booking")
@Audited                                                                   // Envers change history
@SQLDelete(sql = "UPDATE booking.bookings SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")                                         // hide soft-deleted rows
public class BookingJpaEntity extends BaseEntity { ... }
```

- **No hard deletes.** Rows are never physically removed. Business "removal" is a state change in the domain (`Listing.delist()`, `Booking.cancel()`, `RenterAccount.deactivate()`, `HostAccount.deactivate()`, a released `Reservation` keeps its row with `active = false`). `@SQLDelete` is the safety net that turns any accidental delete into a soft delete. Child collections are merged by ID in the repository adapter, never cleared and re-inserted.
- **Who and when** (same pattern as the course services): `BaseEntity` has `createdAt`/`createdBy` (`updatable = false`) and `updatedAt`/`updatedBy` (`insertable = false`, so they stay empty until the first update), filled by Spring Data auditing (`AuditingEntityListener`). Who performed the action is registered in one place, `shared.audit.AuditAwareImpl` (`@Component("auditAwareImpl") implements AuditorAware<String>`), enabled with `@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")` on `CarSharingApplication`. It returns the `X-Account-Id` of the current request, `SYSTEM` outside a request (event listeners) and `ANONYMOUS` when the header is missing. When Spring Security is added, only `AuditAwareImpl` changes.
- **Full change history.** Hibernate Envers writes every version of every row to `audit.<table>_aud`, with `revtype` (0 insert, 1 update, 2 delete) and a revision in `audit.revisions` holding the time and `changed_by`. `AuditRevisionListener` takes `changed_by` from the same `AuditorAware`, so both always agree.
- Every new entity needs its table **and** its `audit.<table>_aud` table in the Flyway migration.

## 11. Naming

- Use the ubiquitous language of each module in class, method, and field names. The same word can mean different things in different modules: do not share domain classes between modules; only `shared` is common.
- Suffixes: `XxxController`, `IXxxService` / `XxxServiceImpl` (application), `XxxRequest` / `XxxResponse` / `XxxDto` (DTOs), `XxxDtoMapper`, `XxxPersistenceMapper`, `XxxJpaEntity`, `XxxJpaRepository`, `XxxRepositoryAdapter`, `XxxEventsListener`.
- Typed IDs as records wrapping `UUID`: `RenterId`, `HostId`, `ListingId`, `BookingId`. Each module defines its own (Accounts, Listing and Booking each have their own `HostId`/`RenterId` for their own view of that account).
- REST paths: plural nouns, kebab-case, versioned (`/api/v1/bookings`). State changes are sub-resources named as nouns: `POST /listings/{id}/publication`, `POST /bookings/{id}/cancellation`.
- Database: snake_case, plural table names, one schema per module.

## 12. Database and Docker

- One PostgreSQL container and one database (`carsharing`) for local development: `docker compose -f docker-compose/docker-compose.yml up -d`.
- **One schema per module** (`accounts`, `listing`, `booking`) plus `audit` (Envers history). A module's entities map only to its own schema (`@Table(schema = "...")`). No joins, views or foreign keys across module schemas.
- Flyway migrations live in `src/main/resources/db/migration/<module>/`. Version numbers are global (`V5__...`, `V6__...`), whatever the folder. Never edit an applied migration; add a new one.
- Credentials come from environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`) with local defaults in `application.yml` and `docker-compose/.env.example`.
