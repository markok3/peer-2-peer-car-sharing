# Architecture review v2: fourteen modules, after the December feature wave

Date: 2026-12-07. Read-only review of `main` in both repos: backend `b092f89` (map location v1), frontend `ff720b6`.
The delivery work in progress (`feature/delivery` worktrees, same commits as `main` so far) is not included.

Review v1 ("Review DDD design and code quality") was done in a project thread and its fixes landed as
`feature/ddd-review-fixes` (merge `4018e0a`); it was not saved as a document, so this is the first written one.
Judged against the project rules (both `CONVENTIONS.md` files) and Marko's project instructions: Spring Modulith module per
bounded context, split-readiness, DDD with rich aggregates and thin services, no CQRS, layered modules, records and
MapStruct, soft delete and audit; frontend feature folders, shadcn, React Hook Form + zod, Redux Toolkit.

## 1. How it was checked

| Check | Result |
|---|---|
| Spring Modulith `ApplicationModules.of(CarSharingApplication.class).detectViolations()`, run from a throwaway class against a compiled copy of `main` in a scratch folder (no test added to the repo) | **0 violations**, 14 modules |
| Backend compile (`./mvnw -DskipTests compile`, scratch copy) | passes |
| Frontend `npx tsc --noEmit` and `npm run lint` | both pass, no warnings |
| Grep sweeps for the written rules (null checks, Lombok, `@Autowired`, `@Service` behind interfaces, controllers touching domain or repositories, domain importing web/Jackson/MapStruct, entity annotations vs tables, cross-schema SQL, `@Query`, multi-aggregate saves, root ports and their implementations, event payload types; frontend imports, forms, raw inputs, hex colours, Redux hooks) | details below |

Not done: `npm run build`, running the app, tests (the project has none by design).

## 2. Scores

| Area | Score | In one line |
|---|---|---|
| **Backend overall** | **8 / 10** | Unusually disciplined for its speed; the gaps are operational, not structural. |
| Module boundaries (Spring Modulith) | 9 | Zero violations, explicit `allowedDependencies` everywhere, events behind `@NamedInterface`. |
| Split-readiness | 7 | Events and one-hop ports are respected, but three module pairs call each other synchronously in both directions, and security and audit are central. |
| DDD and rich domain model | 8.5 | 11,500 lines in `domain/model` vs 5,300 in services; rules live in aggregates; one oversized service in Payments. |
| Layering and code conventions | 9 | Every `@Service` is an `...Impl` behind an `I...Service`, constructor injection only, MapStruct everywhere, controllers never see domain types. |
| Persistence, soft delete, audit | 8.5 | All entities audited and soft-deleted with matching table names; money modules drifted to `@Query` in domain repositories. |
| Event reliability | 6 | Listeners rely on retries that only happen on restart (P1-1). |
| Configuration and production safety | 6 | Dev shortcuts are on by default and fake providers win when a property is missing (P1-2). |
| Documentation | 7 | `CONVENTIONS.md` is excellent and current in most sections; README, diagrams and the list of exceptions lag behind. |
| **Frontend overall** | **8.5 / 10** | The cleanest part of the project; the rules are enforced by ESLint, not by hope. |
| Feature structure and boundaries | 9 | Every feature has `api/ components/ hooks/ store/ models/`; imports through `index.ts` enforced; no import cycles between features. |
| shadcn and design system | 9 | 47 shadcn components; custom pieces are compositions of them; no hex colours, one raw `<button>`. |
| Forms (React Hook Form + zod) | 9 | All 22 `useForm` call sites use `zodResolver`; the 5 forms without RHF are photo/confirm steps with no fields. |
| Redux Toolkit | 8.5 | Slice, thunks and memoized selectors per feature; components never dispatch directly. |
| Coupling between features | 7.5 | `listing` and `dashboard` each import 7 other features. |

## 3. Top strengths

1. **The module map holds.** Spring Modulith finds no violations across 14 modules. Each module declares what it may use,
   events are the only exported types besides root-package ports, and event records carry ids and plain values only
   (no module imports a domain type from an event). The computed dependency graph matches `CONVENTIONS.md` section 3.
2. **Conventions are applied without exceptions.** No `@Autowired`, no `@Setter`/`@Data`/`@Builder` in any domain class,
   no hand-written mappers, every application service behind an interface, `@Transactional` only on `...Impl` classes,
   and no controller imports a repository, mapper or domain type (one dev-only controller aside).
3. **The domain is genuinely rich.** `Booking` (684 lines), `Listing`, `TripPayment`, `CarCalendar`, `TripReview`,
   `TripInspection` hold the decisions; services mostly load, call one method and save. Only 3 business-rule `throw`s
   remain in services, and two of them are the allowed repository checks (email uniqueness).
4. **Persistence is consistent.** All entity classes carry `@Audited`, `@AuditTable`, `@SQLDelete`, `@SQLRestriction` and
   extend the base classes (except the append-only ledger `JournalEntry`, by design); the `@SQLDelete` and `_aud` names match the `@Table` in every case. One schema per module,
   no cross-module foreign keys or joins in 58 migrations, `ddl-auto: validate`, `open-in-view: false`.
