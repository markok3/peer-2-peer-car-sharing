# Payments module, v1 plan (provider hidden behind an in-house model)

Status: plan only, nothing built yet. Written 2026-12-07.
Later iterations go into new files (`payments-v2-...md`); this one is never overwritten.

## 1. What Payments is for

Payments is a new bounded context (`com.carsharing.payments`), a supporting subdomain next to the core (Listing, Booking).
It owns everything that is money:

- **Payment methods** of renters (saved cards, the default card).
- **Trip payments**: authorizing the trip price before a booking exists, capturing it when the booking is confirmed,
  voiding it when a request is declined or expires.
- **Refunds** when a booking is cancelled (host cancellation now, renter cancellation when Booking gets it).
- **Host earnings and payouts**: the host's share of each completed trip, paid out to the host's payout account.
- **Payout accounts** of hosts (today a placeholder IBAN in `hosts.HostAccount.payoutAccount`, see section 9).
- A small **ledger** so every amount that moved can be explained (charge, refund, platform fee, host earning, payout).

It does not own prices (Booking prices a trip as daily price × days), bookings, or who may book (the aggregates of
Booking and Renters decide that).

### Ubiquitous language

| Term | Meaning |
|---|---|
| Payment method | A card a renter saved. We only ever see brand, last 4 digits, expiry and the holder's name. |
| Card setup | Saving a new card: the browser enters the card into the provider's secure fields, the bank may ask for 3-D Secure, then the card is ours to charge later. |
| Trip payment | The money for one trip. Starts as an authorization (a hold on the card), becomes a capture (charged), may be refunded in part or in full. |
| Authorization | A hold for the trip price on the renter's card. Valid 7 days at most. Taken before the booking is placed. |
| Capture | Charging an authorization. Happens when the booking is confirmed. |
| Void | Releasing an authorization that is not needed (request declined, expired, booking never placed). |
| Refund | Returning captured money to the card, in part or in full, decided by the refund policy. |
| Platform fee | Our share of a trip. |
| Host earning | The host's share of a completed trip: trip price minus platform fee. |
| Payout | Money sent to the host's payout account, covering one or more host earnings. |
| Payout account | Where the host gets paid: a bank account, verified by the provider (KYC). |

## 2. Hiding the provider (Stripe) completely

Marko wants Stripe invisible: no Stripe types, ids or names outside one adapter, and as little Stripe UI as possible.

### 2.1 Backend: port and adapter

```
payments
├── PaymentAuthorizations.java        open host service for Booking (section 5), plain records only
├── events/                           PaymentMethodAdded, TripPaymentAuthorized, TripPaymentCaptured,
│                                     TripPaymentRefunded, HostEarningRecorded, PayoutSent, PayoutAccountActivated
├── api/controller/                   PaymentMethodController, TripPaymentController, PayoutAccountController,
│                                     PayoutController, PaymentWebhookController
├── application/
│   ├── port/IPaymentGateway.java     the only door to the provider (in-house types only)
│   ├── port/GatewayEvent.java        what a provider webhook means, in our words
│   ├── service/ (I...Service), service/impl/, dto/, mapper/, listener/BookingEventsListener
├── domain/model/                     PaymentProfile, PaymentMethod, TripPayment, Refund, HostEarning, Payout,
│                                     PayoutAccount, LedgerEntry, GatewayReference (opaque string)
└── infrastructure/gateway/
    ├── fake/FakePaymentGateway       local development, no network (like the fake license provider)
    └── stripe/StripePaymentGateway   the only package that imports com.stripe.*
```

`IPaymentGateway` speaks only in-house language:

```java
public interface IPaymentGateway {
    PayerReference openPayer(PayerProfile payer);                               // Stripe: Customer
    CardSetup startCardSetup(PayerReference payer);                             // Stripe: SetupIntent -> clientToken
    SavedCard completeCardSetup(PayerReference payer, String setupId);          // reads the confirmed setup
    void forgetCard(GatewayReference card);                                     // Stripe: detach PaymentMethod
    AuthorizationResult authorize(AuthorizationRequest request);                // Stripe: PaymentIntent, capture_method=manual
    CaptureResult capture(GatewayReference authorization, Money amount);
    void voidAuthorization(GatewayReference authorization);                     // Stripe: cancel PaymentIntent
    RefundResult refund(GatewayReference capture, Money amount, String idempotencyKey);
    PayoutAccountResult openPayoutAccount(PayoutAccountDetails details);        // Stripe: connected account / recipient
    TransferResult payOut(GatewayReference payoutAccount, Money amount, String idempotencyKey);
    Optional<GatewayEvent> readWebhook(Map<String, String> headers, String body); // verifies the signature
}
```

