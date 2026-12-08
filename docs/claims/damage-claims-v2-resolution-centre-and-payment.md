# Damage claims v2: support case, resolution centre and payment

Follows `docs/support/support-system-v6-plan-staff-actions-claims-audit.md` (slice 3, claims v1). Claims v1 let a host
claim repair costs after a trip, the renter accept or dispute, and our team decide. It stopped at the decision:
"settlement is arranged by support". v2 closes the loop.

Marko's asks (2026-12-08): should a claim go straight to support? A tab for disputes in the app, where payment
happens. How do bigger platforms do this?

## 1. How bigger platforms do it

| | Airbnb (Resolution Center) | Turo (damage claims) | Getaround |
|---|---|---|---|
| Who starts | Host requests money in the Resolution Center, up to 14 days after check-out (60 for some cases) | Host reports damage within 24 h of the trip's end, then files the claim with photos and repair estimate | Owner reports damage after the trip |
| Other side | Guest has 72 h to pay or decline | Guest is notified, can accept or dispute | Renter notified, can dispute |
| No answer or dispute | Either side asks Airbnb to step in; a support agent decides | Turo's claims team decides | Getaround's team decides |
| Where it lives | One "Resolution Center" page per user listing every request with status and deadline | Claim page linked from the trip, list under the trip history | Claims inbox |
| How money moves | Guest pays inside the Resolution Center with the card on file; host gets it with their next payout | Turo charges the guest's card on file; the host is reimbursed through payouts | Charged to the renter's card |
| Support | Every escalated request is a support case owned by an agent | Claims team works a claims queue | Support team |

What we take from them:
- **A claim is support's work from the start**, like an escalated Airbnb request: filing it opens a staff-only case, so
  the claim shows in the support queue, its history is in one place, and an agent owns the decision.
- **One place for the user**: a "Resolution centre" page lists every claim of the account with status, deadline,
  amount and what to do next (answer, pay, withdraw). The trip page still links to its claim.
- **Payment in the app**: the renter pays an accepted or decided amount with a saved card; the host gets it in their
  balance and with their next payout, like a trip earning. No platform fee on damage money.
- We do not charge the card automatically (Turo does; it needs the renter's consent to off-session charges and a
  deposit model). The renter pays themselves, with 3-D Secure when the bank asks. Charging automatically, deposits
  and collections are left for later.

## 2. Flow

```
Host files ─▶ DamageClaimFiled ─▶ Support opens internal case (ON HOLD: waiting for the renter)
Renter accepts ─▶ DamageClaimAnswered(ACCEPTED) ─▶ Payments: ClaimCharge DUE (claimed amount)
                                                ─▶ Support: line, still on hold (waiting for payment)
Renter disputes / no answer ─▶ DamageClaimAnswered(DISPUTED|NO_ANSWER) ─▶ Support: case OPEN, SLA running ("decide")
Staff decide ─▶ DamageClaimDecided ─▶ approved > 0: Payments ClaimCharge DUE (approved amount), Support on hold
                                   └▶ denied: Support solves the case
Host withdraws ─▶ DamageClaimWithdrawn ─▶ Support solves the case (a DUE charge cannot exist: only FILED/IN_REVIEW can be withdrawn)
Renter pays ─▶ ClaimChargePaid ─▶ Balances: host earning of kind CLAIM (no fee), ledger CLAIM_PAID
                               └▶ Support: line, case solved
```

## 3. Support: a case per claim

- `support.cases.claim_id` (V140): the claim a case is about, unique. `SupportCase.openForClaim` (factory): internal,
  origin `SYSTEM`, topic `DAMAGE`, requester = the host, the trip, priority `NORMAL`, status `ON_HOLD` (nothing to do
  while the renter may still answer), first line describes the claim.
- `SupportCase.claimProgressed(entryId, line, ClaimCaseStage, sla, now)` keeps the case in step with the claim:
  `WAITING` (on hold, clock stopped), `NEEDS_DECISION` (open, clock started, a solved case reopens),
  `SETTLED` (solved, no email: internal). A closed case only ignores it.
- Each line comes from one event: `support.case_entries.source_event_id` (V140, unique) makes redelivered events
  harmless. An event that arrives before the case exists is rethrown, so the publication is retried.
- Listener `ClaimEventsListener` (bean `supportClaimEventsListener`) on `claims :: events` and `ClaimChargePaid`
  (`payments :: events`). Support gains `claims :: events` in `allowedDependencies`.
- Staff case responses carry `claimId`; `GET /admin/support/cases?claimId=` finds the case of a claim. The staff
  console links case ⇄ claim.

## 4. Payments: `ClaimCharge`

