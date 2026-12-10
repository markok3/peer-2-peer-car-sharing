# Migration step 12, v6: business metrics and the Business dashboard

v4 gave the services technical metrics (HTTP, JVM, database pool, Kafka listeners, circuit breakers) and four Grafana
dashboards. They tell whether the system is healthy, not what happens in the business. Marko (2026-12-10): "do that
business metrics such as bookings created or cancelled, failed payments and extra-km charges".

## Decision

- **Counted from domain events, in the module that owns them.** Every business fact already is a domain event
  (`BookingCancelled`, `TripPaymentFailed`, `MileageChargeOpened`, ...). Each module gets one small class in
  `<module>/infrastructure/metrics` that listens to its own events and counts them; aggregates and application services
  don't change. A module counts only its own events, so an event that also reaches other services over Kafka is
  counted once.
- **`@TransactionalEventListener(phase = BEFORE_COMMIT, fallbackExecution = true)`**, not
  `@ApplicationModuleListener`: Spring Modulith stores a publication in `event_publication` for every `AFTER_COMMIT`
  listener; a counter needs no outbox and no retries. Counting just before the commit leaves out rolled-back changes
  (only a commit that fails at the very end would be counted).
- **One technical helper, `shared.infrastructure.observability.BusinessMetrics`** (platform library): counters, amounts
  in the currency's main unit (from minor units with `java.util.Currency`), distribution summaries, and `start(...)`
  to register a counter at 0 so the dashboard shows 0 instead of "No data". It knows nothing about bookings.
- **Low-cardinality tags only:** an event name and one fixed detail (who cancelled, a decline reason, an outcome, the
  currency). Never ids, names or free text. A tag that does not apply is `none` (Prometheus needs the same tag keys
  on every series of a meter).
- No new library, no business-metrics service, no database queries: the dashboard is Prometheus over the counters.

## Meters (Prometheus names)

| Meter | Tags | Owner |
|---|---|---|
| `carsharing_bookings_total` | `event` requested, confirmed, declined, expired, cancelled, started, completed, ended_early; `detail` instant / host_accepted, decline reason, cancelling party | booking |
| `carsharing_bookings_value_total` | `event` requested, confirmed; `currency` | booking |
| `carsharing_trips_distance_km` (summary) | `kind` driven, extra | booking |
| `carsharing_trip_payments_total` / `_amount_total` | `event` authorized, captured, failed, voided, refunded, refund_failed, disputed, dispute_closed | payments |
| `carsharing_security_deposits_total` / `_amount_total` | `event` held, released, kept_for_claim, captured, applied, refunded, lapsed, renewal_failed | payments |
| `carsharing_mileage_charges_total` / `_amount_total` | `event` opened, paid, failed, disputed, dispute_decided, refunded, refund_failed; `detail` automatic / renter_pays, dispute outcome | payments |
| `carsharing_claim_charges_total` / `_amount_total` | `event` paid, reminded, overdue, auto_charge_failed, escalated, covered_by_platform; `detail` | payments |
| `carsharing_payment_methods_total` | `event` added, removed | payments |
| `carsharing_damage_claims_total` / `_amount_total` | `event` filed, answered, decided, withdrawn; `detail` answer or outcome | claims |
| `carsharing_payouts_total`, `carsharing_payouts_amount_total`, `carsharing_host_earnings_total` | `event` | balances |
| `carsharing_accounts_total` | `role` renter, host; `event` registered, activated, suspended, terminated, reinstated, closed | renters, hosts |
| `carsharing_driver_licenses_total` | `event` verified, retry_needed | renters |
| `carsharing_listings_total` | `event` listed, paused, delisted, removed, restored | listing |
| `carsharing_reviews_total` | `event` submitted, removed, published; `side` car, renter | reviews |
| `carsharing_messages_total`, `carsharing_conversations_total` | `sender`; `event` | messaging |
| `carsharing_support_cases_total`, `carsharing_support_replies_total` | `event` opened, solved, overdue; `origin` | support |

Every meter also carries `application` (v4).

## Dashboard

"Carsharing / Business" (`charts/carsharing-monitoring/dashboards/carsharing-business.json` in the gitops repository,
last 24 hours by default): totals for the selected range (new bookings, confirmed, cancelled, completed trips, money
captured, failed payments), then rows for bookings (flow, cancellations by who, instant or accepted, declines,
acceptance and cancellation rates, booking value), money (trip payments, captured and refunded, failures and
disputes, deposits, payouts), extra kilometres (charges, money, dispute outcomes, km per trip), damage claims,
accounts and listings, community and support.

## Limits

- Counters live in each pod and start at 0 when it starts; `increase()` over a range handles restarts, but the
  history is Prometheus's (3 days locally). Long-term business reporting belongs in a database or a warehouse, not
  in metrics.
- Several replicas of a service each count their own share; the dashboard sums them.
- These are counts of events, not reconciled figures: money truth stays in Balances' ledger.
