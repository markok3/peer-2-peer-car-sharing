# Payments, v3 plan: checked against Stripe's current docs

Status: plan, building starts now. Written 2026-12-07.
Earlier versions: `payments-v1-plan.md` and `payments-v2-plan-host-balances.md` (both kept as they are).
v3 keeps v2's shape (a renter-side `payments` module and a host-side `balances` module with a double-entry ledger)
and fixes what did not match Stripe's documentation as of 2026-12-07.

## 0. What changed since v2, and why

| # | v2 said | v3 says | Source |
|---|---|---|---|
| 1 | Hosts fill in **our own form** (IBAN, date of birth, address); the adapter creates the connected account by API ("API onboarding"). | Hosts onboard in Stripe's **embedded onboarding component** (`account_onboarding`) inside our Payouts tab, styled with the Midnight Pink tokens, plus the `notification_banner` component. **IBAN, date of birth and ID documents never reach our servers.** (Marko decides, section 11; this is the recommended default.) | Stripe: "Default to embedded onboarding … Do NOT recommend API onboarding — it forces platforms to build custom remediation flows." ([Connect best practices](https://docs.stripe.com/.well-known/skills/stripe-best-practices/references/connect.md)) |
| 2 | Connected account type not fixed (v1 "custom"). | **Accounts v2 API** (`POST /v2/core/accounts`): `configuration.recipient` requesting `stripe_balance.stripe_transfers`, `dashboard: express`, `defaults.responsibilities.fees_collector = application`, `losses_collector = application`. No `type: custom/express`, no `merchant`/`card_payments` on hosts. | Same page: "ALWAYS use Accounts v2 API", "Marketplace (Recipient accounts) … Do NOT request configuration.merchant or card_payments" |
| 3 | Host ready = account "ACTIVE" (our own words). | Host ready = `configuration.recipient.capabilities.stripe_balance.stripe_transfers.status == active`, re-checked before every transfer. Never `payouts_enabled`/`charges_enabled`. | Same page, "Go-live readiness" |
| 4 | A daily `PayoutJob` reserves the balance, makes a transfer **and** a bank payout; balances have `inTransit`. | Our "payout" is a **Stripe transfer** to the host's connected account, **one per released earning**, with `source_transaction` = the trip's charge and `transfer_group` = the booking id. Stripe then pays the host's bank on the connected account's own payout schedule (daily, automatic). `HOST_IN_TRANSIT` and `inTransit` are dropped; what is on its way to the bank is shown by Stripe's embedded `payouts` component. | [Separate charges and transfers](https://docs.stripe.com/connect/separate-charges-and-transfers?api-integration=paymentintents): "When you specify the associated charge as the transfer's source_transaction, the transfer request automatically succeeds … we don't execute the transfer until the funds from that charge are available" |
| 5 | Fee policy only. | **Never `application_fee_amount`** with separate charges and transfers: the platform keeps its fee by transferring less. Stripe's processing fee is charged to the platform's balance and paid from the platform fee. | Best practices rule 5 |
| 6 | "Refund ⇒ reduce the earning". | Refunding a charge **does not touch transfers**. Before the transfer: reduce the earning. After it: **reverse the transfer** (partially); a reversal only works while the host's Stripe balance covers it, otherwise the host owes the platform and later transfers are reduced (`losses_collector = application`: negative balances are ours). | Same page, "Refunds" and "Reverse transfers" |
| 7 | Authorization valid "7 days". | **Customer-initiated** card authorizations: 7 days (Visa, Mastercard, Amex, Discover); **merchant-initiated** Visa: 4 days 18 hours. Our holds are customer-initiated (the renter is at checkout). We store Stripe's `capture_before` as `expiresAt` and never assume a number. | [Place a hold on a payment method](https://docs.stripe.com/payments/place-a-hold-on-a-payment-method) |
| 8 | One currency per trip, any currency. | **One settlement currency for now: EUR** (`app.payments.settlement-currency`). Transfers come out of the platform's balance in its settlement currency, so a trip in another currency is refused by Payments until multi-currency is designed. Seed listings are all EUR. | Separate charges and transfers: transfers are withdrawn from the platform balance |
| 9 | Hosts anywhere. | In test mode and live: hosts' connected accounts must be in the platform's region; cross-border transfers only between US, CA, UK, EEA and CH. (North Macedonia is unchanged from v1 §3.) | Same page, "Cross-border transfers" |
| 10 | Webhooks: one endpoint per module. | Three signed endpoints: platform payment events (v1 snapshot events), connected-account events (Accounts v2 **thin events**, `StripeClient.parseEventNotification`), both verified on the raw body. | [Webhooks](https://docs.stripe.com/webhooks), Accounts v2 |
| 11 | SDK not chosen. | `com.stripe:stripe-java` **34.2.0**, which pins API version **`2026-11-18.endive`**; frontend `@stripe/stripe-js` 10.x, `@stripe/react-stripe-js` 8.x, `@stripe/connect-js` 3.x. Payment Element (not the legacy Card Element). | Maven Central, npm, read 2026-12-07 |
| 12 | Secret key from the environment. | Same, plus: **the adapter refuses a live key** (`sk_live_`/`rk_live_`) unless `app.payments.live-mode=true`, so a live key can never be used by accident in development. Restricted key (`rk_test_…`) recommended. | Security rule, section 7 |

Everything else in v2 still holds: provider hidden behind in-house ports, integer minor units, immutable ledger,
DDD rules, security rules (section 7 repeats them all).

## 1. Bounded contexts

| | `payments` (renter side) | `balances` (host side) |
|---|---|---|
| Question it answers | Did the renter's card pay, and how much went back? | What does the platform owe each host, what is ours, what was sent? |
| Aggregates | `PaymentProfile` (+ `SavedCard`), `TripPayment` (+ `Refund`) | `JournalEntry` (+ `Posting`), `HostBalance`, `HostEarning`, `PayoutAccount`, `Payout` |
| Provider port | `IPaymentGateway` | `IPayoutGateway` |
| Adapters | `infrastructure.gateway.fake`, `infrastructure.gateway.stripe` | same |
| Publishes | `PaymentMethodAdded`, `PaymentMethodRemoved`, `TripPaymentAuthorized`, `TripPaymentCaptured`, `TripPaymentVoided`, `TripPaymentRefunded`, `TripPaymentFailed` | `HostEarningRecorded`, `HostEarningAvailable`, `PayoutSent`, `PayoutFailed`, `PayoutAccountReady`, `PayoutAccountRestricted` |
| Listens to | Booking (`BookingRequested`, `BookingConfirmed`, `BookingDeclined`, `BookingRequestExpired`, `BookingCancelled`) | Payments (`TripPaymentCaptured`, `TripPaymentRefunded`), Booking (`BookingCompleted`) |
| Ports it implements | `booking.PaymentAuthorizations` | `hosts.PayoutReadiness` |
| Queries it makes | `booking.TripQuotes` | `hosts.HostContacts` (email for the connected account) |

```
balances ──▶ payments (events) ──▶ booking ──▶ listing ──▶ hosts
    ├──▶ booking (events)                 └──▶ renters (events)
    └──▶ hosts (implements hosts.PayoutReadiness, asks hosts.HostContacts)
notifications ──▶ payments, balances (events)
```
No cycles: Booking never depends on Payments (dependency inversion through `booking.PaymentAuthorizations`);
Hosts never depends on Balances (`hosts.PayoutReadiness`). Payments never depends on Balances.

### Ubiquitous language (additions to v1)

| Term | Meaning |
|---|---|
| Hold / authorization | Money reserved on the renter's card before the booking exists. Expires at `expiresAt` (Stripe's `capture_before`). |
| Charge (capture) | Taking the held money, when the booking is confirmed. |
| Earning | The host's share of one trip: gross − platform fee. Pending until released. |
| Release | An earning becomes available 3 days after the trip ends (dispute window). |
| Payout | We send one released earning to the host's payout account (provider: a transfer to the connected account). |
| Bank deposit | The provider moves the host's money to their bank on its own schedule. Shown, not owned, by us. |
| Payout account | Where the host gets paid; ready when the provider says transfers are active. |
| Host debt | A negative available balance (a refund after the money was sent and could not be taken back). Later payouts are reduced first. |

