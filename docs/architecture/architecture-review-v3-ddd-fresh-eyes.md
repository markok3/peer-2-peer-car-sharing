# Architecture review v3: DDD with fresh eyes

Date: 2026-12-08. Read-only review of backend `main` at `4d3ffa8` (merge of damage claims v3), taken with `git archive`
into a scratch folder outside the repo. The working tree, branches and worktrees were not touched; the deposit work in
progress is not included. Review v2 (`architecture-review-v2-fourteen-modules.md`, 2026-12-07) was read only after the
findings below were formed, to mark what is new and what is still open.

Scope: bounded contexts, aggregates, ubiquitous language, domain events, rich vs anemic model, Spring Modulith
boundaries, and split-readiness against Marko's rules (events between modules, one-hop query ports owned by the
caller, no cross-module tables or joins, technical-only shared code).

## 1. How it was checked

| Check | Result |
|---|---|
| Every cross-module `import` and fully qualified reference, per module | Only other modules' **root package** and **`events`** are used. Nothing reaches another module's `api`, `application`, `domain` or `infrastructure`. |
| `allowedDependencies` in all 16 `package-info.java` files vs actual imports | They match. No compile-time cycle. |
| All root-package ports: who defines them, who implements them, what the implementation injects | Every implementation answers from its own repository only. **No chains.** |
| Event records in `*/events` | 90 events, all past-tense records implementing `DomainEvent`, payloads are ids, plain values and `shared.Money` only. |
| Flyway migrations, `@Query`, native SQL | No cross-schema join, view or foreign key. The only foreign schema name is the old `accounts` schema in the historic V7 move. |
| `throw` in application services and mappers | Only 13 in the whole application layer; almost all are uniqueness checks or role refusals. |
| Aggregate sizes, collections, fetch modes | 41 aggregate roots, 6 inner entities; details in section 4. |
| Is the module structure verified automatically? | **No.** No `ApplicationModules.verify()` runs anywhere in the build or at startup (section 4, D1). |

Not done: compiling or running the app (the scratch copy lives on the device without a JDK check), and tests (none by design).

## 2. Verdict

**This is a genuinely domain-driven codebase, well above what most teams reach, and its module map is honest.**
The weak spots are not anemic models or leaky boundaries; they are a handful of places where a rule ended up in the
wrong context, a few two-way synchronous couplings that would make two services depend on each other after a split, one
aggregate that grows forever, and the fact that nothing in the build stops the boundaries from eroding.

| Area | Score | One line |
|---|---|---|
| Bounded contexts | 8.5 / 10 | 15 contexts that match real business capabilities; Renters and Hosts kept apart on purpose; Support is getting wide. |
| Aggregates and rich model | 8.5 | Behaviour-named methods, factories, invariants in the aggregate; `CarCalendar` grows without bound, a few aggregates are large. |
| Ubiquitous language | 8 | Strong and consistent (`placeInstant`, `startTrip`, `requestEarlyReturn`, `ensureCanRent`); a few `set...` verbs. |
| Domain events | 9 | Past tense, plain values, outbox via the Event Publication Registry, local copies built from them. |
| Module boundaries (Modulith) | 8 | Clean today, but enforced by nobody. |
| Split-readiness | 7 | Ports and events are right; four module pairs talk synchronously both ways, and the shared kernel owns a feature. |
| **Overall DDD** | **8.3 / 10** | |

## 3. Strengths (keep doing these)

1. **Contexts are named after the business, and each keeps its own view of shared concepts.** Booking has its own
   `Renter` (`booking/domain/model/Renter.java`: only `licenseValidUntil` and `active`, the two facts Booking needs) and
   `TripHost`; Listing has its own `Host` and `HostProfile`; Support has `RequesterStanding`; Claims has its own `Trip`.
   Each module also has its own typed ids (`booking.domain.model.RenterId` vs `renters...RenterId`). This is textbook
   "same word, different model per context", and it is what will make a split cheap.
2. **Renter and host are separate contexts, not roles on a user.** `RenterAccount` and `HostAccount` never meet, and the
   rule is written down (`CONVENTIONS.md` §2). Most marketplaces get this wrong and pay for it later.
3. **Aggregates carry the rules.** `Booking` has `placeInstant`, `placeRequest`, `accept`, `decline`, `expire`,
   `cancel`, `cancelBySupport`, `startTrip`, `complete`, `requestEarlyReturn`, `acceptEarlyReturn`, ... and no setters.
   `CarCalendar.reserve` is the single guard of the no-overlap rule. `TripPayment` owns refund policy
   (`cancellationRefund`, `refundEarlyReturn`, `refundGoodwill`). `SupportCase` owns SLA and status transitions.
   Application services are thin: `BookingServiceImpl` is 277 lines with 9 dependencies, and decline, cancel and start
   trip are three lines each (load, call, save).
