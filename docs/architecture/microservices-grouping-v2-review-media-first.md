# Microservices grouping v2: an independent review (same eight services, Media first)

Date: 8 December 2026. Status: review of `microservices-grouping-v1-by-the-book.md`. Nothing is split, and nothing here
asks for a split now. v1 is unchanged; this file only adds to it.

Question asked: "Use the books and research again whether you would move it like that."

Checked against: `main` at `14d3e91`, the v6 context map (`11-context-map-v6-by-the-book`), the event flows
(`18-event-flows-v6-by-the-book`) and the code itself: every cross-module `import` in `src/main/java/com/carsharing`
and every port interface at a module root.
Diagram: `docs/diagrams/19-microservices-grouping-v2-review-media-first`.

## Verdict

**Yes, I would group it like that.** The eight services hold up against the books and against the code. I checked
each of the challenges below and none of them moves a context to another service.

**I would not extract them in that order.** Notifications first does not survive a look at the code: it is not a
pure consumer. It makes three synchronous lookups on every message and listens to 53 event types from eight
contexts. Media is the real first candidate.

What I would change:

1. **Order.** Media first. Then a "step 0" inside the monolith: contact copies (D1) and a broker. Only then
   Notifications, Community and Support.
2. **The rule behind Trips.** v1 builds its "convex group" rule on compile-time module dependencies. A service
   boundary should be judged on runtime calls, which run the other way through every inverted port. The rule
   still keeps Booking, Payments, Trip inspections and Damage claims together. It does so for a stronger reason:
   all three pairs inside Trips call each other in both directions on a write path. The same check shows two
   two-way pairs that do cross a service line (Catalog ⇄ Trips, Accounts ⇄ Payouts). Both are tolerable,
   because the call that crosses is a read off the critical path.
3. **Host payouts' reason.** v1 says Balances is isolated "for security". But Balances and Payments read the same
   `STRIPE_SECRET_KEY` (`application.yml`, `app.payments.stripe` and `app.balances.stripe`). Splitting them does
   not shrink who holds the key. The honest reason is ledger and audit isolation. Make it an extraction that
   needs a named driver, not a default step.
4. **Two prerequisites v1 does not list.** Messaging keeps presence and realtime tickets in memory
   (`InMemoryPresenceTracker`, `InMemoryRealtimeTickets`), so Community cannot run two instances yet (new D5).
   The events need a broker and versioned contracts before anything moves (new D6).
5. **Eight is a ceiling, not a target.** With one developer, the books say to split only on a named reason.
   Today that realistically means Media and possibly Community. The other six seams are worth keeping clean.
   They are not worth running as separate deployables yet.

## What the sources say

Checked online on 8 December 2026 unless marked otherwise. Quotes are exact; the rest is paraphrase.

