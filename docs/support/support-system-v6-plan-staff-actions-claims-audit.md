# Support system v6: staff actions, damage claims, staff audit log, support in Messages

Iteration 6. Earlier iterations stay as they were (`support-system-v1-research.md` … `-v5-overdue-escalation-accounts.md`).

Marko asked (2026-12-08):
- staff should search accounts and act on them (suspend, terminate);
- staff should act on a car: open a case about it, cancel it, refund;
- damage claims for a car that are tracked while in process;
- support chats should be in Messages, next to the trip chats, and close when the case closes;
- a history of past claims and repairs;
- an audit log of what staff members do;
- research how other platforms do it, and add what is missing.

## 1. What v1–v5 already cover

| Marko's point | Before v6 |
|---|---|
| Search accounts | No. Staff open an account only from a case (`GET /admin/renters/{id}`, `/admin/hosts/{id}`) |
| Suspend / terminate | Suspend only (`POST /admin/…/suspension`): no reason, no message to the account, no way back, no appeal. Terminate: no |
| Case about a car | No. A case is about an account and optionally a trip |
| Cancel / refund | No staff action. Refunds come only from the refund policy (cancellation, early return) |
| Damage claims | No. The damage register (`CarDamage`) records damage found in inspections, nothing more |
| History of claims and repairs | Damage register per car for its host (`GET /car-damages/history`), not for staff |
| Support in Messages | No. A separate `/support` page |
| Staff audit log | Partly. Envers records every changed row with `changed_by = staff:<id>`, but not what staff looked at, why they acted, or one list per staff member |

v1 research (section 8 and Part B) had mapped most of these as later work. v6 builds them.

## 2. Research: how platforms do it