4. **Ports follow the dependency-inversion rule exactly.** `listing.ListingAvailability` is owned by Listing (the
   caller) and implemented by Booking; `booking.PaymentAuthorizations` by Payments; `claims.ClaimPayments` by Payments;
   `hosts.PayoutReadiness` by Balances. Every implementation reads only its own repository, so each hop really is one
   hop. Published-language records (`TripSnapshot`, `ListedCarSnapshot`, `HostContact`) use plain types and strings,
   never domain enums.
5. **Events are a real contract.** All 90 events are immutable records with `eventId` and `occurredAt`, live in a
   `@NamedInterface("events")` package, carry enough data for consumers (event-carried state transfer, e.g.
   `BookingConfirmed` has `carName`, `totalPrice`), and go through the Event Publication Registry as an outbox.
   Intra-module events are used well too: cancelling changes only `Booking`, and `BookingEventsListener` frees the
   calendar afterwards, keeping one aggregate per transaction.
6. **Persistence never crosses a context.** One schema per module, no cross-schema SQL, Envers history tables in the
   module's own schema, and only ids across aggregates.
7. **Staff actions live in the owning context.** There is no "admin module": `BookingAdminController`,
   `ListingAdminController`, `RenterAdminController`, `StaffClaimController`, ... each sit in the module whose
   aggregate they change. That is the right call for DDD and for a split.

## 4. Problems, by priority

### D1 (high). Module boundaries are declared but not enforced

`allowedDependencies` sits in every `package-info.java`, but `ApplicationModules.of(...).verify()` runs nowhere: there
is no `src/test` (by rule) and no startup or build check (`grep ApplicationModules src/main` finds nothing). Review v2
got "0 violations" only by running it by hand from a throwaway class. Today the code is clean; the next feature built
in a hurry can import `booking.domain.model.Booking` from Payments and nothing will complain.

Fix (no test needed): a small `shared.infrastructure.config.ModuleStructureCheck` bean, active only in the `dev`
profile, that calls `ApplicationModules.of(CarSharingApplication.class).verify()` on `ApplicationReadyEvent` and fails
startup on a violation. Alternative: an `exec-maven-plugin` step in `verify`. Both keep the "no tests" rule. This is the
cheapest change in this report with the biggest long-term effect.

### D2 (high). "May this renter rent?" is decided in two contexts

The unpaid-claim block lives in Payments, not in Booking:
`payments/application/service/impl/TripPaymentServiceImpl.java:113-115`
(`new ClaimDebts(...).ensureNoneOverdue(...)`, with the comment "Booking can't ask us, so the hold is refused here").
Meanwhile Booking's own rule is `booking/domain/model/Renter.java` `ensureCanRent`, which knows only licence and
active status. Consequences:

- The rule is split across two aggregates in two contexts, so neither tells the whole truth about rental eligibility.
- With `paymentRequired = false` (`Booking.java:205-228`) no hold is taken, so the block silently disappears.
- `TripPaymentServiceImpl` also re-checks `quote.bookable()` (`:122-124`), a Booking decision made in a Payments
  service.

Fix: make Booking the one place that answers "may this renter rent?". Listening to Payments' `ClaimChargeOverdue` /
`ClaimChargePaid` would be the usual route, but it creates a module cycle (Payments already depends on Booking's root
and events). So use the pattern Booking already has: extend Booking's own port `booking.PaymentAuthorizations` (or add
a sibling `booking.RenterDebts`) with `hasOverdueClaims(renterId)`, implemented by Payments from its own
`ClaimCharge` table, and pass the answer into `renter.ensureCanRent(period, overdueClaims)` in `BookingServiceImpl.book`
regardless of `paymentRequired`. This adds no new coupling pair (Booking already asks Payments at checkout). Payments
can keep its own check as a second line. Move the `bookable` check into `TripPayment.start(quote, ...)`, as v2 P2-4
already proposed.

### D3 (medium). Four module pairs call each other synchronously in both directions

Each call is one hop and caller-owned, as the rules allow, but after a split each pair must be up together, which is
the first step to a distributed monolith. Still open from v2 P2-1, plus one new pair:

