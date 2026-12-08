# Security deposit v1: plan

Date: 2026-12-08. Asked by Marko: "how hard will it be to build something like users choosing to have deposit for
their bookings?" and "they should hold the charge until the car is in rent plus the days. I even think the payment
should be released 24 hour after return if there are no disputes". Then: "okay do a planning phase and after that
begin building this".

This is the first iteration. Later changes go into new files (`security-deposit-v2-...`), this one is never
overwritten.

## 1. What the big platforms do (checked 2026-12-08)

| Platform | Who sets it | When it is held | When it is released | With damage |
|---|---|---|---|---|
| Turo (US, UK, CA, AU) | Turo, by car class and area ($200 to $750) | shown at checkout | 80 hours after the trip ends, if no damage was reported and no invoice is unpaid | kept until the claim is settled, applied to the repair cost, the rest charged or refunded |
| Turo (France) | Turo (400 € pre-authorization, 400/600 € deposit) | "before the start of the trip", by card | pre-authorization released 10 days after it was made if not used | the platform collects all or part of it |
| Getaround | the platform | at the start of the rental | about 5 days after the rental, if the owner reported no incident; at once on cancellation | kept |
| Outdoorsy | the host | before the trip | about 7 days after | the hold is released and a separate charge is made for the claim |

Sources: Turo help "Security deposits" (US, France), Getaround's replies on Trustpilot, Outdoorsy help "What is the
security deposit".

**Card holds expire.** Stripe (docs "Place a hold on a payment method", "Extended authorizations"): an online card
hold can be captured for **7 days** when the customer is present (customer-initiated), for Visa only **about 4 days
and 18 hours** when it is made without them (merchant-initiated). After that Stripe releases it and the payment is
`canceled`. **Extended authorization** (`request_extended_authorization=if_available`, manual capture) gives up to
30 days for vehicle rental on Visa, Mastercard, Amex and Discover, but only on IC+ pricing (blended pricing needs
Stripe support) and only where the final amount is not known yet, which is exactly a deposit. Stripe tells the real
limit per hold in `capture_before`. Partial capture is allowed (`amount_to_capture`); the rest is released.

## 2. What we build (Marko's rules)

1. **The host chooses** an optional deposit per car: none, or a whole amount from 50 to 3,000 EUR. Renters see it on
   the car page and at checkout before they book. A booking keeps the deposit it was booked with; changing it later
   only affects new bookings.
2. **Held from pick-up through the trip.** The renter places the hold on their card themselves from the day before the
   pick-up day until they start the trip (on-session, so 3-D Secure can run and the hold lasts the full 7 days). The
   trip can't start without it ("Hold the deposit" comes before "Start trip").
3. **Released 24 hours after the return**, unless the host filed a damage claim by then. Hosts keep their 72 hours to
   file a claim; a claim filed after the deposit was released is collected the normal way (claims v3: Resolution
   centre, reminders, automatic charges with consent).
4. **A claim keeps the hold.** When the renter accepts the claim or our team approves an amount, the deposit pays it
   first: we capture `min(owed, deposit)` from the hold (the rest is released by the capture) and the renter owes only
   the remainder through the Resolution centre. A denied or withdrawn claim releases the hold.
5. **Holds that would expire.**
   - During the trip (and until release): **renewed** without the renter (a new merchant-initiated hold on the same
     card, then the old one is released). If the bank refuses, the renter is asked to renew it in the app; if the old
     hold runs out first, the deposit **lapses** (the trip goes on, claims fall back to claims v3).
   - While a claim is open: **charge and refund**. Shortly before the hold expires we capture
     `min(claimed, deposit)` and keep it as the renter's money held for the claim; when the claim settles we use what
     is owed and refund the rest (all of it when the claim is denied or withdrawn).
   - Extended authorization is requested when `app.payments.deposit.extended-authorization=true` (only once the
     Stripe account has IC+ pricing), so renewals become rare. Off by default: the standard 7 days apply.
6. **Consent.** The checkout sentence (claims v3) also covers the deposit: the renter agrees that the deposit hold may
   be renewed on their card and used toward damage they accept or our team approves. Terms version 2.

## 3. Who owns what (modules)

