# Microservices grouping v1, by the book

Date: 8 December 2026. Status: proposal. Nothing is split yet, and nothing in this document asks for a split now.

Question asked: "How would you group the contexts into microservices if that is the next step?"

Drawn from: `docs/diagrams/11-context-map-v6-by-the-book` and `18-event-flows-v6-by-the-book`
(main at `66dfdc6`, after the context map decisions and the security deposit).
Diagram: `docs/diagrams/19-microservices-grouping-v1-by-the-book`.

## What the books say

Checked online on 8 December 2026:

- **Vernon** (InfoQ, 2016) sizes a microservice by its bounded context, "determined in size by the ubiquitous language".
  His default is "one service per bounded context", and "one service and one bounded context should be one deployable unit".
  [InfoQ](https://www.infoq.com/news/2016/07/microservices-ddd-vernon)
- **Microsoft's microservice boundaries guide** (written from a DDD point of view) has three relevant points:
  - A service "shouldn't span more than one bounded context", but it may hold several.
  - It gives these checks: "no chatty calls between services", no "interdependencies that require two or more services to be deployed together", and each service "small enough that it can be built by a small team working independently".
  - "When in doubt, start with more coarse-grained microservices", because splitting a service later is easier than moving functionality across several.

  [Microsoft Learn](https://learn.microsoft.com/en-us/azure/architecture/microservices/microservice-boundaries)
- **Newman, Building Microservices, chapter 5**:
  - Bounded contexts "make excellent seams", and the database is "the mother of all tangled dependencies".
  - The reasons to pull a seam out are pace of change, team structure, security and technology.
  - Pull out "the seam that is least depended on" first, and "split out the schema but keep the service together" before splitting the code.

  [Thoughtworks PDF](https://www.thoughtworks.com/content/dam/thoughtworks/documents/books/bk_building-microservices-chapter-5_en.pdf)
- **Newman, Monolith to Microservices** (InfoQ summary):
  - Take "an incremental approach to decomposition", starting from "What problems are you trying to solve?".
  - "Sharing databases causes coupling issues, and should always be avoided."

  [InfoQ](https://www.infoq.com/news/2020/05/monolith-decomposition-newman/)
- **Dehghani, How to break a Monolith into Microservices** (martinfowler.com):
  - "Start with capabilities that are fairly decoupled from the monolith."
  - Extract the capability with the fewest dependencies back to the monolith first.
  - Move the data with the capability: "without decoupling the data, the architecture is not microservices".
  - Decouple what changes often and matters to the business.

  [martinfowler.com](https://www.martinfowler.com/articles/break-monolith-into-microservices.html)
- **Team Topologies** (Fowler's summary): a stream-aligned team owns "a single business capability", and the main limit is the team's cognitive load. Conway's law is used on purpose. [martinfowler.com](https://martinfowler.com/bliki/TeamTopologies.html)

From memory (paraphrased, not re-checked today):

- Evans, *Domain-Driven Design* (2003): a Partnership is two contexts whose teams succeed or fail together and plan their releases together.
- Evans: a bounded context's boundary often follows team organization.
- Fowler's *MonolithFirst*: split a working monolith only once the boundaries are proven.
- Spring Modulith can externalize events to Kafka, AMQP or JMS (`@Externalized`). That is the mechanism the first extraction would test.

## The rule used for grouping

Three things follow from the books and this codebase:

1. **One context never spans two services.** A service may hold several contexts, and each keeps its own schema (Vernon, Microsoft).
2. **Groups must be convex.** If two contexts share a service, so must every context on any dependency path between them. Otherwise service A depends on B and B depends on A again, which is the distributed monolith the project rules forbid.
3. **Prefer coarse services.** Microsoft's "when in doubt, coarse" applies because there is one developer today (Team Topologies: cognitive load). Split a context out only for a named reason: scaling, security, runtime, or a different pace of change (Newman).

Rule 2 decides the biggest group. The module dependencies on main run Booking → Trip inspections → Damage claims → Payments:

- Inspections keeps a copy of Booking's trips.
- Claims asks Inspections' `TripDamages`.
- Payments implements Claims' `ClaimPayments`.

Booking ⇄ Payments is the one Partnership, and checkout needs both at once (`PaymentAuthorizations`, `TripDeposits`, `TripQuotes`). So keeping Booking and Payments together pulls all four contexts into one service.

## The eight services

| # | Service | Contexts | Why together, why apart |
|---|---------|----------|------------------------|
| – | **Trips** (stays as the core) | Booking, Payments, Trip inspections, Damage claims | The Partnership and the convex path above. Checkout and claim payment stay in-process. One stream-aligned team. It is what remains of the monolith. |
| 1 | **Notifications** | Notifications | A pure consumer with no tables, and nothing depends on it. Extracting it proves the broker first. |
| 2 | **Media** | Media | Depends on nothing; six contexts consume its two events. CPU-heavy image processing scales on its own. |
| 3 | **Community** | Messaging, Reviews | Both only follow Booking, and nothing depends on them. WebSocket chat has its own runtime and scaling. Reviews needs its own trip copy first (D4). |
| 4 | **Support** | Support | Staff-only users (realm staff) and a different release rhythm. A leaf that listens to Trips, Payouts and Accounts. |
| 5 | **Host payouts** | Balances | Money: isolated for security and audit (Newman's security seam). It only listens, and already keeps its own `PayoutHost` (v6 decision 2). |
| 6 | **Catalog** | Listing, Favourites, Vehicle catalog | Favourites only follows Listing, and Vehicle catalog only serves the listing wizard. Search is read-heavy, so it scales apart from bookings. |
| 7 | **Accounts** | Renters, Hosts | Most upstream and changes least. Both wrap Keycloak's Admin API the same way. Their two schemas stay separate inside one service. |

Keycloak stays external. The shared kernel (security, base entity, small value objects) becomes a library.

## Extraction order

The numbers in the table are the order. It follows Newman's "least depended on first" and Dehghani's "edge first, decoupled first":

- Notifications and Media come first. They are the two ends of the dependency graph, so moving them tests the broker and the event contracts without moving money or core data.
- Community and Support follow: downstream leaves that need only local copies.
- Host payouts comes once the broker is proven, because it holds money.
- Catalog and Accounts come last: they are upstream, so every other service depends on their events.
- Trips is what is left.

None of this should start until there is a reason: a scaling problem, a second team, or a security requirement (Newman, Fowler).

## Open decisions before any split

These are the synchronous calls that would cross a service line. Each needs a decision before the service on either side moves.

- **D1. Contacts lookups.** `RenterContacts`, `HostContacts` and `AgentContacts` are in-process calls today. Notifications, Messaging, Reviews, Damage claims and Support use them.
  - Recommended: give each consumer its own copy from the account events, like Balances' `PayoutHost`.
- **D2. Search with dates.** Listing's search asks Booking which cars are taken (`ListingAvailability`). With Catalog and Trips apart, that becomes a call on every dated search.
  - Recommended: one batched HTTP call that falls back to "no date filter" if Trips is down.
  - Alternative: move Listing into Trips and accept a bigger core service.
  - A copy of Booking's dates inside Listing is not an option: it would make Catalog and Trips depend on each other.
- **D3. Payout readiness.** Hosts asks Balances whether payouts are ready (`PayoutReadiness`), but only while a host onboards.
  - Recommended: keep it as one HTTP call. It is off the hot path, and a copy would again create a two-way dependency.
- **D4. Booking's OHS `Trips` from outside Trips.** Support uses it, and so does Reviews: for trips that ended before Reviews existed, and to check that a host asking for a renter's reviews hosts that renter.
  - Recommended: both keep their own copy of the trips they need, filled from Booking's events, with a one-time backfill before they move.

## What this changes now

Nothing in the code. While the app stays a modular monolith, these habits keep this grouping possible:

- Do not add synchronous calls across the eight service lines without listing them here.
- Keep one schema per context.
- Treat `@NamedInterface("events")` packages as the future message contracts.