| Pair | Inverted port (A → B, keep) | Plain query back (B → A, remove) | Events B already gets from A |
|---|---|---|---|
| Booking ⇄ Inspections | `booking.TripInspections` (`BookingServiceImpl.java:135,142`) | Inspections asks `booking.Trips` when a renter opens an inspection | `BookingConfirmed`, `TripStarted`, `EarlyReturnAccepted`, `BookingCancelled`, `BookingCompleted` |
| Hosts ⇄ Balances | `hosts.PayoutReadiness` (`HostAccountServiceImpl.java:159` and **`:280`, on every read of the host's own account**) | Balances asks `hosts.HostContacts` | `HostRegistered`, `HostEmailChanged`, `HostPublicProfileChanged`, ... |
| Hosts ⇄ Notifications (new) | `hosts.HostPhoneVerifier` (`HostAccountServiceImpl.java:127,133`) | Notifications asks `hosts.HostContacts` | goes away with D4 |
| Booking ⇄ Payments | `booking.PaymentAuthorizations` | Payments asks `booking.TripQuotes` | both need a live answer at checkout |

Important: the obvious fix, and the one review v2 P2-1 suggested, is wrong here. Letting Booking listen to
`TripInspectionCompleted`, or Hosts to `PayoutAccountReady`, makes a **module cycle**: Inspections already depends on
Booking's root (it implements `booking.TripInspections`) and Balances on Hosts' root (it implements
`hosts.PayoutReadiness`), and Spring Modulith counts event types as dependencies. The inverted port exists precisely so
the upstream module never sees the downstream one.

Fix: remove the *other* direction instead. The downstream module already depends on the upstream's events, so it can
keep a local copy and stop asking:
- Inspections keeps a small `Trip` copy (dates, status, renter, host, check-out-from day) from Booking's events and
  stops calling `booking.Trips`.
- Balances keeps the payout contact it needs from Hosts' events and stops calling `hosts.HostContacts`.

Each pair then has exactly one synchronous direction, and it is the one the rules intend (an upstream asking through a
port it owns). Keep Booking ⇄ Payments at checkout and write the reason into `CONVENTIONS.md` §2 as a named exception.
Separately, cache or drop the `PayoutReadiness` call on every `GET /hosts/me` (`:280`): reading one's own profile
should not need Balances to be up.

### D4 (medium). A command port: `hosts.HostPhoneVerifier`

The rules say "queries only: a port never changes state". `HostPhoneVerifier.sendCode` sends an SMS and invalidates
earlier codes: it is a command, implemented in Notifications
(`notifications/infrastructure/verification/HostPhoneVerifierAdapter.java`). It is also not really a Notifications
concern: verifying a phone is a capability of the account context, and Notifications is supposed to be a stateless
listener.

Fix: move phone verification behind a technical port in Hosts' own infrastructure
(`hosts.infrastructure.verification`, on top of the Twilio Verify client), or put the Twilio Verify client in
`shared.infrastructure` as a technical library that Hosts (and later Renters) use. Either way Hosts no longer calls
another module to change state, and the Hosts ⇄ Notifications cycle disappears.

### D5 (medium). `CarCalendar` is an aggregate that only grows

`booking/domain/model/CarCalendar.java:107,117`: `reservations` and `blocks` are `@OneToMany(fetch = EAGER)`, and the
rules say children are never removed (`CONVENTIONS.md` §10). Every booking, accept, block and availability check loads every
reservation the car ever had. A car booked twice a week has ~100 rows a year, loaded on each search hit through
`ListingAvailability` and on every booking write, with optimistic-lock conflicts on the whole calendar.

The consistency boundary that matters is "future and current reservations of this car". Fix: keep history in the table
but map only what the invariant needs, e.g. `@SQLRestriction("active = true")` on the collection plus a nightly job
that marks reservations whose period has ended `active = false` (or a separate `archived` flag, so "released" and "past"
stay distinguishable). Same for blocks that ended. The no-overlap rule only ever looks forward, so nothing is lost.

### D6 (medium). The shared kernel owns a feature

`shared` is meant to be technical only and become a library. It now also holds the staff audit log as a feature: an
aggregate (`shared/audit/StaffAction.java`), a repository, a search with specifications, an application service
(`IStaffAuditLog`, `StaffAuditLogImpl`), a REST controller (`shared/api/StaffAuditLogController.java`) and its own
table (`audit.staff_actions`). After a split, every service records staff actions but only one can own that table and
endpoint; as a library, `shared` cannot own data.

Fix: keep the recording filter technical in `shared` (`StaffActionRecorder`), but make it publish a `StaffActionRecorded`
event (or call a tiny port) and move the table, search and controller into a module of their own (`staffaudit`) or into
Support. Also still open from v2 P2-5: `SecurityConfig` holds 46 `requestMatchers` for every module's URLs; let each
module contribute its own rules bean.

### D7 (low-medium). A domain decision in the Booking service

`booking/application/service/impl/BookingServiceImpl.java:86` branches on
`calendar.getTerms().bookingMode() == BookingMode.REQUEST` and then calls either `ensureBookable` + `placeRequest` or
`reserve` + `placeInstant`. Which kind of booking the car accepts is a rule of the calendar, not of the use case.
Fix: `CarCalendar.place(bookingId, renter, period, payment, delivery, now, policy)` returning the new `Booking`
(reserving only for instant bookings), so the service is load, call, save. While there: the Javadoc above `accept`
(`:100-103`) describes cancelling and belongs above `cancel`.

### D8 (low-medium). Support is becoming the "everything about trouble" context

`SupportCase.java` is 771 lines and knows other contexts' lifecycles by name: `openForClaim` (`:288`),
`claimProgressed` (`:309`), `raisePriorityForTrip` (`:449`), `requesterAccountChanged` (`:490`), 14 mentions of
claims. Support conforms to Claims, Booking, Payments and both account contexts at once (11 allowed dependencies, the
most of any module). It is still coherent today, but each new feature adds a method named after another context.

Fix when it next grows: give `SupportCase` one generic way to follow something outside (`followExternal(Subject,
line)`, with `Subject` = kind + id) and keep the claim-, trip- and account-specific wording in Support's listeners. If
trust and safety (suspensions, appeals, `RequesterStanding`) keeps growing, that is a candidate context of its own.

### D9 (low). Two aggregates that are really one

`Conversation` + `Message` and `SupportCase` + `CaseEntry` are separate roots but are always saved together under a
pessimistic lock (`CONVENTIONS.md` §8, documented exceptions). The consistency boundary is the conversation or case; the
child is split out only so the collection isn't loaded. That is a fine performance choice, but name it as such in
§8 ("child entity stored as its own root for size") instead of listing it as an exception to "one aggregate per
transaction", so the rule keeps its meaning.

### D10 (low). Ubiquitous-language slips

- `Listing.setGoals` (`:282`), `setMonthlySharingTarget` (`:290`), `setAvailability` (`:296`),
  `SupportCase.setStatusByAgent` (`:539`): `set...` verbs in aggregates whose other methods speak the business
  language. Suggested: `chooseSharingGoals`, `targetMonthlySharing`, `offerAvailability`, `moveToStatus`.
- `Listing` (780 lines) mixes the listing wizard (sharing goals, car usage, monthly target, safety acknowledgement)
  with the live listing (price, delivery, removal, pause). Watch it; if the wizard grows, a `ListingDraft` that
  publishes into `Listing` is the natural split.
- Role refusals in mappers (`support/application/mapper/SupportDtoMapper.java:187-198`,
  `messaging/application/mapper/MessagingDtoMapper.java:126-130`) contradict "mappers contain no logic"; they are
  security checks and belong in `SecurityConfig` or the service.

### D11 (low). Contract and split details

- `claims.ClaimPayment` (14 fields, half of them "claims v3") grows with every Payments collection feature, so the
  Claims ⇄ Payments contract churns. Consider trimming it to what Claims' own screens need, or let the frontend read
  collection details from Payments directly.
- `booking/application/service/ICarCalendarService.java` still extends `listing.ListingAvailability` (v2 P3-1). Use
  a dedicated adapter, like Payments' `PaymentAuthorizationsForBooking`, so Booking's internal interface doesn't have
  to change when Listing's port does. Port implementations sit in two places (`application/service/impl/...Impl`
  vs `infrastructure/<caller>/...For<Caller>`); pick one in `CONVENTIONS.md`.