## 2. Money

- `payments.domain.model.Amount` and `balances.domain.model.Amount`: `(long minor, String currency)`, own class per
  module, never shared. ISO 4217 code checked with `java.util.Currency`; `minor ≥ 0` (signed amounts exist only on
  ledger postings, as `long`).
- Conversion from Booking's `Money` (BigDecimal) happens once, in Payments' anticorruption code
  (`BookingTripQuotes` adapter), with the currency's fraction digits; more decimals than allowed is an error.
- Settlement currency: `app.payments.settlement-currency=EUR`. `TripPayment.authorize` refuses other currencies.
- Platform fee: `FeePolicy` (version + basis points, default 2000 = 20 %), copied onto each earning.
  `fee = floor(gross × bps / 10 000)`, `net = gross − fee` (rounding always in the host's favour by at most 1 cent,
  and gross = fee + net exactly). Proportional refunds use the same rule.

## 3. Payments (renter side)

### 3.1 Aggregates

`PaymentProfile` (id = renter id) with `SavedCard` entities:
- `PayerReference payer` (provider customer, opaque), `List<SavedCard>`, `List<Instant> recentCardSetups` (JSONB).
- `startCardSetup(now)`: at most **5 card setups per rolling hour** (card-testing guard) → `CardSetupLimitReachedException`.
- `addCard(card)`: same fingerprint already saved → returns the existing card (idempotent: a retried request never
  saves twice); at most 10 active cards; first card becomes the default.