Rules:
- Provider ids are stored as `GatewayReference` (an opaque string column named `gateway_ref`, plus `gateway` =
  `fake` or `stripe` in config, not in the domain). No column, DTO, event, URL or log message says "stripe",
  "intent", "customer" or "connect".
- `app.payments.gateway=fake|stripe` chooses the adapter (default `fake`), like `app.renters.license-verification.provider`.
- The webhook URL is generic: `POST /api/v1/webhooks/payments`. The adapter checks the signature and turns the
  provider's event into a `GatewayEvent` (`AUTHORIZATION_SUCCEEDED`, `AUTHORIZATION_FAILED`, `REFUND_FAILED`,
  `PAYOUT_PAID`, `PAYOUT_FAILED`, `PAYOUT_ACCOUNT_UPDATED`, `DISPUTE_OPENED`). Unknown events are ignored.
- Webhooks are deduplicated in Payments' own table `payments.processed_gateway_events` (allchat's
  `ProcessedStripeEvent`, renamed), because providers deliver events more than once.
- Every call that moves money sends an idempotency key derived from our own ids (`refund:<refundId>`), so a retry
  never charges or refunds twice.
- Provider emails (receipts, refund notices) are switched off in the provider dashboard. Notifications sends our own
  emails from Payments' events.
- The card statement shows our brand (statement descriptor set in the provider account), not the provider's name.

Swapping providers (section 8) means writing one new adapter and changing one property.

### 2.2 Frontend: provider-neutral feature, one provider folder

```
features/payments/
├── api/paymentsApi.ts         server actions on /v1/payments/...: in-house JSON only
├── models/                    PaymentMethod, CardSetup, TripPaymentSummary, PayoutAccount, Payout ...
├── components/                PaymentMethodsCard, AddCardDialog, PayoutAccountCard, PayoutsTable ...
└── provider/
    ├── CardFields.tsx         provider-neutral contract: <CardFields onReady/> + useCardFields().confirmSetup(token)
    └── stripe/                the only place that imports @stripe/stripe-js and @stripe/react-stripe-js
```

Components use `CardFields` and `useCardFields()` only. The Stripe implementation:
- uses Stripe Elements **embedded in our own dialog** (no Stripe Checkout, no hosted payment pages, no redirects);
- is styled with the Elements Appearance API from the Midnight Pink tokens (`colorPrimary` #d746a4, navy text, our
  radius and spacing, the Onest font loaded through `fonts: [{ cssSrc }]`, a dark variant for dark mode);
- turns off everything branded: no Link, no "Powered by Stripe" line, wallets off for now;
- runs 3-D Secure in the provider's modal on top of our page (no redirect away from the app).