5. **Money is handled like money.** Providers behind ports, idempotency keys from our own ids, an append-only double-entry
   ledger protected by database triggers, and a daily reconciliation against the provider.
6. **The frontend enforces its own architecture.** ESLint blocks deep feature imports and API calls from components,
   `tsc` and lint are clean, tokens never reach the browser, and the five-layer flow (component → hook → thunk → server
   action) is followed in every feature.

## 4. Problems, by priority

### P1: fix before anything goes near production

**P1-1. Failed event publications are retried only when the application restarts.**
Several listeners rethrow on purpose "so the event publication registry retries it":
`balances/application/listener/PaymentsBalancesListener.java`, `balances/application/service/impl/HostEarningServiceImpl.java:71,104,126`
(earning not there yet), `payments/application/listener/BookingPaymentsListener.java`,
`payments/application/listener/PaymentMethodsListener.java`, and every Notifications email on a temporary failure.
The only retry configured is `spring.modulith.events.republish-outstanding-events-on-restart: true`
(`application.yml:59`). Spring Modulith 2.x does not resubmit on a timer: failed publications stay failed until restart or
until the app calls `FailedEventPublications` / `IncompleteEventPublications.resubmit(...)`. So a refund that arrives
before its earning, or an email during an SMTP blip, waits for the next deploy, and host balances are wrong meanwhile.
Completed publications are also never cleaned up, so `public.event_publication` grows forever.
Fix: a scheduled job in `shared.infrastructure` that resubmits failed publications older than a minute with
`ResubmissionOptions` (batch size, min age), turn on `spring.modulith.events.staleness.*` so stuck ones become failed,
an `AbandonPolicy` (2.2) after N attempts with a warning log, and a daily `CompletedEventPublications` cleanup.

**P1-2. Development shortcuts are the defaults.**
`application.yml` defaults `LICENSE_AUTO_VERIFY` (line 145) and `SAME_DAY_BOOKING` (line 165) to `true`, and
the fake providers are chosen when a property is missing (`@ConditionalOnProperty(..., matchIfMissing = true)` in
`renters/infrastructure/verification/FakeLicenseVerificationProvider.java:24` and
`renters/api/controller/FakeLicenseProviderController.java:33`; the fake payment, payout and phone gateways are defaults too,
with the fixed code `000000`). A deployment that forgets one variable silently approves every licence or skips payments.
Fix: move the shortcuts into `application-dev.yml` (profile `dev`), make production defaults safe (`false`, real
providers), and make the fakes refuse to start outside `dev`.

### P2: drift from the project rules, fix in the next few days

**P2-1. Three module pairs call each other synchronously in both directions.**
Each call is one hop, as the rules allow, but after a split each pair must be up together:
- Booking ⇄ Payments: Booking asks `booking.PaymentAuthorizations` (implemented in `payments/infrastructure/booking/PaymentAuthorizationsForBooking.java`), Payments asks `booking.TripQuotes`.
- Booking ⇄ Inspections: Booking asks `booking.TripInspections` (`inspections/application/service/impl/TripInspectionsImpl.java`), Inspections asks `booking.Trips`.
- Hosts ⇄ Balances: Hosts asks `hosts.PayoutReadiness` (`balances/infrastructure/hosts/PayoutReadinessForHosts.java`), Balances asks `hosts.HostContacts`.

Where an event already exists, a local copy removes one direction: Booking can keep "check-in/check-out completed" from
`TripInspectionCompleted`, and Hosts can keep payout readiness from `PayoutAccountReady` / `PayoutAccountRestricted`
(Balances already publishes both). Booking ⇄ Payments at checkout really needs a live answer; keep it, and write the
reason into `CONVENTIONS.md` section 2.

**P2-2. The list of multi-aggregate transactions in `CONVENTIONS.md` section 8 is incomplete.** Not listed:
- `payments/application/service/impl/TripPaymentServiceImpl.java:104-121` saves `PaymentProfile` (attempt counter) and the new `TripPayment` together.
- `balances/application/service/impl/PayoutServiceImpl.java:138-140,155-161` saves `Payout` and `HostEarning` together (plus the ledger).
- `inspections/application/service/impl/RenterImageServiceImpl.java:39-65` also updates `CarDamage` rows, not only `TripInspection`.

Each is defensible (the first two are money consistency). Either add them to the documented exceptions with the reason, or
split them; today a reader of the rules would call them violations.

**P2-3. JPQL and native SQL in domain repositories.** Section 8 says custom queries are `Specification`s or fragments in
`infrastructure.persistence`, and the domain holds no JPA queries. Payments, Balances and Messaging use `@Query`
instead: `balances/domain/repository/JournalEntryRepository.java:23,44,56` (native SQL),
`HostEarningRepository.java:36,41`, `HostBalanceRepository.java:20`, `PayoutRepository.java:23`,
`ProviderTransactionRepository.java:19`, `payments/domain/repository/TripPaymentRepository.java:44,48,53`,
`messaging/domain/repository/ConversationRepository.java`. Recommendation: relax the rule honestly (JPQL `@Query` and
`@Lock` allowed on domain repositories) and move only the native ledger SQL into a fragment
(`balances.infrastructure.persistence.JournalTotalsImpl`).

