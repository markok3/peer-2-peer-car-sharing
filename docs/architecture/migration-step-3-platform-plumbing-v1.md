# Migration step 3: messaging plumbing and the platform pieces (v1, as built)

Plan: `microservices-migration-plan-v1.md`, step 3 (D9, D10). Branch `ms/step-3-platform-plumbing`, merged into
`microservices` and tagged `ms-step-3-platform-plumbing`. Nothing is extracted yet: every piece is in
`shared-lib/platform`, behind a property, and the monolith's behaviour is unchanged. How a new service uses them:
`shared-lib/platform/README.md`.

## What was built

| # | Piece | Where | Switch (default) |
|---|---|---|---|
| 1 | Inbound relay with an inbox (D9) | `shared.infrastructure.messaging.inbound` (`InboundEventRelay`, `InboundEventsConfig`), table `public.messaging_inbox` | `app.events.inbound.enabled` (false) |
| 2 | Owned modules (no echo) | `OwnedModules`, `OwnedEventsExternalization`, `ExternalizedEventTypes.topicsOf` | `app.events.owned-modules` (empty = all) |
| 3 | ShedLock on all 15 jobs | `SchedulingConfig` (`@EnableSchedulerLock`, JDBC provider, database time), `@SchedulerLock` on each job, table `public.shedlock` | always on |
| 4 | Module switch (strangler toggle) | `shared.infrastructure.modules.ModuleSwitches` (an `ApplicationContextInitializer` in `spring.factories` that registers a `TypeExcludeFilter`) | `app.modules.<module>.enabled` (true) |
| 5 | Platform migration template | `shared-lib/platform/migration-template/V1__platform.sql` | – |
| 6 | HTTP client conventions | `shared-lib/platform/README.md` (documentation only; first used in step 7) | – |
| 7 | Staff audit log port (D10) | `shared.audit.IStaffActionSink`, `JpaStaffActionSink`, `OutboxStaffActionSink`, event `StaffActionRecorded`, `StaffActionsFromServices` | `app.audit.staff-actions.sink` (`jpa`) |

Monolith migration: `shared/V16__shedlock_and_messaging_inbox.sql` (the first after the step-1 baselines).

## How the pieces work

- **Relay:** one `@KafkaListener` per deployable, group `carsharing-<spring.application.name>`, earliest offset,
  `read_committed`, manual acknowledgement. Event class by the `event-type` header (the same scan as the externalizer,
  by simple name). In one transaction: `INSERT ... ON CONFLICT (event_id) DO NOTHING` into the inbox, and
  `publishEvent` only when the row went in, so the registry stores one publication per in-process listener in that
  transaction. The offset is acknowledged after the commit. Unknown type: warned, skipped, acknowledged.
- **Errors:** `DefaultErrorHandler` with `DeadLetterPublishingRecoverer` to `<topic>.dlt` (one partition, created by
  the relay's config). A record that cannot be read (`UnreadableEventException`: no or bad `event-id`, a body that is
  not the record) gets `read-attempts` (3) tries; any other failure (the database is down) is retried without limit,
  with a back-off doubling from 1 s to 1 minute, so the partition waits and nothing is lost or reordered.
  `setCommitRecovered(true)`: with manual acknowledgement the offset of a dead-lettered record would otherwise stay
  uncommitted and the record would come back after a restart.
- **Owned modules:** a delegating `EventExternalizationConfiguration` that supports an event only when its module
  (the package after `com.carsharing.`) is owned; the shared kernel is always owned, so every deployable sends its own
  `StaffActionRecorded`. Topics are created only for owned events.
- **Module switch:** the filter is registered as a bean before component scanning, so `@ComponentScan`'s default
  `TypeExcludeFilter` picks it up. It leaves out every class under `com.carsharing.<module>.` (controllers, services,
  listeners, jobs). JPA entities and repositories stay (scanned separately), so the schema still validates.
- **Staff audit log:** the recorder builds a `RecordedStaffAction` and hands it to the sink. `jpa` writes
  `audit.staff_actions` as before. `kafka` publishes `StaffActionRecorded` (`@Externalized`,
  `carsharing.audit.staff-actions`, keyed by staff id) in its own transaction, so the outbox delivers it.
  `StaffActionsFromServices` (active with the `jpa` sink) stores entries that arrive from services through the relay;
  until Support is extracted (step 7) the monolith keeps the log and adds that topic to its inbound topics once the
  first service sends.

## Deviations from the plan

- **The template also creates `audit.staff_actions`** (and its append-only triggers): the platform maps `StaffAction`
  and Hibernate validates the schema at startup, so a service needs the table even with the Kafka sink. It stays
  empty there.
- **The log keeper's consumer was added now** (`StaffActionsFromServices`), not in step 7, so the Kafka sink could be
  checked end to end.

## What was verified (Docker Compose, side by side)

- `./mvnw -DskipTests package`; Modulith verify: 16 modules, 0 violations.
- The monolith image rebuilt and restarted on `carsharing_ms_s1`: V16 applied, "Events of all modules are
  externalized to 18 Kafka topics" (the 17 before plus `carsharing.audit.staff-actions`, created but unused while the
  monolith keeps the log itself).
- Booking flow through the gateway (seed, booking confirmed, support case, conversation names): the 13 message shapes
  on Kafka (topic, key, headers, field names) are identical to step 2's.
- `public.shedlock`: a row for each of the 13 frequent jobs after the flow; `PayoutJob`, `ReconciliationJob` and
  `EarningReleaseJob` rows on a throwaway instance with the two daily crons set to every minute: all 15 jobs lock.
- Throwaway instance (port 8092, its own database, owning every module but `hosts`, catalog switched off):
  - `GET /api/v1/vehicle-catalog/model-years` with a host token: 404 there, 200 on the monolith; the rest works
    (`PUT /hosts/me`, search).
  - "Events of [13 modules] are externalized to 15 Kafka topics": `hosts`' topics not created.
  - A real `HostContactDetailsChanged` copied onto a test topic twice: one inbox row, Notifications' copy of the host
    filled, the second one skipped; `carsharing.hosts.host-contacts` got no new record (no echo).
  - A record of an unknown type: skipped with a warning. A record with an unreadable body: three tries, then
    `carsharing.test.inbound.dlt`; with `setCommitRecovered` the group's lag is 0 afterwards.
  - Kafka sink: a staff search on 8092 produced `StaffActionRecorded` on `carsharing.audit.staff-actions`. Run again as
    the log keeper (`jpa` sink, reading that topic): one `audit.staff_actions` row ("Sam Admin", `SEARCH`,
    `renters.search`). The topic held the event twice (the first instance was stopped before its publication was
    marked complete and republished it on restart): the inbox kept one, which is exactly the at-least-once case it is
    for.
  - All event publications complete afterwards. Test topics, consumer groups and the throwaway database removed.
- The platform template applied to an empty database: 5 tables.

## Not verified

- Two replicas of one deployable competing for a job lock (step 4 runs the first second instance).
- The HTTP client conventions: documentation only until step 7.