- **Listing** owns the offer: `Listing.securityDeposit` (`Money`, `NULL` = none), changed by
  `Listing.changeSecurityDeposit` (owner only, 50..3000 whole EUR, in the listing's currency). Event
  `ListingSecurityDepositChanged` (active cars), and `CarListed` carries `securityDeposit`. API
  `PUT /api/v1/listings/{id}/security-deposit` `{amount | null}`; `ListingResponse` and `PublicListingResponse` carry
  it.
- **Booking** copies it: `CarCalendar.securityDeposit` (from the two events), each `Booking.securityDeposit` when it is
  placed. `TripQuote.securityDeposit` (Payments shows it at checkout), `BookingConfirmed.securityDeposit` (Payments
  opens the deposit), `BookingResponse.securityDeposit`. Booking owns the port **`booking.TripDeposits`**
  (`isSecured(bookingId)`), implemented by Payments, and `Booking.startTrip` refuses to start a trip with a deposit
  that isn't secured (bookings from before v1 have none).
- **Payments** owns the money: aggregate **`SecurityDeposit`** (`payments.security_deposits`, id = booking id,
  audited), opened from `BookingConfirmed` when the booking has a deposit. Statuses:
  `AWAITING_HOLD → HOLDING (renter's attempt, 3-D Secure: ACTION_REQUIRED) → HELD → RELEASED | APPLIED | LAPSED |
  CANCELLED`, and `HELD → SECURED_BY_CHARGE → APPLIED` (charge and refund). It keeps the card, the current hold, its
  `holdExpiresAt` (`capture_before`), the number of holds made (renewals), `tripEndedAt`, `releaseAt`, the claim
  (`claimId`, `claimedMinor`), `capturedMinor`, `appliedMinor`, `refundedMinor` and the refund at the provider.
  Every provider call is made outside a transaction with idempotency keys
  `deposit:<booking>:hold:<n>`, `deposit:<booking>:release:<n>`, `deposit:<booking>:capture`,
  `deposit:<booking>:refund`.
  - `BookingConfirmed` → open; `BookingCancelled` → cancel (release the hold if one was placed);
    `BookingCompleted` → `releaseAt = completion + 24 h` (`app.payments.deposit.release-after`).
  - Claims' `DamageClaimFiled` → keep the hold for the claim when it came before the release;
    `DamageClaimWithdrawn` and a decision of 0 → release (or refund what was secured);
    `DamageClaimAnswered` (accepted) and `DamageClaimDecided` (> 0) → apply the deposit first, then open the
    `ClaimCharge` for the remainder only (`ClaimCharge.depositMinor`; fully covered = paid at once).
  - `SecurityDepositJob` (`app.payments.deposit-check`, 15 minutes) per open deposit: release when due, renew a hold
    near its end (`app.payments.deposit.renew-before`, 24 h), secure by charge when a claim is open, lapse an expired
    hold.
  - API: `GET /api/v1/payments/trip-deposits/{bookingId}` (the trip's renter or host),
    `POST /payments/me/trip-deposits/{bookingId}/hold` `{paymentMethodId?}` (RENTER; default = the trip's card) and
    `POST /payments/me/trip-deposits/{bookingId}/confirmation` (after 3-D Secure). Webhooks about a deposit's hold
    re-read it from the provider.
  - Events: `SecurityDepositHeld`, `SecurityDepositRenewalFailed`, `SecurityDepositReleased`,
    `SecurityDepositKeptForClaim`, `SecurityDepositCaptured` (money taken at the provider),
    `SecurityDepositApplied` (money given to the claim), `SecurityDepositRefunded`, `SecurityDepositLapsed`.
  - Staff: `StaffTripPaymentResponse.deposit` on the trip payment page.
- **Balances** books it. New liability account `RENTER_DEPOSITS` (renters' money we hold):
  `DEPOSIT_CAPTURED` (`PROVIDER_CLEARING` debit, `RENTER_DEPOSITS` credit, provider ref = the charge),
  `DEPOSIT_APPLIED` (`RENTER_DEPOSITS` debit, `HOST_PENDING:<host>` credit; a `HostEarning` of kind `DEPOSIT`, no fee,
  transfer group `claim_<id>`, released and paid out like a claim earning) and `DEPOSIT_REFUNDED` (`RENTER_DEPOSITS`
  debit, `PROVIDER_CLEARING` credit, provider ref = the refund). The reconciliation checks the charge and the refund
  like every other provider object. A claim can now have two earnings (`DEPOSIT` and `CLAIM`): the unique index moves
  from `claim_id` to `(claim_id, kind)`.
- **Claims** shows it: `claims.ClaimPayment.depositMinor` ("€300 taken from the deposit, €200 left to pay").
- **Notifications** emails the renter: deposit held, renewal refused (renew it in the app), released, kept for a claim,
  used for a claim (and what is left), lapsed. The host sees the status on the trip page.
- **Support**: the claim's case gets a line when the deposit pays (part of) the claim.

## 4. Frontends

- **Host** (main app): "Security deposit" on the car's pricing page (none or an amount), and the deposit's status on
  the trip page.
- **Renter**: the deposit on the car page and checkout (with when it is held and released), a "Hold the deposit" card
  on the trip page before "Start trip" (saved card, 3-D Secure), its status during and after the trip, and the deposit
  part of a claim in the Resolution centre.
- **Staff console**: the deposit on the trip page (status, card, hold until, released, captured, applied, refunded)
  and on the claim page.

## 5. Not in v1

Deposits set by the platform (Turo's rules by car class), waiving the deposit for renters with a good record, letting
the host change a deposit of an existing booking, deposits in other currencies, a deposit for delivery-only trips
being held earlier than the day before pick-up, using the deposit for things other than damage (fuel, tolls, late
return).

## 6. Database

Flyway V150–V159: V150 listing (`security_deposit_*`), V151 booking (calendar and booking copies), V152 payments
(`security_deposits` + `_aud`, `claim_charges.deposit_minor`, terms version), V153 balances (earning kind `DEPOSIT`,
unique `(claim_id, kind)`).