- Aggregate `ClaimCharge` (`payments.claim_charges`, V141, id = the claim id, audited): renter, host, booking, car
  name, amount (`Amount`, EUR), status `DUE → PROCESSING → PAID`, or `ACTION_REQUIRED` (3-D Secure) and back to `DUE`
  with `lastFailure` when the bank refuses; attempts (at most 10), the current attempt's card and intent
  (`GatewayReference`), the charge, `paidAt`.
- Opened from `DamageClaimAnswered(ACCEPTED)` (claimed amount) and `DamageClaimDecided` with an approved amount above
  0 (`ClaimEventsListener`, bean `paymentsClaimEventsListener`; idempotent by claim id).
- Paying (RENTER): `GET /api/v1/payments/me/claim-charges`, `GET /me/claim-charges/{claimId}`,
  `POST /me/claim-charges/{claimId}/payment {paymentMethodId}` (the card must be the renter's own and not expired,
  `PaymentProfile.cardToPayWith`), `POST /me/claim-charges/{claimId}/confirmation` (after 3-D Secure). Like trip
  payments: store the attempt, call the provider outside any transaction, store the answer. A new attempt first
  cancels an unfinished one, so a late 3-D Secure on an old attempt can never charge twice.
- Gateway: `IPaymentGateway.charge(ClaimChargeId, attempt, payer, card, amount)`: Stripe PaymentIntent with automatic
  capture, confirmed at once with the saved card, `use_stripe_sdk`, `transfer_group = claim_<id>`, idempotency key
  `claim-charge:<id>:<attempt>`. Fake gateway: paid at once. Webhooks about the intent re-read it
  (`refreshFromProvider` now also looks at claim charges).
- Event `ClaimChargePaid(claimId, bookingId, renterId, hostId, carName, amountMinor, currency, chargeReference,
  paidAt)`.
- Payments implements Claims' port `claims.ClaimPayments` (query: how a claim's payment stands), so Claims shows
  "paid" without depending on Payments. Payments gains `claims` and `claims :: events`.

## 5. Balances: the host is credited

- `HostEarning` gets `kind` (`TRIP`, `CLAIM`) and `claim_id` (V142): `booking_id` and `trip_payment_id` are unique only
  for trips. `HostEarning.recordClaim`: gross = net = the amount paid (`FeePolicy.NO_FEE`), straight into the dispute
  window (`releaseOn` = paid + `app.balances.release-after`), source charge = the claim's charge.
- Ledger `CLAIM_PAID` (`claim-paid:<claim>`): `PROVIDER_CLEARING` debit, `HOST_PENDING:<host>` credit, provider ref =
  the charge, so the reconciliation checks it like trip charges.
- Release and payouts work as for trips; the transfer group is `claim_<id>`. Earnings history (Performance) counts
  trips only. The earnings list shows claim money with `kind`.

## 6. Claims

- Responses (`DamageClaimResponse`, `ClaimSummaryResponse`) gain `payment` (`DUE`, `ACTION_REQUIRED`, `PROCESSING`,
  `PAID`, amount, `paidAt`) from `claims.ClaimPayments`.

## 7. Frontend

- **Resolution centre** for renters (`/resolution-centre`, account menu) and hosts (`/host/resolution-centre`,
  sidebar): every claim of the account (`GET /claims/about-me`, `GET /claims/mine`) with car, trip dates, status,
  amount, deadline and the next step (answer by, waiting for our team, pay, paid). Filters: needs action, open,
  closed. `/claims` and `/host/claims` redirect there.
- The claim page gains a payment card: the renter picks a saved card and pays; 3-D Secure opens Stripe's modal
  (`handleNextAction`), then confirmation. The host sees "Waiting for the renter's payment" / "Paid on …, added to
  your balance". The trip page still links to its claim.

## 8. Staff console

- Case page: "Damage claim" link when the case has `claimId`. Claim page: "Support case" link and the payment status.

## 9. Migrations

V140 support (`claim_id`, `source_event_id` on entries), V141 payments (`claim_charges` + `_aud`), V142 balances
(`kind`, `claim_id`, constraints, `CLAIM_PAID` entry type). V143–V149 stay reserved for claims.

## 10. How to test locally (fake gateway)

1. Book and finish a trip (same-day booking and return switches are on locally).
2. As the host, open the trip, "File a damage claim"; the staff console shows a new internal DAMAGE case, on hold.
3. As the renter, open Resolution centre → the claim → Accept. The case gets a line; the claim shows "Pay".
4. Pay with a saved card (fake: paid at once; Stripe test card `4000 0025 0000 3155` asks for 3-D Secure).
5. The case is solved; the host's Earnings show a "Damage claim" earning, available after 3 days.
6. Repeat with Dispute: the case opens for staff; decide a partial amount in the console; the renter pays that.

## 11. Not built

Charging the card without the renter, deposits, collections for unpaid claims, refunds and bank disputes of claim
charges (a dispute on a claim charge is logged, not booked), claims by renters against hosts, email to the host
when a claim is paid.