- Flyway uses one history table and global version numbers across all module folders. Fine now; extracting a module
  will need its own baseline. Note it in the split plan.
- Events build `eventId`/`occurredAt` with `UUID.randomUUID()` / `Instant.now()` in static factories, while aggregates
  use an injected `Clock`. Harmless, but `occurredAt` ignores the clock used for the business time.

## 5. Still open from review v2 (outside pure DDD, but they affect the model's correctness)

- **P1-1** failed event publications are retried only on restart (no `IncompleteEventPublications` resubmission job
  found in `src/main`). Local copies (D2, D3) depend on events arriving, so this matters more as they grow.
- **P1-2** dev shortcuts are still defaults: `LICENSE_AUTO_VERIFY:true` (`application.yml:173`),
  `SAME_DAY_BOOKING:true` (`:193`), and 8 `matchIfMissing = true` fakes.
- **P2-3** `@Query` and native SQL in `balances` and `payments` domain repositories.
- **P2-4** `TripPaymentServiceImpl` has grown from 446 to 463 lines.

## 6. Suggested order

1. **D1** startup module check (one small branch, an hour).
2. **D2** rental eligibility decided in Booking (overdue-claims answer through Booking's own port).
3. **D3 + D4** remove the two-way calls: Inspections and Balances keep local copies from upstream events instead of
   asking back; phone verification into Hosts or a technical library. Write the Booking ⇄ Payments exception into `CONVENTIONS.md` §2.
4. **D5** bound `CarCalendar` before real data arrives.
5. **D6** move the staff audit log out of `shared`; per-module security rules.
6. **D7-D11** when touching those files; update `CONVENTIONS.md` §2, §8 and §11 with the decisions as a versioned change.