**P2-4. `TripPaymentServiceImpl` is a god service.** 446 lines and about 20 public operations: authorization, 3-D Secure
confirmation, linking, capture, release, cancellation refunds, early-return refunds, provider sync for holds, refunds and
disputes, and two jobs' work. It also decides rules: `if (!quote.bookable()) throw` (line 114) and status checks in
`confirm` (line ~130). Split it along its use cases (authorize, settle, refund, provider sync), and let
`TripPayment.start(...)` take the quote and refuse an unbookable one.

**P2-5. The shared kernel knows every module's URLs.** `shared/infrastructure/security/SecurityConfig.java:64-116`
holds about 50 request matchers for all modules. An extracted service has to carve its rules out of this file, and every
new module edits the shared kernel. Fix: each module contributes its own ordered authorization customizer bean
(for example `booking.infrastructure.security.BookingAuthorizationRules`); `SecurityConfig` only applies them and keeps
the issuers, converter and CORS.

### P3: tidy-ups

1. **Port implemented by an internal service interface.** `booking/application/service/ICarCalendarService.java` extends
   `listing.ListingAvailability`, so Booking's event-driven calendar service is also Listing's query port. Give the port its
   own adapter class (like `TripsImpl`) so only that class turns into a REST endpoint later.
2. **Shared audit revisions.** 37 history tables reference `audit.revisions`. Fine in the monolith; note in the split plan
   that each extracted service gets its own revisions table.
3. **In-memory state** (realtime tickets, presence, STOMP broker, password-attempt limiter) pins the API to one instance.
   Already documented; keep it on the list before a second instance.
4. **Null checks against section 6a:** `booking/api/controller/BookingController.java:69,77,104,112`,
   `inspections/api/controller/CarDamageController.java:44`, `booking/application/listener/ListingEventsListener.java:70`,
   `booking/application/service/impl/HostCalendarServiceImpl.java:51`, `booking/domain/model/CalendarBlock.java:59`.
   Use `Objects.requireNonNullElse` / `Objects.isNull`. (`shared/audit/AuditRevision.java` has `@Setter`; it is the Envers
   revision entity, technical, acceptable.)
5. **Documentation drift.** README's module table misses Inspections, Payments, Balances and Messaging; the newest
   diagrams are "v5 twelve modules" (no Reviews, no host dashboard, no map location); the comment in
   `renters/api/controller/RenterAdminController.java:14` says role `ADMIN` (it is `STAFF`). Frontend `CONVENTIONS.md` line 7
   lists only four backend modules, line 32 says "every folder is an empty placeholder", the folder layout misses
   `dashboard` and `media`, and the "Search map" section still describes Nominatim as the only place lookup.
6. **Frontend coupling.** `features/listing` imports `auth, booking, favourites, hosts, inspections, media, reviews`;
   `features/dashboard` imports seven features too. The car page and dashboard compose other features inside a feature.
   Compose them in the `app/` page (or pass slots as props) so `listing` stays about listings.
7. **Duplicated geocoding.** `features/search/api/geocodingApi.ts` and `features/listing/api/geocodingApi.ts` both call
   Nominatim, while map location v1 added Google Places (`lib/maps/places.ts`). Keep one place-lookup service in `lib/maps`.
8. **`features/messaging/api/realtimeClient.ts` and `realtimeConnection.ts`** are browser STOMP clients in an `api/` folder
   that the rules reserve for `"use server"` actions. Move them to `features/messaging/realtime/`.
9. **Dashboard size and fan-out.** `features/dashboard/store/dashboardSelectors.ts` is 657 lines; split by panel (agenda,
   attention, money, performance). `features/dashboard/api/dashboardApi.ts:28-45` loads every host booking
   (`/v1/bookings/mine?role=HOST`, unbounded) plus one damage call per car. Fine now; add a date window later.
10. **Uncommitted change on frontend `main`:** `.env.example` now contains a Stripe test publishable key. Publishable keys
    are public by design, but the example file should stay blank; keep the key in `.env.local`. (Left untouched by this review.)
11. **Reconciliation reads all balance ids at once** (`HostBalanceRepository.findAllIds`). Page it when hosts grow.

## 5. Suggested order

1. P1-1 retry job and cleanup, then P1-2 dev profile (one small branch each).
2. P2-2 and P2-3 as a rules update in `CONVENTIONS.md` plus the one native-SQL fragment.
3. P2-1 local copies for inspections and payout readiness, P2-4 split of `TripPaymentServiceImpl`, P2-5 security per module.
4. P3 items when touching those files anyway; refresh README and diagrams as v6 files.
