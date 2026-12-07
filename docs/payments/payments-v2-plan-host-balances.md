# Payments, v2 plan: Stripe test mode and a separate Balances module

Status: plan, building starts now. Written 2026-12-07.
Earlier version: `payments-v1-plan.md` (kept as it is). This version changes v1 in these ways:

- **Host money moves to a new bounded context, `balances`.** It owns host earnings, a double-entry ledger, host
  balances (pending, available, in transit), payout accounts and payouts. `payments` keeps only the renter side:
  saved cards, trip payments (authorize, capture, void, refund) and the provider's charge webhooks.
- **Stripe test mode is the first real provider** (Marko, 2026-12-07). The fake gateway stays for runs without keys.
- **Security rules are written down** (section 7) and are part of every slice.
- **Built in slices**, each one merged locally into main when it works end to end (section 9).

Everything v1 says about hiding the provider (port and adapter, in-house names, Stripe Elements styled with the
Midnight Pink tokens, what can't be hidden, the North Macedonia situation) still holds.

## 1. Why a separate Balances context

Payments answers "did the renter's card pay, and how much went back?". Balances answers "how much does the platform
owe each host, how much is ours, and what was paid out?". They change for different reasons, use different
language (charge, capture, refund versus earning, posting, available, payout), and are run by different people
(support versus finance). Accounting also needs rules a payment processor does not: entries that never change,
every movement balanced, balances that can always be rebuilt from the entries.

| | `payments` | `balances` |
|---|---|---|
| Owns | `PaymentProfile` (cards), `TripPayment` (+ `Refund`s), processed charge webhooks | `JournalEntry` (ledger), `HostBalance`, `HostEarning`, `PayoutAccount`, `Payout`, processed payout webhooks |
| Provider port | `IPaymentGateway` (customers, card setups, authorize, capture, void, refund) | `IPayoutGateway` (payout accounts, transfers, payouts) |
| Stripe adapter | `payments.infrastructure.gateway.stripe` | `balances.infrastructure.gateway.stripe` |
| Publishes | `TripPaymentAuthorized`, `TripPaymentCaptured`, `TripPaymentRefunded`, `TripPaymentFailed` | `HostEarningAvailable`, `PayoutSent`, `PayoutPaid`, `PayoutFailed`, `PayoutAccountActivated`, `PayoutAccountRestricted` |
| Listens to | Booking's events | Payments' and Booking's events |

### Module dependencies (no cycles)

```
balances ──▶ payments ──▶ booking ──▶ listing ──▶ hosts
    │            └──────────▶ renters
    ├──▶ booking (events)
    └──▶ hosts   (implements the port hosts.PayoutReadiness)
notifications ──▶ payments, balances (events), renters, hosts
```

- Payments never depends on Balances; Balances learns everything from Payments' events.
- Booking checks an authorization through its own port `booking.PaymentAuthorizations`, implemented by Payments
  (dependency inversion, as in v1).
- Hosts asks "may this host be activated: is the payout account ready?" through its own port `hosts.PayoutReadiness`,
  implemented by Balances. The IBAN placeholder in `hosts.HostAccount` stops being mapped once Balances owns payout
  accounts (the column stays, like `listing.photo_urls`).
- After a split, each port implementation becomes a REST client, and the events go through a broker unchanged.

## 2. Money

- A new value object per module (never shared domain classes): `payments.domain.model.Amount` and
  `balances.domain.model.Amount`, both `(long minor, String currency)`: integer minor units (cents, deni) and an
  ISO 4217 code. No floating point anywhere. Guard: currency is a known ISO code, minor ≥ 0 where the meaning needs it.
- Events between Payments and Balances carry `amountMinor` (long) and `currency` (String).
- Booking's `Money` (BigDecimal) is converted once, in Payments' anticorruption code, with the currency's fraction
  digits; an amount with more decimals than the currency allows is rejected, never rounded silently.
- One currency per trip, the listing's. Ledger entries are single-currency; balances are per (host, currency).

## 3. Payments (renter side)

As in v1, sections 4–6, with these changes:
- `TripPayment` stores `amountMinor`, `capturedMinor`, `refundedMinor`, `currency`.
- **Who pays what is decided on the server.** The amount always comes from `booking.TripQuotes`, never from the
  browser. A renter may only use their own saved cards (checked in the aggregate: `PaymentProfile.ensureOwns`).
- `TripPaymentCaptured` carries `tripPaymentId, bookingId, renterId, hostId, listingId, amountMinor, currency,
  capturedAt`. `TripPaymentRefunded` carries `refundId, tripPaymentId, bookingId, hostId, amountMinor, currency,
  reason, refundedAt` (one event per refund).
- Stripe setup: one platform account; charges are **separate charges and transfers** (PaymentIntent with
  `capture_method=manual` on the platform, transfers to hosts later by Balances). Card setups are SetupIntents with
  `usage=off_session`. The browser confirms with the client secret, which our API calls `clientToken`.

## 4. Balances (host side)

### 4.1 Ledger: double entry, append only

`JournalEntry` (aggregate root, table `balances.journal_entries`, child table `balances.postings`):
- `idempotencyKey` (unique), for example `trip-captured:<tripPaymentId>`, `refund:<refundId>`,
  `earning-released:<earningId>`, `payout-sent:<payoutId>`. Recording the same fact twice is a no-op.
- `type` (`TRIP_CAPTURED`, `REFUND`, `EARNING_RELEASED`, `PAYOUT_SENT`, `PAYOUT_PAID`, `PAYOUT_FAILED`,
  `ADJUSTMENT`), `occurredAt`, references (booking, trip payment, refund, payout, host).
- At least two `Posting`s `(ledgerAccount, amountMinor signed, currency)`. **Invariant: the postings of an entry sum
  to zero and share one currency** (checked in the factory). No method changes an entry after it is created.
  Corrections are new `ADJUSTMENT` entries, never edits.
- The database enforces it too: a trigger on `journal_entries` and `postings` rejects every UPDATE and DELETE
  (soft delete is meaningless for ledger rows; they are never removed at all).

Ledger accounts (`LedgerAccount`: kind + owner):

| Account | Meaning |
|---|---|
| `PROVIDER_CLEARING` | Money the provider holds for the platform (captured, not yet paid out or refunded) |
| `PLATFORM_FEES` | The platform's revenue |
| `HOST_PENDING:<hostId>` | Host's share of trips not yet released |
| `HOST_AVAILABLE:<hostId>` | Host's share ready to be paid out (may go negative after a late refund) |
| `HOST_IN_TRANSIT:<hostId>` | Paid out, not yet confirmed by the bank |

Examples (amounts in minor units, EUR):

| Fact | Postings |
|---|---|
| Trip captured, 10 000, fee 20 % | `PROVIDER_CLEARING +10 000`, `PLATFORM_FEES −2 000`, `HOST_PENDING:h −8 000` |
| Earning released after the dispute window | `HOST_PENDING:h +8 000`, `HOST_AVAILABLE:h −8 000` |
| Payout sent | `HOST_AVAILABLE:h +8 000`, `HOST_IN_TRANSIT:h −8 000` |
| Payout paid | `HOST_IN_TRANSIT:h +8 000`, `PROVIDER_CLEARING −8 000` |
| Payout failed | `HOST_IN_TRANSIT:h +8 000`, `HOST_AVAILABLE:h −8 000` |
| Host cancels before the trip, full refund 10 000 (earning still pending) | `PLATFORM_FEES +2 000`, `HOST_PENDING:h +8 000`, `PROVIDER_CLEARING −10 000` |

(Signs: positive = debit, negative = credit; every entry sums to zero.)

### 4.2 Host balance

`HostBalance` (aggregate root per host and currency, optimistic locking): `pendingMinor`, `availableMinor`,
`inTransitMinor`. It is the guard for money leaving the platform:
- `reserveForPayout(amount)`: only if `available ≥ amount`, the payout account is `ACTIVE`, and the balance is not
  frozen; moves available → in transit.
- `freeze(reason)` / `unfreeze()` (staff, later): no payouts while frozen (disputes, fraud checks).
- A negative available balance (refund after payout) blocks payouts until later earnings cover it.

**Documented exception to "one aggregate per transaction":** recording a `JournalEntry` and applying it to the
`HostBalance` commit together (`LedgerServiceImpl.record`). Money must never be in the ledger and missing from the
balance, or the other way round. Both are in the same module, the entry is new and immutable, and the balance is
locked optimistically (a conflict retries the whole record). A job can rebuild every `HostBalance` from the postings
and reports any difference (reconciliation, slice 6).

### 4.3 Host earnings

`HostEarning` (one per booking): gross, platform fee, net, fee policy version, status
`PENDING_TRIP → IN_DISPUTE_WINDOW → AVAILABLE`, or `REVERSED`.
- Created from `TripPaymentCaptured`. The fee comes from `FeePolicy` (default 20 % of the trip price,
  `app.balances.platform-fee-percent`; the version is copied onto the earning so later changes never touch old trips).
- `BookingCompleted` starts the dispute window (`app.balances.release-after`, default 3 days); a job releases due
  earnings, each in its own transaction (`EARNING_RELEASED` entry).
- `TripPaymentRefunded` reduces the earning and the fee in proportion, from pending if it is still pending, from
  available otherwise.

### 4.4 Payout accounts and payouts

- `PayoutAccount` (per host): status `NOT_STARTED → PENDING_VERIFICATION → ACTIVE / RESTRICTED`, country, currency,
  masked IBAN (last 4), holder name, missing requirements, `GatewayReference`. The host fills in **our own form**
  (holder, date of birth, address, IBAN, acceptance of the provider's terms with a link). The adapter creates a
  Stripe connected account with no Stripe dashboard and requirements collected by us (API-only onboarding), so no
  Stripe page appears. Full IBAN and date of birth are sent to the provider and **not stored** by us.
- `Payout`: host, amount, status `REQUESTED → SENT → PAID / FAILED`, idempotency key. `PayoutJob` (daily) creates one
  payout per host with `available ≥ app.balances.minimum-payout`: reserve on `HostBalance`, then the gateway makes a
  transfer to the connected account and a payout to the bank. Webhooks confirm `PAID` or `FAILED`.
- Test mode: connected accounts must use a country Stripe supports (choose the platform's test country); MK hosts
  are a live-mode question (v1, section 3).

## 5. Flows end to end

1. **Save a card:** `POST /payments/me/card-setups` → Stripe SetupIntent → our card fields confirm (3-D Secure in
   Stripe's modal) → `POST /payments/me/payment-methods {setupId}` → the backend reads the SetupIntent from Stripe
   (never trusts the browser), stores brand, last 4, expiry, fingerprint.
2. **Checkout:** authorize (amount from `TripQuotes`) → 3-D Secure if asked → `POST /bookings {authorizationId}` →
   Booking checks it through `PaymentAuthorizations` → `BookingConfirmed` or `BookingRequested`.
3. **Capture** on `BookingConfirmed`; **void** on `BookingDeclined` / `BookingRequestExpired` / unlinked after 30 min.
4. **Refund** on `BookingCancelled` by the refund policy (v1, section 4). Host cancels: full refund.
5. **Earning** on `TripPaymentCaptured` (pending) → released 3 days after `BookingCompleted` → paid out by the job.

## 6. API additions (in-house)

Host (role HOST), in Balances:

| Method and path | What |
|---|---|
| `GET /api/v1/balances/me` | `{pending, available, inTransit}` per currency |
| `GET /api/v1/balances/me/earnings` | per trip: gross, fee, net, status, available on |
| `GET /api/v1/balances/me/payout-account` | status, masked IBAN, missing requirements |
| `PUT /api/v1/balances/me/payout-account` | create or change (our form; sensitive fields go straight to the provider) |
| `GET /api/v1/balances/me/payouts` | payouts with status |
| `POST /api/v1/webhooks/payouts` | provider's payout and connected-account events (signed) |

Renter endpoints stay as in v1 (`/api/v1/payments/me/...`). The frontend's host Payouts tab moves from
`/v1/payments/host/...` to `/v1/balances/me/...` in the slice that builds it.

## 7. Security rules (every slice)

- **No card data on our servers.** Card numbers only ever go into Stripe's fields; we store brand, last 4, expiry,
  fingerprint and Stripe's ids. PCI scope stays SAQ A.
- **Secrets only in environment variables:** `STRIPE_SECRET_KEY` (a restricted key with only the permissions we use
  when possible), `STRIPE_WEBHOOK_SECRET`, `STRIPE_CONNECT_WEBHOOK_SECRET` in the backend;
  `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY` in the frontend. Never in `application.yml`, Git, logs or error messages.
  `application.yml` reads them with no default; the Stripe adapter refuses to start without them, and the fake
  gateway is the default when `app.payments.gateway` is not `stripe`.
- **Webhooks:** the signature is checked on the raw body with the endpoint's secret (5-minute tolerance) before
  anything is parsed; unsigned or stale requests get 400. Every event id is stored in
  `processed_gateway_events` (unique), so a redelivery does nothing. The handler re-reads the object from Stripe
  instead of trusting the event body for money amounts.
- **Idempotency everywhere:** every Stripe POST sends an `Idempotency-Key` built from our own ids; every ledger entry
  has a unique key; every listener checks before acting (events can arrive twice).
- **Amounts are computed on the server** from Booking's quote; the browser never sends a price.
- **Authorization:** Spring Security per realm (RENTER for `/payments/me/**`, HOST for `/balances/me/**`, STAFF for
  admin), ownership in the aggregates (a renter's card, a host's balance), no ids of other accounts accepted.
- **Abuse limits:** card setups are limited per renter (5 per hour; card testing), wrong-password style limits reuse
  the shared limiter. Stripe Radar stays on.
- **Audit:** Envers history on every Payments and Balances table (`_aud` in each module's schema), plus the
  append-only ledger. Who did it (`changed_by`) comes from `AuditorAware`; webhooks and jobs are `SYSTEM`.
- **No hard deletes:** cards are removed by a state change (and detached at Stripe); ledger rows are never touched.
- **Logs** carry our ids and Stripe object ids, never client secrets, card details, IBANs or full names.
- **CSP:** the frontend allows `https://js.stripe.com` (scripts and frames) and `https://api.stripe.com`
  (connections), nothing wider.

## 8. Frontend

- `features/payments/provider/stripe/`: `loadStripe` with the publishable key, the Payment Element (cards only,
  Link and wallets off), Appearance API from the Midnight Pink tokens (light and dark), Onest. The card dialog turns
  non-modal while 3-D Secure runs. `CardFields.tsx` picks Stripe when the publishable key is set, the fake provider
  otherwise.
- Settings → Payments works for real after slice 1; checkout after slice 2; the host's Payouts tab and an earnings
  view in the host portal after slices 4–5.

## 9. Slices (each merged locally when it works end to end)

1. **Payments skeleton and saved cards with Stripe test mode.** Module, schema, `PaymentProfile`, fake and Stripe
   gateways, webhook endpoint with signature check and dedup table, card setup and list/default/remove endpoints,
   frontend Stripe provider. Needs the Stripe test keys.
2. **Trip payments.** `TripQuotes`, `PaymentAuthorizations`, `TripPayment`, checkout authorize-then-book, capture
   and void listeners, unlinked-authorization job, emails.
3. **Refunds** from `BookingCancelled` with the refund policy.
4. **Balances: ledger, earnings, host balances.** Module, immutable ledger with DB triggers, `HostBalance`,
   `HostEarning`, fee policy, release job, host earnings screen.
5. **Payout accounts and payouts.** Our onboarding form → connected account, `hosts.PayoutReadiness`, payout job,
   transfers and payouts, payout webhooks, Payouts tab.
6. **Reconciliation and staff tools.** Rebuild balances from the ledger and compare, compare with Stripe's balance
   transactions, freeze/unfreeze, manual adjustments (as new entries).

## 10. Open questions (defaults used until Marko decides)

1. Platform fee: default 20 % of the trip price, taken from the host's share.
2. Release: 3 days after the trip ends. Payouts: daily job, minimum 10.00 in the trip currency.
3. Security deposit: not in these slices.
4. Live setup (US/UK company with Stripe, or a local acquirer): unchanged from v1, decided before launch.
