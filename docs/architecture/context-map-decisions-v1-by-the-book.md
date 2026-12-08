# Context map decisions v1: the two-way pairs, decided by the book

Date: 2026-12-08. Follows `architecture-review-v3-ddd-fresh-eyes.md` (section D3/D4). Decided with Evans' strategic
design patterns as the rule (DDD Reference 2015: upstream/downstream, Customer/Supplier, Open-host Service, Published
Language, Partnership, Generic Subdomain), and checked against Spring Modulith's "no cycles" verification and Marko's
split-readiness rules. No code changed yet.

## The rule we apply

Evans: in an upstream/downstream relationship "the 'upstream' group's actions affect project success of the
'downstream' group, but the actions of the downstream do not significantly affect projects upstream." So for every pair
we name one upstream. The downstream learns the upstream's facts through its Open-host Service and Published Language
(our events and root records). The upstream may only reach the downstream through an interface it owns itself (our
inverted port), so it never depends on the downstream. Where neither side can be upstream, Evans names it a
Partnership, and we write it down as one.

## Decisions

| Pair | Relationship (Evans) | Upstream | What changes |
|---|---|---|---|
| Booking ⇄ Inspections | Customer/Supplier | **Booking** | Inspections keeps a local `Trip` copy from Booking's events (`BookingConfirmed`, `TripStarted`, `EarlyReturnAccepted`, `TripEndedEarly`, `BookingCancelled`, `BookingCompleted`) and stops calling `booking.Trips`. Booking keeps its own port `booking.TripInspections`. |
| Hosts ⇄ Balances | Customer/Supplier | **Hosts** | Balances keeps the host contact it needs from Hosts' events (`HostRegistered`, `HostEmailChanged`, `HostPublicProfileChanged`, ...) and stops calling `hosts.HostContacts`. Hosts keeps `hosts.PayoutReadiness`, but `GET /hosts/me` stops calling it on every read. |
| Hosts ⇄ Notifications | Hosts uses a **Generic Subdomain** | n/a | Phone verification is a generic capability, not part of Notifications. Move it out (technical library in `shared.infrastructure`, or its own module that depends on nothing). Then `hosts.HostPhoneVerifier`, a command port that breaks our "ports are queries" rule, goes away, and the pair disappears. |
| Booking ⇄ Payments | **Partnership** | neither | Checkout really needs both live answers (Booking's price, Payments' card hold), and the two contexts succeed or fail together there. Keep both calls and record the Partnership with its reason in `CONVENTIONS.md` §2 and on the context map diagram. |

## Why not the other way round

- Booking and Hosts are the core: they own the trip and the account, and many contexts depend on them. Inspections
  and Balances serve them, so they are downstream.
- Making the upstream listen to the downstream's events (review v2 P2-1) turns both into each other's upstream. Spring
  Modulith counts an event listener as a dependency (`DependencyType.EVENT_LISTENER`) and `verify()` requires the module
  graph to be acyclic, so it would fail.
- Vernon (IDDD ch. 13) treats copying data across contexts as a trade-off to manage, not a default. These two copies
  are small, filled only from events the upstream already publishes, and each removes a runtime dependency, so they
  are worth it.

## Sources

- Evans, DDD Reference (2015): https://domainlanguage.com/wp-content/uploads/2016/05/DDD_Reference_2015-03.pdf
- Spring Modulith `DependencyType`: https://docs.spring.io/spring-modulith/docs/0.3.0/api/org/springframework/modulith/core/DependencyType.html
- Spring Modulith verification: https://docs.spring.io/spring-modulith/reference/verification.html
- Vernon, IDDD ch. 13: https://www.oreilly.com/library/view/implementing-domain-driven-design/9780133039900/ch13lev1sec4.html
