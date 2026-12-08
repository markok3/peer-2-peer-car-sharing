# Damage claims v3: collecting unpaid claims

Follows `damage-claims-v2-resolution-centre-and-payment.md`. Asked by Marko on 2026-12-08 ("what if he doesn't pay on
his own?" ... "Do it yeah like the big platforms").

## 1. The problem

In v2 a claim the renter accepted, or that our team approved, becomes a `ClaimCharge` that waits until the renter pays
it in the Resolution centre. Nothing happens if they never do: the host is never paid and the renter keeps booking.

## 2. What the big platforms do

- **Turo** sends a breakdown and charges the card on file for the balance owed. When the card fails, the invoice
  becomes unpaid, the guest is emailed to update their card, and Turo retries automatically over the following weeks.
  An account Turo can't collect from goes to collections. Turo also offers payment plans for large claims.
  ([Turo: what to expect during the damage claim process](https://help.turo.com/en_us/what-to-expect-during-the-turo-damage-claim-process-us-guests-HJhZBElNc.md),
  [Turo: how to pay an invoice or unpaid balance](https://help.turo.com/en_us/how-to-pay-an-invoice-or-unpaid-balance-guests-ryLNV4g4c.md),
  [Turo: payment plans for damage claims](https://help.turo.com/en_us/payment-plans-for-damage-claims-r1O2jEmykl.md))
- **Airbnb** (Resolution Center, AirCover): the guest gets time to pay; when they don't, Airbnb steps in, pays the
  host and pursues the guest itself.
- **Getaround and traditional rental companies** take a deposit or hold on the card at the start of the trip and take
  the damage fee from it.
- **Stripe and SCA (EU cards):** a card saved with a SetupIntent (`usage=off_session`, which ours already are) can be
  charged later without the customer as a merchant-initiated transaction, when the customer agreed to it (a mandate).
  The bank may still ask for authentication; then the customer has to come back and confirm the payment themselves.
  ([Stripe: SCA exemptions](https://docs.stripe.com/payments/3d-secure/strong-customer-authentication-exemptions),
  [Stripe: designing payment flows for SCA](https://stripe.com/guides/sca-payment-flows))

## 3. What we build

Like Turo for the collection, like Airbnb for the host: the host is never left waiting for a renter who won't pay.

### 3.1 Consent at checkout (the mandate)

The renter agrees, when they pay for a trip, that "if I accept a damage claim for this trip or our team decides I owe
an amount, and I don't pay it within 7 days, my saved card may be charged for it". Checkout has a required checkbox
with that text. `POST /payments/me/trip-authorizations` takes `claimChargesConsent: true`, and the `TripPayment`
keeps the terms' version and when they were accepted (`claim_terms_version`, `claim_terms_accepted_at`). Trips paid
before v3 have no consent: their claims are never charged automatically (everything else below still applies).

### 3.2 The collection timeline (`ClaimCollectionPolicy`, versioned value object, V1)

Counted from `dueSince` (when the claim became payable), all in Payments:

| Day | What happens | Who learns |
|---|---|---|
| 0 | The charge opens (v2). The renter can pay in the Resolution centre. | renter (claims' email) |
| 5 | **Reminder:** "pay by day 7, or we charge your card ending 4242" (with consent) / "pay by day 7 or you can't book" (without). | renter (email) |
| 7 | **Overdue.** The renter can no longer book (3.3). With consent: **automatic charge** of the saved card. | renter (email), support case (line) |
| 10, 13 | With consent: two more automatic tries when the earlier one failed (3 in all). | renter (email on each failure) |
| 14 | **Escalation:** the support case opens with "consider suspending the renter (unpaid damage claim)". Staff decide. | staff |
| 30 | **The platform pays the host** from the protection fund (3.5). The renter still owes it. | host (earning), support case (line) |

A renter can pay in the Resolution centre at any time, also after day 30.

**Automatic charge.** The card is the one that paid for the trip, or the renter's default card if that one was
removed or expired. It is a new attempt of the same `ClaimCharge` (`claim-charge:<id>:<attempt>` idempotency key,
counted toward `MAX_ATTEMPTS`), sent off-session (Stripe: `off_session=true`, `confirm=true`). Outcomes:

- **Paid:** `ClaimChargePaid` with `automatic = true`; the renter gets a receipt email.
- **The bank asks for authentication** (Stripe `authentication_required`) or **declines**: the charge is `DUE`
  again with the bank's reason, the renter is emailed to pay in the Resolution centre (where 3-D Secure works), and the
  next try is 3 days later. After the third automatic try, no more tries; the renter can still pay themselves.

Each step happens once per charge (`reminded_at`, `overdue_at`, `auto_attempts`, `next_auto_charge_at`,
`escalated_at`, `covered_at`) and is decided by the aggregate (`ClaimCharge.collectionStep(now, policy)`), so the job
only runs it. `ClaimCollectionJob` (`app.payments.claim-collection-check`, every 15 minutes) handles each due charge
in its own transaction; the provider is called outside any transaction, like every other payment.

### 3.3 No booking while a claim is overdue

Payments refuses a new trip payment (`POST /payments/me/trip-authorizations`) while the renter has an overdue,
unpaid claim charge (`ClaimDebts.ensureNoneOverdue`: 422 "You have an unpaid damage claim of €150.00. Pay it in the
Resolution centre to book again."). A booking needs a trip payment, so nothing else changes in Booking (Booking never
learns about claims: no new dependency). The Resolution centre shows the renter that booking is paused and why.

### 3.4 Escalation to our team

Support already keeps a case following each claim. New Payments events move it:

- `ClaimChargeOverdue` adds a line ("the renter didn't pay within 7 days; they can't book until they do").
- `ClaimChargeEscalated` (day 14) opens the case (its reply clock starts) with "consider suspending the renter".
  Suspension stays a staff decision, with the new restriction reason `UNPAID_CLAIM`.
- `ClaimChargeCoveredByPlatform` and a later payment add lines.

### 3.5 The platform pays the host (protection fund)

On day 30 Payments publishes `ClaimChargeCoveredByPlatform`. Balances credits the host as if the renter had paid: a
`CLAIM` earning (released and paid out like any other, no source charge) and the ledger entry `CLAIM_COVERED`
(`PROTECTION_FUND` debit, `HOST_PENDING:<host>` credit). The new ledger account `PROTECTION_FUND` is the platform's
cost of covering hosts (a debit balance). The renter's debt stays: the charge stays unpaid, booking stays paused, and
the case stays with staff (collection agency later). When the renter pays after that, `ClaimChargePaid` says
`coveredByPlatform = true` and Balances books `CLAIM_RECOVERED` (`PROVIDER_CLEARING` debit, `PROTECTION_FUND` credit)
instead of a second earning.

### 3.6 What everyone sees

- **Renter, Resolution centre:** what they owe, by when, "we'll charge your card ending 4242 on 15 Dec", overdue and
  "booking is paused until you pay", the last failure.
- **Renter, checkout:** the consent checkbox; the 422 when a claim is overdue.
- **Staff, claim page:** the payment with due date, automatic tries, overdue, escalated and covered.
- **Host:** nothing new until the money arrives (paid or covered).

## 4. Changes by module

| Module | Change |
|---|---|
| payments | `TripPayment` consent (V144), `ClaimCharge` collection fields and steps, `ClaimCollectionPolicy`, `ClaimDebts`, `ClaimCollectionJob`, `IPaymentGateway.chargeClaimOffSession`, events `ClaimChargeReminderIssued`, `ClaimChargeOverdue`, `ClaimAutoChargeFailed`, `ClaimChargeEscalated`, `ClaimChargeCoveredByPlatform`; `ClaimChargePaid` gains `automatic` and `coveredByPlatform` |
| balances | `PROTECTION_FUND`, entries `CLAIM_COVERED` and `CLAIM_RECOVERED` (V145) |
| support | lines and stages for the new events; `ClaimCaseStage.UNCHANGED` (a line only) |
| renters | restriction reason `UNPAID_CLAIM` |
| notifications | `CLAIM_PAYMENT_REMINDER`, `CLAIM_PAYMENT_OVERDUE`, `CLAIM_AUTO_CHARGE_FAILED`, `CLAIM_AUTO_CHARGED` (renter) |
| claims | `ClaimPayment` gains the collection state for responses (via the port) |
| frontends | checkout consent, Resolution centre states, staff claim page and the new restriction reason |

## 5. Later (not built now)

- **Security deposit:** a hold on the renter's card for the trip (for example €300, released a few days after the trip
  unless a claim is filed), like Getaround and rental companies. Better for debit cards, which are common in North
  Macedonia, but it holds the renter's money; decide the amount and whether hosts choose it.
- **Payment plans** for large claims (Turo).
- **Collection agency** hand-off and reporting.
- Insurance subrogation.