Lesson from allchat: the card dialog must be non-modal while the 3-D Secure iframe is open (Radix's focus trap
otherwise blocks the bank's challenge), and a confirmed setup is kept in a ref so pressing "retry" after a server
error never saves the same card twice. Allchat leaks the provider (a `StripeCard` model, `/setup-intent` paths,
a "Powered by Stripe" component); this plan does not.

### 2.3 What cannot be hidden (honestly)

| What | Why | What the person sees |
|---|---|---|
| Card number, expiry and CVC fields | PCI DSS: to stay in the lightest compliance level (SAQ A) the card data must never touch our pages or servers. The fields are provider iframes. | Fields that look like ours (Appearance API), but they are iframes from the provider's domain. |
| 3-D Secure challenge | Run by the card's bank, required by PSD2 (SCA) in Europe. | The bank's own screen in a modal over our page. |
| Provider script | Stripe.js must load from `js.stripe.com` (not self-hostable). | Nothing visible; the CSP must allow it. |
| Provider's terms for hosts | Hosts who get paid out must accept the provider's connected-account agreement. | One sentence with a link in our payout form. |
| Identity checks for payouts (KYC) | Payout accounts must be verified. With "custom" accounts we collect the data in our own forms and send it by API (fully hidden, but we take on more responsibility); with embedded onboarding components it is provider UI styled with our colours. Plan: our own forms. | Our own form; rarely an ID document upload. |
| Card statement | The acquirer may add a short prefix. | Our brand name. |
| Dashboard and disputes | Staff handle disputes and reports in the provider's dashboard until we build staff tools. | Only staff. |

## 3. Can we use Stripe from North Macedonia?

Checked 2026-12-07:

- **Stripe does not accept businesses registered in North Macedonia.** North Macedonia is not on Stripe's list of
  supported business countries ([agentaos.ai summary of Stripe's list, read 11 Nov 2026](https://agentaos.ai/answers/which-countries-does-stripe-not-support)).
  An earlier note found Stripe Identity unavailable there too.
- **Hosts in North Macedonia cannot be ordinary Connect accounts.** Connect cross-border payouts only work between
  platforms and connected accounts in the US, UK, EEA, Canada and Switzerland ([Stripe docs](https://docs.stripe.com/connect/cross-border-payouts)).
- **Stripe Global Payouts can pay recipients in North Macedonia, in MKD**, but only from a platform registered in the
  **US or UK** ([recipient countries](https://docs.stripe.com/global-payouts/recipient-countries)).
- **Test mode works for development anyway**: a Stripe account can use test mode without being activated, so we
  can build and demo everything now.

What that means for going live:

| Option | How it works | Fits our model? |
|---|---|---|
| A. Company in the US or UK, Stripe + Global Payouts | Charge renters with Stripe, pay MK hosts with Global Payouts in MKD. | Yes, the plan as written. Needs a foreign entity. |
| B. Company in the EU (e.g. Slovenia, Croatia, Bulgaria) | Stripe works for charging; hosts would need to be in the EEA to use Connect, so MK hosts would need Global Payouts, which an EU platform cannot use today. | Only if hosts are in the EEA. |
| C. Local acquirer: cPay (CaSys) through a Macedonian bank (Halk, Stopanska, NLB, Komercijalna, Uni Banka), or Monri | Card payments in MKD as a local merchant ([overview](https://agentaos.ai/answers/payment-gateway-north-macedonia)). Monri supports authorization, capture, refund and void ([Monri docs](https://docs.monri.com/docs/en/transaction-types)). Host payouts are bank transfers we initiate ourselves. | Yes, behind the same port: a `CasysPaymentGateway` or `MonriPaymentGateway` adapter, plus a `BankTransferPayouts` adapter. Saved cards and marketplace rules need checking with the bank. |
| D. Adyen for Platforms | Covers charging and payouts in many countries. | Yes, but enterprise contracts and volume. |

**Recommendation:** build on Stripe test mode now (it is the best documented, and the port keeps us free), and
decide between A (foreign company, Stripe live) and C (local acquirer) before launch. Nothing in the domain,
API or frontend changes between them; only the adapter does.

Currency: listing prices are `Money`. Stripe can charge in MKD; payouts via Global Payouts are in MKD. Keep one
currency per trip (the listing's), and keep amounts in minor units in the gateway adapter only.

## 4. The aggregates

| Aggregate | Holds | Rules (on the aggregate) |
|---|---|---|
| `PaymentProfile` (one per renter, id = renter id) | `PayerReference`, its `PaymentMethod` entities (brand, last 4, expiry, holder name, default, removed) | `addCard` (no duplicate fingerprint, at most 10 cards), `makeDefault`, `removeCard` (soft: `removed = true`; not the card of an open trip payment, not the last card while a trip payment is open), `ensureCanPay(method)` (not expired, not removed) |
| `TripPayment` (one per authorization) | renter, amount, method, status `AUTHORIZING → AUTHORIZED → CAPTURED → PARTLY_REFUNDED / REFUNDED`, or `VOIDED` / `FAILED`, the booking id once linked, `expiresAt` of the authorization, its `Refund` entities | `linkToBooking` (once), `capture` (only when authorized and not expired), `voidAuthorization`, `refund(amount, reason)` (never more than captured minus refunded), `refundFor(cancellation, policy)` |
| `HostEarning` | host, booking, gross, platform fee, net, `availableOn`, status `PENDING → AVAILABLE → PAID_OUT`, or `REVERSED` | created from a captured trip payment and a completed trip; reversed by a refund after payout is not allowed without a negative ledger entry |
| `Payout` | host, payout account, amount, earnings it covers, status `CREATED → SENT → PAID / FAILED` | only `AVAILABLE` earnings; one payout per host per run |
| `PayoutAccount` (one per host, id = host id) | holder, country, currency, masked bank account (last 4), `GatewayReference`, status `NOT_STARTED → PENDING_VERIFICATION → ACTIVE / RESTRICTED`, requirements still missing | `ensureCanReceivePayouts`; changing the bank account goes back to `PENDING_VERIFICATION` |
| `LedgerEntry` (append-only) | account (renter, host, platform), amount (+/-), what it is (charge, refund, fee, earning, payout), reference | never updated, never deleted |

All of them follow the project rules: one model with JPA annotations, `@Audited` with `_aud` tables in the
`payments` schema, soft delete only, typed ids, events registered in the aggregates, thin services.

Refund policy (a domain value `RefundPolicy`, versioned and copied onto the `TripPayment` at authorization time,
so a later change of policy never changes old trips):
- **Host cancels:** full refund, always. The host's penalty (if any) is a ledger entry, phase 3.
- **Renter cancels** (when Booking supports it): full refund until 24 hours before the pick-up day starts
  (`app.booking.zone`), or within 1 hour of booking; later, everything except the first day.
- **Declined or expired request, or a booking that was never placed:** the authorization is voided (nothing was charged).

## 5. How Payments and Booking work together

Dependency direction stays acyclic: **Payments depends on Booking** (its events and one query), Booking never
depends on Payments. Booking checks the authorization through a port it owns and Payments implements
(the `listing.ListingAvailability` pattern: dependency inversion).

### 5.1 Checkout (instant booking or request)

```
Browser                  Payments                                     Booking
  │ POST /v1/payments/me/trip-authorizations {listingId, start, end, paymentMethodId}
  ├──────────────────────▶ asks booking.TripQuotes.quote(listingId, start, end)  (sync query, one hop)
  │                        TripPayment.authorize → IPaymentGateway.authorize
  │◀── {authorizationId, status: AUTHORIZED | ACTION_REQUIRED, clientToken}
  │ (ACTION_REQUIRED: CardFields runs 3-D Secure in a modal, then GET .../trip-authorizations/{id})
  │ POST /v1/bookings {listingId, start, end, authorizationId}
  ├──────────────────────────────────────────────────────────────────▶ booking.PaymentAuthorizations.check(
  │                                                                       authorizationId, renterId, amount)
  │                                                                     (port in Booking's root, implemented
  │                                                                      by Payments; query only)
  │                                                                     Booking.confirm / Booking.request
  │◀──────────────────────────────────────────────────────────────────  BookingConfirmed / BookingRequested
  │                                                                     (both now carry authorizationId)
```

- `booking.TripQuotes` is a new open host service of Booking (price = daily price × days from its `CarCalendar`
  copy), so Payments never computes prices itself.
- `Booking` keeps `paymentAuthorizationId` and its rule becomes: a booking is placed only with an authorization that
  is `AUTHORIZED`, belongs to this renter, covers the price and is not linked to another booking
  (`Booking.confirm(..., PaymentGuarantee)`). The check result is a value object, so the rule stays in the aggregate.
- If placing the booking fails (dates just taken), the authorization stays unlinked; Payments' job voids unlinked
  authorizations after 30 minutes.

### 5.2 Events Payments listens to (all `@ApplicationModuleListener`, idempotent)

| Booking event | Payments does |
|---|---|
| `BookingConfirmed` (instant, or a request the host accepted) | link the authorization to the booking (if not yet), **capture** |
| `BookingRequested` | link the authorization to the booking (it stays a hold; the host has 24 h, the hold lasts 7 days) |
| `BookingDeclined`, `BookingRequestExpired` | **void** the authorization |
| `BookingCancelled` | before capture: void; after capture: **refund** by the trip payment's refund policy (`party = HOST`: full) |
| `BookingCompleted` | record the `HostEarning` (net = captured − refunded − platform fee), available 3 days later (dispute window) |

### 5.3 Events Payments publishes

| Event | Who listens |
|---|---|
| `PaymentMethodAdded`, `PaymentMethodRemoved` | nobody yet |
| `TripPaymentCaptured` | Notifications (receipt email to the renter) |
| `TripPaymentRefunded` (amount, full or partial) | Notifications (refund email) |
| `TripPaymentFailed` (capture failed, authorization expired) | Notifications (staff alert), later Booking may cancel |
| `HostEarningRecorded`, `PayoutSent`, `PayoutFailed` | Notifications (host emails) |
| `PayoutAccountActivated`, `PayoutAccountRestricted` | nobody (Hosts asks through its port, section 9) |

A capture that fails is not silently ignored: the `TripPayment` becomes `FAILED`, `TripPaymentFailed` is published,
and staff decide (phase 1: email; later: Booking cancels with reason `PAYMENT_FAILED`).

## 6. REST API (in-house, provider-neutral)

Renter (realm `renters`, role RENTER):

| Method and path | What |
|---|---|
| `GET /api/v1/payments/me/payment-methods` | `[{id, brand, last4, expMonth, expYear, holderName, isDefault, canRemove, removalBlockedReason}]` |
| `POST /api/v1/payments/me/card-setups` | starts saving a card: `{setupId, clientToken}` (the token is opaque to the frontend's components; only `provider/` uses it) |
| `POST /api/v1/payments/me/payment-methods` `{setupId}` | finishes saving it, returns the list |
| `PUT /api/v1/payments/me/default-payment-method` `{paymentMethodId}` | makes a card the default, returns the list |
| `POST /api/v1/payments/me/payment-methods/{id}/removal` | removes a card (soft), returns the list |
| `POST /api/v1/payments/me/trip-authorizations` | section 5.1 |
| `GET /api/v1/payments/me/trip-authorizations/{id}` | status after 3-D Secure |
| `GET /api/v1/payments/me/trip-payments` | history: car, dates, amount, captured, refunded, status, card |

Host (realm `hosts`, role HOST):

| Method and path | What |
|---|---|
| `GET /api/v1/payments/host/payout-account` | `{status, holderName, country, currency, bankLast4, missing: [...]}` |
| `PUT /api/v1/payments/host/payout-account` `{accountHolder, iban, country, dateOfBirth, address}` | creates or changes it (back to `PENDING_VERIFICATION`) |
| `GET /api/v1/payments/host/earnings-summary` | pending, available, paid out this year |
| `GET /api/v1/payments/host/payouts` | `[{id, amount, status, sentAt, paidAt, bankLast4, trips}]` |

Public: `POST /api/v1/webhooks/payments` (signature checked by the adapter).
Staff (later): refunds by hand, payout holds, disputes.

The Settings → Payments tab in the frontend is already built against these shapes (`features/payments/models`).
Until the backend exists the tab shows "Payments are not switched on yet" when the API answers 404.

## 7. Frontend flows

- **Settings → Payments (renter):** saved cards (default badge, remove with `AlertDialog`, make default), "Add card"
  dialog with `CardFields` and a cardholder name (React Hook Form + zod), trip payment history table.
- **Settings → Payouts (host):** payout account card (status badge, masked IBAN, missing requirements), edit form
  (RHF + zod, IBAN checked like `hosts.PayoutAccount`), earnings summary, payouts table.
- **Checkout:** card picker (saved cards + "Add card"), then "Book instantly" / "Send request" first creates the
  trip authorization, completes 3-D Secure if asked, then places the booking with the authorization id.
- **Trip page:** "Payment" section: authorized / charged / refunded amounts.

## 8. Build order

1. **Phase 1, fake gateway end to end:** module skeleton, schema `payments` (+ `_aud`), `PaymentProfile` with the
   fake gateway, card setup endpoints, Settings → Payments working locally without any provider.
2. **Phase 2, trip payments:** `TripQuotes` in Booking, `PaymentAuthorizations` port in Booking, `TripPayment`,
   checkout flow, capture/void/refund listeners, Notifications emails.
3. **Phase 3, Stripe test mode adapter:** `StripePaymentGateway`, webhook, `CardFields` Stripe implementation with
   the Appearance API, 3-D Secure test cards.
4. **Phase 4, payouts:** `PayoutAccount` moves from Hosts to Payments (section 9), `HostEarning`, payout job,
   ledger, host payouts screen.
5. **Phase 5, before going live:** pick the live setup (section 3), security deposits (a second authorization
   before pick-up), disputes, staff tools.

## 9. Changes in other modules

- **Booking:** `Booking.paymentAuthorizationId`; port `booking.PaymentAuthorizations` (implemented by Payments);
  open host service `booking.TripQuotes`; `BookingConfirmed` and `BookingRequested` gain `authorizationId`
  (additive change of the published events).
- **Hosts:** today `HostAccount.payoutAccount` stores an IBAN without a provider. It moves to Payments, where the
  provider verifies it. Hosts keeps the onboarding item `PAYOUT_ACCOUNT` but asks Payments through a port it owns,
  `hosts.PayoutReadiness.isReady(hostId)`, implemented by Payments (Payments → Hosts; Hosts never depends on
  Payments, so there is no cycle: Payments → Booking → Listing → Hosts). The column stays and is no longer mapped,
  like `listing.photo_urls`.
- **Notifications:** listens to Payments' events; new email templates `TRIP_PAYMENT_RECEIPT`, `TRIP_REFUNDED`,
  `PAYOUT_SENT`, `PAYOUT_FAILED` (category "trip updates").
- **Frontend checkout:** card picker and the authorize-then-book flow.

## 10. Open questions for Marko

1. Live setup: US/UK company with Stripe, or a local acquirer (cPay/Monri) with bank-transfer payouts? (Section 3.)
2. Platform fee: a fixed percentage of the trip price (Turo-style 15–40 % depending on the protection plan), or a
   renter-side service fee on top of the price?
3. Payout timing: 3 days after the trip ends, weekly batches, or on request?
4. Security deposit at pick-up: yes or no for v1?