**Newman**
- *Monolith to Microservices*, InfoQ summary of his talk: start from "What problems are you trying to solve? And
  what does your current architecture not let you do?". Take "an incremental approach to decomposition". He warns
  against "the worst of the monoliths, the distributed monolith", which the article explains as one where
  "everything has to be deployed at the same time".
  [InfoQ](https://www.infoq.com/news/2020/05/monolith-decomposition-newman/)
- The book's chapter 2 preview: "Microservices are not the goal." Also: "Adopting a microservice architecture
  should be a conscious decision, one based on rational decision-making."
  [O'Reilly ch. 2](https://www.oreilly.com/library/view/monolith-to-microservices/9781492047834/ch02.html)
- *Building Microservices*, chapter 5 (already quoted in v1): bounded contexts "make excellent seams". Split for
  pace of change, team structure, security and technology. Split the schema before the code.
  [Thoughtworks PDF](https://www.thoughtworks.com/content/dam/thoughtworks/documents/books/bk_building-microservices-chapter-5_en.pdf)
- From memory, not re-checked: in *Monolith to Microservices* ch. 2 Newman plots candidate contexts on two axes,
  ease of extraction and benefit. He suggests starting with something easy to learn on, then moving toward
  what brings benefit.

**Evans and Vernon (contexts vs deployment units)**
- Vernon: model a microservice "in a bounded context determined in size by the ubiquitous language". Start "with
  one service per bounded context", and "one service and one bounded context should be one deployable unit".
  [InfoQ 2016](https://www.infoq.com/news/2016/07/microservices-ddd-vernon)
- Evans (InfoQ report of his DDD Europe 2019 talk; the reporter's paraphrase): "many believe that a microservice is a
  bounded context, but he thinks that's an oversimplification". One of his kinds of context is a "cluster of
  codesigned services". That is a good name for what Trips is: four contexts designed and released together.
  [InfoQ 2019](https://www.infoq.com/news/2019/06/bounded-context-eric-evans)
- Evans, DDD Reference (2015), as used in `context-map-decisions-v1`: a Partnership is two contexts that succeed or
  fail together and coordinate their releases.
  [DDD Reference PDF](https://domainlanguage.com/wp-content/uploads/2016/05/DDD_Reference_2015-03.pdf)
- Vernon and Evans disagree here, and the project should know it. Vernon's default (one context, one deployable)
  would give fifteen services. Evans and Microsoft both allow several contexts per service. v1 follows Microsoft,
  and so do I, because of the team size.

**Richardson (microservices.io)**
- Saga: "Implement each business transaction that spans multiple services as a saga", "a reliably coordinated
  sequence of local transactions". Choreography means "each local transaction publishes domain events that trigger
  local transactions in other services". Orchestration means "an orchestrator (object) tells the participants what
  local transactions to execute".
- The costs he lists: "Lack of automatic rollback - a developer must design compensating transactions". "Lack of
  isolation (the 'I' in ACID)". And "a service must atomically update its database *and* publish a message/event".
  [microservices.io, Saga](https://microservices.io/patterns/data/saga.html)

**Fowler and Dehghani (martinfowler.com)**
- *MonolithFirst*: "even experienced architects working in familiar domains have great difficulty getting boundaries
  right at the beginning". "Any refactoring of functionality between services is much harder than it is in a
  monolith". The common path is to "gradually peel off microservices at the edges".
  [Fowler](https://www.martinfowler.com/bliki/MonolithFirst.html)
- Dehghani, *How to break a Monolith into Microservices*:
  - "the delivery teams need to minimize the dependencies of newly formed microservices to the monolith".
    A dependency from the monolith to the new service "is a desired dependency direction as it does not slow
    down the pace of change for new services".
  - "Start with capabilities that are fairly decoupled from the monolith".
  - "Start with larger services around a logical domain concept", and "break the service down into multiple
    services when the teams are operationally ready".
  - "Decouple parts of the code that are continuously undergoing change".
  - "without decoupling the data, the architecture is not microservices".

  [martinfowler.com](https://www.martinfowler.com/articles/break-monolith-into-microservices.html)
- From memory, not re-checked: Fowler's *StranglerFigApplication* replaces a system piece by piece while the old one
  keeps running. Here, each extraction routes one context's endpoints and events to the new service while the
  monolith keeps the rest.

**Team Topologies (Fowler's summary)**
- A stream-aligned team is "responsible for software for a single business capability". The model is "designed
  explicitly recognizing the influence of Conways Law". Collaboration mode "is a more intensive partnership form of
  interaction".
  [martinfowler.com](https://martinfowler.com/bliki/TeamTopologies.html)
- From memory, not re-checked: the book treats team cognitive load as the limit on how much software a team can own,
  and says a team can own several services but a service should not be split across teams.

**Microsoft, microservice boundaries** (quoted in v1, not re-fetched): "no chatty calls between services". Avoid
interdependencies "that require two or more services to be deployed together". "When in doubt, start with more
coarse-grained microservices".
[Microsoft Learn](https://learn.microsoft.com/en-us/azure/architecture/microservices/microservice-boundaries)

**Spring Modulith**: `@Externalized` on an event type selects it for publication to a broker (Kafka, AMQP, JMS and
others). The event publication registry keeps the entry until the send succeeds, so it acts as the outbox.
[spring.io blog, 2023](https://spring.io/blog/2023/09/22/simplified-event-externalization-with-spring-modulith)

## What the code actually does

### Runtime calls run against the compile-time arrows

Every synchronous port on `main`, with the direction the call travels at runtime:

| Port | Owned by | Implemented by | Runtime call | When |
|---|---|---|---|---|
| `PaymentAuthorizations` | Booking | Payments | Booking → Payments | placing a booking (`BookingServiceImpl:264`) |
| `TripDeposits` | Booking | Payments | Booking → Payments | starting a trip (`BookingServiceImpl:138`) |
| `TripQuotes` (OHS) | Booking | Booking | Payments → Booking | placing the card hold (`TripPaymentServiceImpl:120`) |
| `TripInspections` | Booking | Trip inspections | Booking → Inspections | starting and ending a trip (`BookingServiceImpl:137,145`) |
| `TripDamages` (OHS) | Trip inspections | Trip inspections | Claims → Inspections | filing a claim |
| `ClaimPayments` | Claims | Payments | Claims → Payments | showing a claim's payment |
| `Trips` (OHS) | Booking | Booking | Claims, Reviews, Support → Booking | reads |
| `ListingAvailability` | Listing | Booking | Listing → Booking | every search with dates |
| `ListedCars` (OHS) | Listing | Listing | Favourites, Support → Listing | first save; case view |
| `PayoutReadiness` | Hosts | Balances | Hosts → Balances | host onboarding only |
| `RenterContacts`, `HostContacts` (OHS) | Renters, Hosts | same | Claims, Messaging, Notifications, Reviews, Support → Accounts | every message, every notification |
| `AgentContacts` (OHS) | Support | Support | Notifications → Support | support notifications |

The four inverted ports (the first two rows, plus `TripInspections`, `ListingAvailability` and `PayoutReadiness`)
point one way in the module graph and the other way on the wire. Spring Modulith's acyclic check is the right rule
for modules, and it passes. Across services, though, a pair is coupled in both directions at runtime when one side
calls the other and also listens to its events. That is what this check has to look at.

### The two-way pairs

| Pair | Calls | Events | Path | Verdict |
|---|---|---|---|---|
| Booking ⇄ Payments | both ways (3 ports) | Payments follows 7 booking events | checkout, trip start | **same service** |
| Booking ⇄ Trip inspections | Booking → Inspections | Inspections follows 6 booking events | trip start and end | **same service** |
| Claims ⇄ Payments | Claims → Payments | Payments follows 4 claim events | claim payment | **same service** |
| Listing ⇄ Booking | Listing → Booking | Booking follows 8 listing events | search (a read) | may cross, with a fallback (D2) |
| Hosts ⇄ Balances | Hosts → Balances | Balances follows 2 host events | onboarding (a read) | may cross (D3) |

The rule I would write into the doc instead of v1's convexity rule: **two contexts that call each other on a write
path, or that call one way and listen the other way on a write path, stay in one service**. Where the call that
crosses is a read that can degrade (search without date filtering) or happen rarely (onboarding), the pair may be
split. This is Microsoft's "deployed together" test and Newman's distributed-monolith warning, applied to the actual
calls. Inside Trips, all three pairs are on write paths. Across service lines, both pairs are reads. So the grouping
passes.

### Notifications is not a pure consumer

- `notifications` imports `RenterContacts`, `HostContacts` and `AgentContacts` and asks them for every email and text.
- It follows 53 distinct event types, from Booking, Renters, Hosts, Listing, Payments, Claims, Reviews and Support.
  That is about half of the roughly 100 event types the app publishes.
- Extracted first, it would turn three in-process calls into HTTP on every message. It would also put half of all
  event contracts on the broker in the first step. That is the opposite of Dehghani's "minimize the dependencies of
  newly formed microservices to the monolith".

### Media is the only context with no dependency back to the monolith

`media` imports nothing from any other module. Six contexts follow its two events (`ImageProcessed`,
`ImageRejected`): Hosts, Listing, Inspections, Claims, Messaging and Support. Those are dependencies *from* the
monolith *to* the new service, which Dehghani calls "a desired dependency direction". It has one table (`Image`),
its own storage (S3/MinIO) and a CPU-heavy job. It is both the easiest extraction and one with a real benefit
(scaling image processing on its own).

## The challenges, one by one

### Should Payments leave Trips, with a saga?

Not now. I would keep it inside. Here is what a saga would mean for this checkout:

- Today the flow is: Payments asks Booking for the price (`TripQuotes`), places the card hold, and Stripe may
  answer `requires_action` (3-D Secure, `StripePaymentGateway:485`), so the renter's browser must finish it.
  Booking then accepts the booking only with that hold (`PaymentAuthorizations`). At trip start, Booking asks
  `TripDeposits`.
- As a choreographed saga (Richardson), Booking would create a `PAYMENT_PENDING` booking and publish an event.
  Payments would authorize and publish `TripPaymentAuthorized` or `TripPaymentFailed`, and Booking would confirm
  or cancel. That needs Booking to listen to Payments while Payments listens to Booking. That is a module cycle,
  which `verify()` rejects inside the monolith. An orchestrated saga avoids the cycle but adds command and reply
  channels.
- Either way the costs are Richardson's: compensations (void the hold when the booking fails, release a booking
  whose hold failed) and no isolation (the car's dates are open while payment is pending). There is also one this
  domain adds: 3-D Secure needs the renter present, so the "async" step is still a synchronous step in the
  browser.
- What would justify it: a payments team (Team Topologies: two teams, two services), a PCI scope you want to
  shrink, or a second payment provider. None exists today. If one appears, Payments is the first context to
  split *out of* Trips. Use an orchestrated saga with Booking as orchestrator, so the module graph stays acyclic.

### Are Trip inspections or Damage claims better elsewhere?

- **Trip inspections**: no. Booking will not start or end a trip without asking it (`TripInspections`), and it keeps
  a trip copy from six booking events. Outside Trips, every trip start and end would make a network call.
- **Damage claims**: the tempting move is into Support, because staff decide claims (`StaffClaimController`) and
  Support already follows every claim event. I would not. Claims calls `Trips`, `TripDamages` and `ClaimPayments`,
  so all three of its synchronous calls land in Trips, and Payments follows its four events to collect the money.
  Moving it would make Support ⇄ Trips two-way on the claim-payment write path. Claims stays with the money it
  moves.

### Too many services, or too few?

- **Not too few.** No group holds contexts with different reasons to change *and* different runtime needs. The
  one borderline case is Community. Messaging (WebSocket, presence) and Reviews (low traffic) share no data. They
  belong together only because both follow Booking and nothing depends on them. That is a fine reason for one
  coarse service (Microsoft, Dehghani "macro first"). Reviews can be split from Messaging later at no cost.
- **Too many to run today.** There is one developer. Newman: "Microservices are not the goal". Team Topologies:
  one team, one cognitive budget. By the books, the first split needs a named problem, and today there is not one.
  I would treat the eight as a map of seams to keep clean, extract Media when image processing or storage needs
  its own scaling, and stop there until a second reason appears.
- **Host payouts** is the weakest of the eight. Its security argument does not hold (same Stripe key as Payments).
  What remains is audit and ledger isolation plus nightly batch jobs (payout and reconciliation crons). Keep the
  seam. Extract it only for that reason.

### Is the order right?

Not quite. The steps I would take:

| Step | What | Why first or later |
|---|---|---|
| 0 | Inside the monolith: externalize events with `@Externalized` behind a broker. Version the `events` packages as published language. Do D1 (contact copies, including agents) | Every later step needs both. Newman: data first, then code |
| 1 | **Media** | No dependency back to the monolith; two event contracts; real scaling benefit |
| 2 | **Notifications** | Easy once D1 removes its three lookups; a pure leaf that tests the broker at volume |
| 3 | **Community** | After D5 (presence and tickets in a shared store) and D4 (Reviews' trip copy) |
| 4 | **Support** | After D4 (its own trip copy) and D1. `ListedCars` stays as a read call |
| 5 | **Host payouts**, only with an audit or compliance driver | Money; only listens; one onboarding read (D3) |
| 6 | **Catalog** | Search scaling; needs D2 |
| 7 | **Accounts** | Most upstream; every other service follows its events |
| – | **Trips** stays. If a payments driver appears, Payments is the one context that may leave it, via an orchestrated saga | |

Dehghani's other rule is to decouple what changes most. In this app that is Trips, and the order above never
reaches it. That is deliberate: the extractions above teach the mechanics on low-risk edges. The core stays in one
place, where it is easiest to change. That is Fowler's MonolithFirst argument.

## Open decisions (v1's D1 to D4 stand; two added)

- **D1. Contacts lookups.** As v1, plus `AgentContacts` (Notifications asks Support). This is now step 0, not a
  per-service task, because it blocks Notifications, Community, Support and Claims alike.
- **D2. Search with dates.** As v1: one batched call with a "no date filter" fallback.
- **D3. Payout readiness.** As v1: one call, onboarding only.
- **D4. Trip copies for Reviews and Support.** As v1.
- **D5 (new). Messaging presence.** `InMemoryPresenceTracker` and `InMemoryRealtimeTickets` hold state in one JVM.
  Before Community runs more than one instance, move them to a shared store (Redis) or use sticky sessions.
- **D6 (new). Broker and contracts.** Choose the broker. Mark the events to publish with `@Externalized`. Agree on
  how an event's shape may change (add fields only, or versioned topics). Without this, every event change becomes a
  lockstep deployment, which is Newman's distributed monolith.

## What this changes now

Nothing in the code. The habits in v1 still hold. One more is worth adding to `CONVENTIONS.md` when Marko agrees: a new
synchronous port across a future service line gets a row in the runtime table above. Note which way the call runs
on the wire, not only which way the import points.