- `makeDefault(cardId)`, `removeCard(cardId, cardInOpenPayment)`: soft (`removedAt`), never the card of an open trip
  payment; removing the default promotes the newest other card.
- `ensureCanPayWith(cardId, today)`: owned by this renter, not removed, not expired. **A renter can only ever pay
  with their own cards**, because the card is looked up inside their own profile.

`TripPayment` (one per hold) with `Refund` entities:
- renter, listing, host, dates, `Amount amount`, `capturedMinor`, `refundedMinor`, card id, `GatewayReference`
  (opaque), `expiresAt`, `bookingId` (once linked), `status`:
  `AUTHORIZING → REQUIRES_ACTION → AUTHORIZED → CAPTURED → PARTLY_REFUNDED → REFUNDED`, or `VOIDED`, `FAILED`.
- `authorize(...)`, `actionCompleted(result)`, `linkTo(bookingId)` (once; a second booking is refused),
  `capture(result)`, `voidHold(reason)`, `refund(refundId, amount, reason)` (never more than captured − refunded),
  `refundCompleted/refundFailed`, `ensureGuarantees(renterId, price)` (used by Booking's check).
- Rules about amounts are in the aggregate; the amount always comes from `booking.TripQuotes`, never the browser.

### 3.2 Stripe mapping (adapter only)

| In-house | Stripe |
|---|---|
| `openPayer` | `Customer` (metadata `renter_id` only, no name or email needed) |
| `startCardSetup` | `SetupIntent`: `customer`, `usage=off_session`, `payment_method_types=[card]` → `clientToken` = client secret |
| `completeCardSetup(setupId)` | re-reads the SetupIntent: `status == succeeded`, **its customer is this renter's customer**, card brand/last4/expiry/fingerprint from the PaymentMethod |
| `forgetCard` | `PaymentMethod.detach` |
| `authorize` | `PaymentIntent`: amount/currency from the quote, `customer`, `payment_method`, `capture_method=manual`, `confirm=true`, `payment_method_types=[card]`, `transfer_group=booking hold id`, metadata `trip_payment_id`; `requires_action` → `clientToken` for `stripe.handleNextAction` |
| `capture` | `PaymentIntent.capture` (full amount) |
| `voidHold` | `PaymentIntent.cancel` |
| `refund` | `Refund` on the PaymentIntent, `amount`, metadata `refund_id` |
| Idempotency | every POST: `Idempotency-Key = <operation>:<our id>` (`authorize:<tripPaymentId>`, `capture:<id>`, `void:<id>`, `refund:<refundId>`, `setup:<renterId>:<n>`). Stripe keeps keys at least 24 h; beyond that the adapter first re-reads the object's state ("capture" of an already captured intent returns its result). |

### 3.3 Checkout

```
POST /api/v1/payments/me/trip-authorizations {listingId, startDate, endDate, paymentMethodId}
  → Payments asks booking.TripQuotes (price, host, currency; one hop) → TripPayment.authorize → gateway
  ← {authorizationId, status: AUTHORIZED | ACTION_REQUIRED, clientToken?, amount}
(ACTION_REQUIRED: the browser runs 3-D Secure with the clientToken, then
 POST /api/v1/payments/me/trip-authorizations/{id}/confirmation → the backend re-reads the intent from Stripe)
POST /api/v1/bookings {listingId, startDate, endDate, paymentAuthorizationId}
  → Booking asks its own port booking.PaymentAuthorizations.guaranteeFor(authorizationId) (implemented by Payments)
  → Booking.placeInstant / placeRequest(..., PaymentGuarantee): authorized, same renter, covers the price,
    same listing and dates; booking.bookings.payment_authorization_id is UNIQUE (one booking per hold)
  → BookingConfirmed / BookingRequested carry paymentAuthorizationId (additive event change)
```
- `BookingRequested` → link (the hold stays; the host answers within 24 h, the hold lasts ~7 days).
- `BookingConfirmed` → link + **capture**. Capture failure → `FAILED` + `TripPaymentFailed` (staff alert).
- `BookingDeclined`, `BookingRequestExpired` → **void**.
- `BookingCancelled` → before capture: void; after: refund (host cancels: full refund; renter cancellation rules from
  v1 §4 when Booking supports it).
- Holds never linked to a booking are voided after 30 minutes (`UnlinkedHoldsJob`).
- **Payment is required for every new booking** once slice 2 is merged. Bookings from before keep working
  (their `payment_authorization_id` is NULL).

## 4. Balances (host side)

### 4.1 Ledger (double entry, append only)

`JournalEntry` (table `balances.journal_entries`, children `balances.postings`), created only by its factory:
`idempotencyKey` (unique), `type`, `occurredAt`, references (host, booking, trip payment, refund, earning, payout),
≥ 2 postings `(account, amountMinor signed, currency)`. **Invariant: the postings sum to zero, share one currency,
no zero postings.** No method changes an entry; corrections are new `ADJUSTMENT` entries. A database trigger rejects
every `UPDATE` and `DELETE` on both tables (the soft-delete rule does not apply: ledger rows are never removed).

Accounts: `PROVIDER_CLEARING` (trip money held at the provider for the platform), `PLATFORM_FEES`,
`HOST_PENDING:<host>`, `HOST_AVAILABLE:<host>` (released, not yet sent; may go positive = host debt).
There is no "paid out" account: money sent to the host leaves the platform, out of `PROVIDER_CLEARING`.
Signs: debit +, credit −.

| Fact | Postings (EUR cents, 100.00 trip, 20 %) |
|---|---|
| Trip charged | `PROVIDER_CLEARING +10000`, `PLATFORM_FEES −2000`, `HOST_PENDING:h −8000` |
| Earning released | `HOST_PENDING:h +8000`, `HOST_AVAILABLE:h −8000` |
| Payout sent (transfer) | `HOST_AVAILABLE:h +8000`, `PROVIDER_CLEARING −8000` |
| Payout failed (transfer refused) | no entry: the payout is only recorded once the provider accepted it |
| Refund 10000 while pending | `PLATFORM_FEES +2000`, `HOST_PENDING:h +8000`, `PROVIDER_CLEARING −10000` |
| Refund 10000 after release, before payout | `PLATFORM_FEES +2000`, `HOST_AVAILABLE:h +8000`, `PROVIDER_CLEARING −10000` |
| Refund after payout (host now owes 8000) | same as the line above (available becomes +8000 = debt) |
| Transfer reversed (debt recovered) | `PROVIDER_CLEARING +8000`, `HOST_AVAILABLE:h −8000` |

### 4.2 `HostBalance` (per host and currency, optimistic lock)

`pendingMinor`, `availableMinor` (as the host sees it: credit balances shown positive; negative = debt),
`paidOutMinor` (lifetime), `frozen` + reason. Only changed by applying a `JournalEntry` (`apply(entry)`), and the
guard for money leaving: `ensureCanPayOut(amount, accountReady)`: not frozen, account ready, available ≥ amount.
**Documented exception to one aggregate per transaction** (as in v2): a new `JournalEntry` and the `HostBalance`
it changes commit together (`LedgerServiceImpl.record`), and a reconciliation job rebuilds balances from postings.

### 4.3 `HostEarning` (one per booking)

gross, fee, net, fee policy version, refunded amounts, `releaseOn`, status `PENDING_TRIP → IN_DISPUTE_WINDOW →
AVAILABLE → PAID_OUT`, or `REVERSED` (fully refunded). From `TripPaymentCaptured` (pending), `BookingCompleted`
(window starts, `app.balances.release-after=P3D`), `EarningReleaseJob` (each release its own transaction),
`TripPaymentRefunded` (proportional reduction, ledger entry chosen by the earning's status).

### 4.4 `PayoutAccount` and `Payout`

`PayoutAccount` (id = host id): `GatewayReference`, country, status `NOT_STARTED → ONBOARDING → READY`,
or `RESTRICTED` (requirements due or transfers inactive), `requirementsDue` (count only), `bankLast4`/`bankName`
(display only), `readySince`. Changed only from what the provider says (re-read on every connected-account
event and when the host leaves the onboarding component).

`Payout` (one per earning): host, earning, booking, `Amount`, `sourceCharge` (opaque), status
`REQUESTED → SENT` or `FAILED`, `GatewayReference` of the transfer, idempotency key `payout:<payoutId>`.
`PayoutJob` (daily, `app.balances.payout-cron`): for every `AVAILABLE` earning whose host account is ready and not
frozen → `Payout.request` (amount = earning net − open host debt) → gateway transfer with `source_transaction`
→ `SENT` (+ ledger `PAYOUT_SENT`) or `FAILED` (no ledger entry, retried next run, `PayoutFailed` after 3 tries).
Each payout in its own transaction; the transfer is idempotent, so a crash between the call and the commit
repeats the same transfer id.

### 4.5 Onboarding (embedded)

1. Host opens Settings → Payouts. `PUT /api/v1/balances/me/payout-account` creates the connected account if there
   is none (Accounts v2, recipient, express dashboard, application fees/losses, `contact_email` from
   `hosts.HostContacts`, country from `app.balances.payout-country`).
2. `POST /api/v1/balances/me/payout-account/onboarding-session` → `{clientToken}` (an Account Session client secret
   with `account_onboarding`, `notification_banner`, `payouts` enabled; valid minutes, single page load, never stored,
   `Cache-Control: no-store`).
3. The frontend mounts `ConnectAccountOnboarding` with the Midnight Pink appearance. `onExit` →
   `POST /api/v1/balances/me/payout-account/refresh` (re-reads the account).
4. Provider thin events (`v2.core.account[requirements].updated`,
   `v2.core.account[configuration.recipient].capability_status_updated`) → same refresh, from the webhook.
5. `hosts.PayoutReadiness.isReady(hostId)` (port owned by Hosts, implemented by Balances) replaces the placeholder
   IBAN step in host onboarding. The `hosts` IBAN column stays, unmapped.

## 5. Webhooks

| Endpoint | Module | Signed with | Events |
|---|---|---|---|
| `POST /api/v1/webhooks/payments` | payments | `STRIPE_WEBHOOK_SECRET` | `payment_intent.amount_capturable_updated`, `payment_intent.succeeded`, `payment_intent.payment_failed`, `payment_intent.canceled`, `charge.refund.updated`, `charge.dispute.created` (slice 6) |
| `POST /api/v1/webhooks/payout-accounts` | balances | `STRIPE_ACCOUNTS_WEBHOOK_SECRET` (thin-event destination) | `v2.core.account[requirements].updated`, `v2.core.account[configuration.recipient].capability_status_updated` |

Rules: read the **raw body** (max 256 KB), verify `Stripe-Signature` with the endpoint secret and the 300 s tolerance
before parsing anything; bad or stale signature → 400, nothing logged but the event id. Store every event id in the
module's `processed_gateway_events` (unique) in the same transaction as its effect: a redelivery does nothing.
Never trust amounts or statuses in the event body: **re-read the object from Stripe** and apply that. Events can
arrive out of order: aggregates move only forward (a `succeeded` never goes back to `requires_capture`).
Locally: `stripe listen --forward-to localhost:8080/api/v1/webhooks/payments --forward-thin-to
localhost:8080/api/v1/webhooks/payout-accounts --thin-events 'v2.core.account[requirements].updated,v2.core.account[configuration.recipient].capability_status_updated'`
prints one `whsec_…` used for both secrets.

## 6. API (in-house names only)

Renter (RENTER), Payments:

| Method and path | What |
|---|---|
| `GET /api/v1/payments/me/payment-methods` | saved cards |
| `POST /api/v1/payments/me/card-setups` | `{setupId, clientToken}` (no-store) |
| `POST /api/v1/payments/me/payment-methods` `{setupId}` | finishes saving, returns the list |
| `PUT /api/v1/payments/me/default-payment-method` `{paymentMethodId}` | returns the list |
| `POST /api/v1/payments/me/payment-methods/{id}/removal` | returns the list |
| `POST /api/v1/payments/me/trip-authorizations` | section 3.3 |
| `POST /api/v1/payments/me/trip-authorizations/{id}/confirmation` | after 3-D Secure |
| `GET /api/v1/payments/me/trip-payments` | history |
| `GET /api/v1/payments/config` (public) | `{enabled, provider: "stripe" | "fake"}`, so the frontend picks its card fields; the publishable key stays in the frontend env |

Host (HOST), Balances: `GET /api/v1/balances/me` (pending, available, paid out), `GET /me/earnings`,
`GET|PUT /me/payout-account`, `POST /me/payout-account/onboarding-session`, `POST /me/payout-account/refresh`,
`GET /me/payouts`.

## 7. Security rules (every slice)

1. **No card data, IBAN, date of birth or ID document ever touches our servers or logs.** Card fields and onboarding
   are Stripe iframes (PCI SAQ A); we store brand, last 4, expiry, fingerprint and opaque provider ids.
2. **Secrets in environment variables only**: `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`,
   `STRIPE_ACCOUNTS_WEBHOOK_SECRET` (backend, `.env.local` locally, git-ignored), `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY`
   (frontend). `application.yml` has no defaults for them. With `app.payments.gateway=stripe` the app refuses to
   start without them, and refuses `sk_live_`/`rk_live_` keys unless `app.payments.live-mode=true`.
3. **Least privilege**: a restricted key (`rk_test_…`) with write access only to Customers, SetupIntents,
   PaymentIntents, PaymentMethods, Refunds, Transfers, Accounts (v2), Account Sessions.
4. **Webhooks** as in section 5 (raw body, signature, tolerance, dedup table, re-read from Stripe, size limit,
   permit-all only for those two paths, no CSRF cookies involved).
5. **Idempotency** on every provider POST and every listener; unique keys on ledger entries, payouts and processed events.
6. **Amounts only from the server** (Booking's quote); the browser never sends a price or an amount to capture/refund.
7. **Authorization**: RENTER for `/payments/me/**`, HOST for `/balances/me/**`, STAFF for admin; the caller's id comes
   only from the token; ownership lives in the aggregates (a renter's own cards and holds, a host's own balance).
8. **Abuse limits**: 5 card setups per renter per hour (aggregate rule), at most 10 saved cards, Stripe Radar on.
9. **Money moves outside open database transactions only where safe**: a hold is first stored as `AUTHORIZING`,
   then authorized with the idempotency key = its id, then the result is stored; a crash in between is finished
   by re-running the same key (`UnlinkedHoldsJob` voids it).
10. **Audit**: Envers `_aud` tables for every Payments and Balances table (except the append-only ledger, which is
    its own history), `created_by`/`updated_by` from `AuditorAware` (`SYSTEM` for webhooks and jobs).
11. **No hard deletes**: cards are removed by state (and detached at the provider); ledger rows are immutable.
12. **Logs** carry our ids and provider object ids, never client secrets, card details, emails or names.
13. **Responses** with a `clientToken` are `Cache-Control: no-store`.
14. **CSP** (frontend): `script-src`/`frame-src` `https://js.stripe.com https://connect-js.stripe.com`,
    `connect-src https://api.stripe.com`, nothing wider.

## 8. Frontend

- `features/payments/provider/stripe/`: `loadStripe(publishable key)`, Payment Element for card setups
  (`paymentMethodTypes: ['card']`, wallets and Link off, Appearance API from the Midnight Pink tokens, Onest),
  `stripe.confirmSetup({redirect: 'if_required'})`, `stripe.handleNextAction` for checkout 3-D Secure. The dialog
  turns non-modal while 3-D Secure runs (v1 §2.2). `CardFields` picks Stripe when the publishable key is set and
  `/payments/config` says `stripe`, the fake provider otherwise.
- `features/payouts/provider/stripe/`: `@stripe/connect-js` + `@stripe/react-connect-js` (account onboarding,
  notification banner, payouts), same appearance.
- Host money moves from `/v1/payments/host/...` to `/v1/balances/me/...` in the slice that builds it.

## 9. Slices (each committed on its own branch and merged locally into main when it works)

1. **Saved cards.** `payments` module, schema, `PaymentProfile`, fake + Stripe gateways, card setup endpoints,
   payment webhook endpoint (signature + dedup), Settings → Payments with Stripe's Payment Element.
2. **Trip payments.** `booking.TripQuotes`, `booking.PaymentAuthorizations`, `TripPayment`, authorize + 3-D Secure,
   booking requires a hold, capture/void listeners, unlinked holds job, trip payment history, checkout UI.
3. **Refunds** on `BookingCancelled`.
4. **Balances: ledger, earnings, host balances**, release job, earnings screen.
5. **Payout accounts and payouts**: Accounts v2 + embedded onboarding, `hosts.PayoutReadiness`, payout job
   (transfers with `source_transaction`), thin-event webhook, Payouts tab.
6. **Reconciliation, disputes and staff tools**: rebuild balances from the ledger, compare with Stripe's balance
   transactions, provider fees as ledger entries, disputes (`charge.dispute.created` → freeze), freeze/unfreeze,
   manual adjustments.

## 10. Testing in Stripe test mode (no automated tests in this project)

Cards: `4242 4242 4242 4242` (success), `4000 0025 0000 3155` (3-D Secure required), `4000 0000 0000 9995`
(declined, insufficient funds). Connected accounts in test mode accept Stripe's test values in the onboarding
component (test bank account, `000-000` style codes shown by Stripe).

## 11. Decisions (defaults used until Marko decides)

1. **Host onboarding: embedded Stripe component (recommended) or our own form (API onboarding).** Default: embedded.
2. Platform fee 20 % of the trip price, from the host's share. Release 3 days after the trip. Payout job daily.
3. Settlement currency EUR only, for now.
4. Live setup: unchanged from v1 §3 (US/UK company with Stripe, or a local acquirer), decided before launch.

## Sources (read 2026-12-07)

- [Connect best practices (Stripe)](https://docs.stripe.com/.well-known/skills/stripe-best-practices/references/connect.md)
- [Separate charges and transfers, Payment Intents](https://docs.stripe.com/connect/separate-charges-and-transfers?api-integration=paymentintents)
- [Connect and the Accounts v2 API](https://docs.stripe.com/connect/accounts-v2)
- [Place a hold on a payment method](https://docs.stripe.com/payments/place-a-hold-on-a-payment-method)
- [Receive Stripe events in your webhook endpoint](https://docs.stripe.com/webhooks)
- stripe-java 34.2.0 on Maven Central (`Stripe.API_VERSION = 2026-11-18.endive`)