### Damage claims
- **Turo.** The host reports damage at most 24 hours after the trip ends, then chooses to settle with the guest
  directly or to file a claim with Turo; they can still escalate within 20 days. Before- and after-trip photos must
  carry date, time and place. A claim without before-trip photos costs the host a fee. Turo's claims team checks
  eligibility, then assesses. The guest is emailed within one business day, with instructions to respond.
  [Turo US claim process](https://help.turo.com/en_us/turos-damage-claim-process-us-hosts-SymY8VlN5.md),
  [guest side](https://help.turo.com/en_us/what-to-expect-during-the-turo-damage-claim-process-us-guests-HJhZBElNc.md)
- **Airbnb.** The host asks for money in the Resolution Center within 14 days of checkout. The guest has 24 hours to
  pay, pay part, or decline. If they don't pay in full, the host asks Airbnb to step in, and Airbnb reviews the
  evidence: photos, receipts, estimates.
  [Resolution Center](https://www.airbnb.com/help/article/767/what-is-the-resolution-center),
  [host damage](https://www.airbnb.com/help/article/1415)
- **Getaround.** The renter owes a damage fee that depends on the protection plan. No official claim timeline was
  found; renter complaints show that disputes over evidence are common.
  [Comparably FAQ](https://www.comparably.com/companies/getaround/faqs)

What we take from this:
- a claim is its own record, not a chat;
- the host files it within a short window after the trip;
- the renter gets a deadline to accept or dispute;
- staff then decide with the evidence;
- each step is time-stamped.

Our inspections already take time-stamped photos during the trip, which is better evidence than photos uploaded
afterwards.

### Restrictions and appeals
- **Turo.** Trust and safety blocks come by email. The email says whether an appeal is possible; without that, the
  decision is final. Front-line agents can't see the reason. Closures for fraud or safety are immediate.
  [Trust and safety](https://help.turo.com/en_us/trust-and-safety-issues-SJIT4Ve4q.md),
  [host closures](https://help.turo.com/en_us/turo-initiated-account-closures-hosts-H1VFT5tQp.md)
- **EU Digital Services Act.**
  - Article 17: a clear, specific **statement of reasons** for every restriction, saying what can be done about it.
  - Article 20: a free, electronic **internal complaint system**. It also covers account suspension and termination,
    and stays open at least six months after the decision.
  - Exactly which duties apply to a platform our size is *unverified* (v1 research) and needs legal advice.
  - Sources: [EU transparency database](https://transparency.dsa.ec.europa.eu/page/documentation),
    [Article 17 text](https://www.springlex.eu/en/packages/dsa/dsa-regulation/article-17/).
- We build to the DSA: a reason code and a statement sent to the account, an appeal through a support case for six
  months, and someone other than the decider handles the appeal.

### Support in the inbox
- Airbnb's Messages tab holds hosting, travelling **and support** threads, with a filter for each.
- A closed thread reads "This conversation is closed". To write again, the user opens a new case.
- [Airbnb inbox](https://airbnb.com/help/article/3558)

### Staff audit log
- Keep the agent's own identity on every action; never "log in as the user".
- Log who, what, which account, the reason and the case reference.
- Log **views** of personal data too, as Zendesk's access log records agent views of tickets and profiles.
- Make the log append-only and keep it at least 12 months (a common SOC 2 baseline; SOC 2 sets no fixed period).
- Sources: [WorkOS](https://workos.com/blog/support-impersonation-delegated-sessions),
  [Okta](https://support.okta.com/help/s/article/Auditing-customer-support-actions-in-your-Okta-tenant-using-System-Log),
  [Bytebase](https://www.bytebase.com/blog/soc2-audit-logging/),
  [NCSC](https://ncsc.gov.uk/collection/secure-system-administration/log-and-audit-administration-activities).
- Riskier actions (terminate, large refunds) need a senior role; finance and regulated actions often need a second
  approver.

### Extras worth adding (beyond Marko's list)
- Statement of reasons and appeal (DSA), above.
- A **supervisor** staff role for the risky actions and for reading the audit log.
- A **goodwill refund limit** for agents; above it, a supervisor.
- **Evidence side by side**: staff see both inspections of a trip next to the claim.
- **Account 360**: one staff page per account with its restriction, cases, trips, cars, claims and the audit
  entries about it.
- Later: linked-account detection, account notes and flags, dual approval, a claims fee for hosts without photos.

## 3. Scope, in slices

Each slice is built, checked, committed and merged on its own.

| Slice | Contents |
|---|---|
| **1. Accounts and audit** | Supervisor role; staff audit log; account search; suspend, terminate, reinstate with reason and statement; appeal cases; emails to the account; staff console Accounts and Audit log; main app banner with an Appeal button |
| **2. Cars and trips** | Staff search and read of listings and bookings; remove and restore a listing; cancel a trip (full refund); goodwill refund (borne by the platform); cases about a car; staff console Car and Trip pages with both inspections |
| **3. Claims and history** | New `claims` module; host files a claim after a trip; renter accepts or disputes; staff decide; car history of claims and damage for staff and the host; screens in both apps |
| **4. Support in Messages** | Support cases inside the Messages inbox (renters and hosts) under a Support filter; a closed case reads "This case is closed"; `/support` redirects there |

## 4. Slice 1: accounts and the staff audit log

### Supervisor role
- The `staff` realm gets a second realm role, `SUPERVISOR`, given to `admin@example.com`. Existing Keycloak instances
  get it from `scripts/keycloak-staff-roles.sh`.
- `RealmJwtAuthenticationConverter` grants `ROLE_SUPERVISOR` next to `ROLE_STAFF`, only on staff-realm tokens and only
  together with `STAFF`. The allow-list of extra roles is per kind: `AccountKind.extraRoles()`.
- Supervisor only:
  - terminate an account;
  - goodwill refunds above the agent limit;
  - reading the audit log.

### Staff audit log (shared kernel, technical)
- Where: `audit.staff_actions`, append-only (triggers refuse UPDATE and DELETE, like the ledger) and not
  Envers-audited (it is its own history).
- `StaffActionRecorder` is a `HandlerInterceptor` on `/api/v1/admin/**`. It records:
  - who: the staff id and name from the token;
  - what: the method, the route pattern (`/api/v1/admin/renters/{renterId}/suspension`) and the action name derived
    from it;
  - which: the target (kind and id, from the path variables);
  - the case id, when the request names one (`X-Support-Case` header or the `caseId` field);
  - the HTTP status;
  - the request body of writes, cut to 2,000 characters. This is staff-written text such as reasons and statements;
    card data never passes here;
  - the client IP and the time.
- Views: GETs of one account, booking, listing, claim or case are recorded as `VIEW`, once per staff member and target
  every 10 minutes (deduplicated in memory). Queue and list polling is not recorded.
- `GET /api/v1/admin/audit-log?staffId=&targetKind=&targetId=&from=&to=&page=` (SUPERVISOR). Reading the log is itself
  recorded.
- Envers keeps recording the row changes, as now. Together they answer what changed, who changed it, why, and what
  staff looked at.

### Account restrictions (Renters and Hosts, each in its own aggregate)
- `AccountRestriction` is an embedded value object:
  - `kind` (`SUSPENSION`, `TERMINATION`);
  - `reason` (`RestrictionReason`: `FRAUD`, `SAFETY`, `POLICY_BREACH`, `PAYMENT_ABUSE`, `FALSE_IDENTITY`, `OTHER`);
  - `statement` (20–2,000 characters, written to the account; required by DSA Article 17);
  - `decidedBy` (staff id), `decidedAt`;
  - `appealUntil` (`decidedAt` + 6 months).
- New status `TERMINATED` for both kinds. It is not final: an appeal can reinstate. `CLOSED` stays "closed by the
  owner, final".
- Methods:
  - `suspend(restriction)`;
  - `terminate(restriction)`;
  - `reinstate(staffId, note)`: back to the status before the restriction (`ACTIVE`, or `ONBOARDING` for a host);
    the restriction moves to history through Envers.
- Rules in the aggregate:
  - only an open account can be restricted;
  - a suspended account can be terminated;
  - only a restricted account can be reinstated;
  - a closed account is never changed.
- Events: `RenterSuspended` / `HostSuspended` gain `reason`, `statement`, `decidedBy` and `appealUntil`. The fields
  are added at the end and are null on older events.
- New events:
  - `RenterTerminated`, `HostTerminated` (same fields);
  - `RenterReinstated`, `HostReinstated`.
- Who reacts:
  - Booking: terminated means it can't book (like suspended); reinstated means its `Renter` copy may book again.
  - Listing: terminated is like closed (delist); reinstated means its `Host` copy may list again (cars stay delisted
    until the host relists them).
  - Support: marks the account's cases `TERMINATED` and remembers `restrictedBy`; reinstated clears it, with a system
    line.
  - Notifications emails the statement of reasons and how to appeal (`ACCOUNT_SUSPENDED`, `ACCOUNT_TERMINATED`,
    `ACCOUNT_REINSTATED`; all `ACCOUNT`).
- Search: `GET /api/v1/admin/renters?q=` and `/admin/hosts?q=`, matching part of the name or email, or exactly the
  id. Paged, 20 per page.
- Actions:
  - `POST /admin/{renters|hosts}/{id}/suspension` `{reason, statement}`;
  - `POST /admin/{renters|hosts}/{id}/termination` (SUPERVISOR);
  - `POST /admin/{renters|hosts}/{id}/reinstatement` `{note}`.
- The account responses show `restriction`.

### Appeals (Support)
- New `CaseTopic.APPEAL`. A restricted or terminated account may open it until `appealUntil`. It is the one case a
  terminated account may open.
- The case's priority is high.
- The aggregate refuses to assign an appeal to, or let it be answered by, the staff member who made the decision
  (`restrictedBy`).
- Reinstating is the account action; the agent then solves the case.
- A terminated account takes replies (unlike `CLOSED`). The v5 notes-only rule stays for `CLOSED`.

## 5. Slice 2: cars and trips

### Listing
- `GET /api/v1/admin/listings?q=&hostId=&status=` and `GET /admin/listings/{id}`: the full listing, including the
  exact location.
- `POST /admin/listings/{id}/removal` `{reason, statement}`:
  - `Listing.removeByStaff` sets the new status `REMOVED`;
  - the host can't relist until staff restores it;
  - it publishes `ListingDelisted`, so Booking closes the calendar and Favourites shows "not available";
  - plus `ListingRemoved`, which Notifications uses to email the host the statement.
- `POST /admin/listings/{id}/restoration`: back to `PAUSED`, then the host relists.

### Booking
- `GET /api/v1/admin/bookings?renterId=&hostId=&listingId=&status=` and `GET /admin/bookings/{id}`.
- `POST /admin/bookings/{id}/cancellation` `{reason, message}`:
  - `Booking.cancelBySupport` (new `CancellingParty.SUPPORT`, before the trip starts or, for a trip that never
    really started, during it);
  - `BookingCancelled` with `party = SUPPORT`;
  - Payments refunds everything (`CancellingSide.SUPPORT` in `RefundPolicy`);
  - Balances reverses the earning as for a host cancellation, and the host's reliability doesn't count it.

### Payments
- `GET /api/v1/admin/trip-payments?bookingId=`: charged, refunded, refunds with reasons, disputes.
- `POST /admin/trip-payments/{id}/goodwill-refunds` `{amount, reason, caseId}`:
  - `TripPayment.refundGoodwill` adds a `Refund` with reason `GOODWILL`;
  - at most what was charged minus what was refunded;
  - at most €100 per trip in total for agents (`app.payments.goodwill-agent-limit`); above that, a supervisor.
- **The platform bears goodwill refunds:**
  - Balances books them `PLATFORM_LOSSES` debit, `PROVIDER_CLEARING` credit (`GOODWILL_REFUNDED`);
  - the host's earning doesn't change;
  - this matches Marko's chargeback decision of 2026-12-07.

### Inspections
- `GET /api/v1/admin/trip-inspections/{bookingId}`: both inspections, for evidence.
- `GET /admin/car-damages?listingId=`: every damage, repaired too.

### Support
- A case may be about a car: `CaseListing` (listing id, car name), from `listing.ListedCars`.
- Staff open cases about any car; a host opens one about their own car (`ListedCarSnapshot` gains `hostId`).
- `GET /admin/support/cases?listingId=`.

## 6. Slice 3: damage claims (`claims` module)

Own bounded context, schema `claims`. Depends on:
- `shared`;
- `booking` (root: `Trips`);
- `inspections` (root: new open host service `TripDamages`, the damage reported in a trip's inspections);
- `media :: events`.

Notifications listens to `claims :: events`.

### Aggregate `DamageClaim`
- Table `claims.damage_claims`, audited, one per trip.
- Facts copied from Booking when filed: trip, car, host, renter, return day.
- `items`: what was damaged and the repair estimate per item, 1–10 items. Each item has a description (10–1,000
  characters), an estimate, optional ids of damage from the trip's inspections, and the host's photos (Media `PUBLIC`
  images, 0–10 per item).
- Total claimed, the renter's answer, the staff decision, and a timeline of `ClaimEntry` rows
  (`claims.claim_entries`: sequence, author HOST / RENTER / STAFF / SYSTEM, kind, text). Saved with the locked claim,
  like support case entries.

### Lifecycle

```
FILED ─(renter accepts)──────────────▶ ACCEPTED ─▶ (settlement: later)
  │ ─(renter disputes or 48 h pass)─▶ IN_REVIEW ─(staff)─▶ APPROVED | PARTLY_APPROVED | DENIED
  └─(host withdraws, before a decision)─▶ WITHDRAWN
```

### Rules
- Only the trip's host files.
- The trip must be completed, at most 72 hours after its return day ends (`app.claims.filing-window`). That is
  Turo's 24 hours, given our hosts more time.
- One claim per trip.
- A host's photos must be their own processed images: a local copy `claims.host_images` from `ImageProcessed`, like
  inspections' renter images.
- Damage ids must be from this trip (`TripDamages`).
- The renter answers within 48 hours (`app.claims.answer-window`; Airbnb gives 24). After that, `ClaimDeadlineJob`
  sends the claim to review.
- Staff decide with an amount from 0 to the total claimed, a reason, and a note to both sides.
- Decided claims never change.

### Events
`DamageClaimFiled` (email to the renter), `DamageClaimAnswered` (email to the host), `DamageClaimDecided` (email to
both), `DamageClaimWithdrawn`.

### API
- Host:
  - `POST /api/v1/claims` `{bookingId, items}`;
  - `GET /claims/mine`;
  - `POST /claims/{id}/withdrawal`.
- Renter:
  - `GET /claims/about-me`;
  - `POST /claims/{id}/answer` `{accept, comment}`.
- Both: `GET /claims/{id}`, `GET /claims?bookingId=`, `POST /claims/{id}/comments`.
- Staff:
  - `GET /api/v1/admin/claims?status=&listingId=&hostId=&renterId=`;
  - `GET /admin/claims/{id}`;
  - `POST /admin/claims/{id}/decision`;
  - `POST /admin/claims/{id}/notes`.

### History
- Staff: the car page shows every claim with its timeline and every damage, reported and repaired.
- Host: the car page shows its claims and its damage history (`GET /claims/mine?listingId=` and the existing
  `/car-damages/history`).
- Every change is also in Envers and, for staff, in the audit log.

### Money
**Not in v6.** Collecting an approved amount from the renter needs a charge after the trip on a saved card. Payments
can't do that yet; it needs 3-D Secure handling and a payment-link fallback. Paying the host needs a Balances
adjustment that payouts can send. Both are slice 7. Until then, a decided claim shows "Settlement: arranged by
support".

## 7. Slice 4: support in Messages (main frontend only)

- The Messages inbox has filters: **All**, **Trips**, **Support**. Support cases are listed with the trip chats,
  sorted by last activity, with a "Support" badge and the case status.
- Opening one shows the case thread in the same panel, with the same composer.
- A solved case shows "Solved: reply to reopen".
- A closed case shows "This case is closed", with no composer, and a "Contact support again" button that opens a new
  case.
- "Contact support" lives in the inbox header and on trip pages, and opens the new-case form in a dialog.
- `/support` and `/host/support` redirect to Messages with the Support filter.
- The backend doesn't change. Support stays its own context (v4 section 3): the page composes both features through
  slots, so neither feature imports the other.

## 8. Staff console (`peer-2-peer-car-sharing-staff`)

New sidebar sections:

| Section | Pages |
|---|---|
| Accounts | Search; **account page**: profile, status and restriction (with statement and appeal date), actions (suspend, terminate, reinstate) in dialogs with a reason and statement, cases, trips, cars (hosts), claims, audit entries about the account |
| Cars | Car page: details, status, remove and restore, trips, claims, damage history |
| Trips | Trip page: timeline, payment and refunds, both inspections side by side, cancel, goodwill refund, open a case |
| Claims | Queue (in review first), claim page: items with photos next to the inspection photos, renter's answer, timeline, decision |
| Audit log | Supervisors: filter by staff member, target and date |

Supervisor-only buttons are hidden for agents (the backend refuses them anyway).

## 9. Database (V130–V139, V122–V129 kept for support)

| Version | Module | Change |
|---|---|---|
| V130 | shared (`audit`) | `audit.staff_actions`, append-only triggers |
| V131 | renters | restriction columns, status `TERMINATED`, `_aud` |
| V132 | hosts | restriction columns, status `TERMINATED`, `status_before_restriction`, `_aud` |
| V133 | support | `requester_account_state` allows `TERMINATED`, `restricted_by`, `listing_id`, `car_name`, `_aud` |
| V134 | listing | status `REMOVED`, removal columns, `_aud` |
| V135 | booking | cancelling party `SUPPORT` |
| V136 | claims | schema, `damage_claims`, `claim_items`, `claim_entries`, `host_images`, `_aud` |

## 10. Decisions taken by default (Marko may change them)

1. Goodwill refunds are borne by the platform, never taken from the host.
2. Claims stop at a decision in v6; money moves in slice 7.
3. Windows: a claim within 72 hours of the return day; the renter answers within 48 hours.
4. Terminating an account, goodwill refunds above €100 and the audit log are supervisor-only.

## 11. Not in v6

- Collecting claim money from renters, and paying hosts for claims (slice 7).
- Dual approval.
- Linked-account detection.
- Account notes and flags.
- A claims fee for hosts without photos.
- Insurance or protection plans.
- Live push.
- Attachments in support cases.
