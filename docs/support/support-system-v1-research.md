# Support system v1: how modern apps do customer support (research)

Checked on 2026-12-07 against the help pages and product docs listed at the end (codes in square brackets, such as
[T-chat]). Where a page did not answer a question it is marked *unverified* instead of filled in from memory. This is
research only: no code. A plan (`support-system-v1-plan.md`) should follow once Marko has picked the MVP scope.

What exists today: a `staff` Keycloak realm with the single role `STAFF`, a handful of `/api/v1/admin/**` endpoints
(`GET` and `POST …/suspension` for renters and hosts, review removal, media reprocessing) and no staff app.

## 0. Findings in short

1. **Nobody offers "support" as one inbox.** Turo, Airbnb and Uber all split it into **separate lanes** with separate
   rules: general help (help centre first, then chat), **urgent safety and roadside** (24/7 phone, outside the ticket
   queue), **claims and reimbursements** (a structured form with deadlines and evidence, not a chat), **verification /
   trust and safety** (its own team, decisions agents can't even see) and **billing** [T-chat, T-road, A-urgent, T-ts].
2. **Help starts from the trip.** Uber's in-app help is "Your Trips → pick the trip → report"; Turo routes trip and
   vehicle issues to chat with the trip attached [U-inapp, T-chat]. A ticket without a booking id is the exception.
3. **Claims run on deadlines and photos.** Turo: damage reported within 24 hours of the trip end, clear photos, a fee
   when the host has no pre-trip photos [T-claim]; cleaning, smoking and late returns within 72 hours, tolls within 90
   days [T-reimb]. Airbnb: the host asks the guest for money first, the guest has 24 hours, then the host can "involve
   Airbnb" [A-rc]. **Our check-in / check-out inspections and damage register already produce exactly the evidence
   these processes demand.**
4. **The renter is protected at pick-up.** Turo: refuse the car before check-in if it is unsafe or unclean, contact
   support, get a replacement or a full refund [T-unsafe, T-cancel]. Airbnb: report within 72 hours, rebooking help or a
   refund [A-rebook].
5. **Trust and safety decisions are separate and final unless the email offers an appeal** (Turo) [T-ts]. In the EU the
   Digital Services Act requires a **statement of reasons** for a restriction and a free **internal complaint
   (appeal) system** [DSA-16-20]. We should build to the DSA, not to Turo.
6. **The tool side is well understood** (Zendesk, Intercom, Freshdesk): ticket statuses New → Open → Pending / On-hold →
   Solved → Closed, SLA targets per priority (first reply, next reply), macros, internal notes, a context panel with the
   customer and their history, role-based permissions, CSAT after solving, QA scorecards, and an AI agent that answers
   first and hands over with a summary [Z-status, Z-sla, Z-ctx, F-roles, Z-csat, Z-qa, I-fin].
7. **Support fits as its own bounded context (`support`)** that owns cases, not money or accounts: it **listens** to the
   other modules' events (disputes, failed refunds and payouts, damage reported, suspensions) and the **staff app calls
   each module's own `/admin` endpoints** for actions (refund, suspend, adjust), with the case id as a reference. The
   owning module keeps its rules; Support keeps the conversation, the SLA and the history.

---

# Part A: what the apps and the tools do

## 1. Channels

| Channel | Turo | Airbnb | Uber | Getaround |
|---|---|---|---|---|
| Help centre (articles) | Yes, per country and per role (hosts / guests) [T-chat] | Yes [A-rc] | Yes, in the app's Help menu [U-inapp] | Yes; support outside a trip only through it (third-party source) [G-cmp] |
| In-app / web chat | Chat bubble on help pages for trip or vehicle issues; separate chats for billing, verification, vehicle quality, Power Hosts [T-chat, T-bill, T-verif, T-vq, T-power] | In-app chat, part of 24/7 Community Support [A-urgent] | In-app messages replaced email (2016) [U-inapp-2016] | Help button on the trip page (third-party) [G-cmp] |
| AI assistant first | Reported by third parties, not on Turo's pages (*unverified*) | *unverified* | *unverified* | *unverified* |
| Email | `claims@` for claims (consumer directory, *unverified*) [T-elliott] | Not a main channel | Replaced by in-app (2016) [U-inapp-2016] | `help@` for non-urgent (third-party) [G-rid] |
| Phone | Only 24/7 roadside / accidents [T-road] | **Urgent Support Line**: one tap in the Safety Centre during a reservation (and 24 h before / after), a safety agent in about 30 s; non-urgent calls moved to normal support [A-urgent] | Drivers by phone for some issue types; live safety agent by phone or text (ADT, US 2022) [U-phone, U-safety] | During a trip through the Help button (third-party; others say no phone) [G-cmp, G-gh] |
| Emergency | Call emergency services first, then Turo [T-road] | In-app local emergency services button, 24/7 [A-urgent] | Emergency button in the Safety Toolkit shows location, car and plate; RideCheck asks when a trip goes off-route or may have crashed [U-safety] | — |
| Roadside | 24/7 by phone, Turo pays the dispatch; tow to the host's place if not fixable; not covered after a terms breach or unauthorised driver [T-road, T-road-h] | n/a | n/a | *unverified* |

**What we take:** help centre first; **contact always starts from a booking** when there is one; a separate **urgent
lane** shown only around an active trip (Airbnb's window: 24 h before pick-up to 24 h after return), which is a phone
number of a roadside partner plus a callback request, not a ticket that waits in a queue; email is an
outbound channel (notifications), replies come back into the case.

## 2. Tickets ("cases")

**Zendesk's lifecycle** is the de-facto standard [Z-status]:

| Status | Meaning | Moves when |
|---|---|---|
| New | Just arrived | Set automatically; never back to New |
| Open | Assigned, waiting for the agent | Assigning opens it |
| Pending | Waiting for the requester | The requester's reply reopens it automatically |
| On-hold | Waiting for a third party (shown to the requester as Open) | Optional |
| Solved | The agent gave a solution | The requester may reopen it while Solved |
| Closed | Final, read-only | Only the system closes it, some days after Solved (configurable; examples of 4 and 7 days) |

Intercom keeps one **conversation** that an AI agent and humans share, with attributes the AI sets (topic, urgency)
used to route it [I-fin]. Turo routes by **team**: trip, billing, verification, vehicle quality, claims, Power Host
[T-chat…T-power].

**What we take:** one `SupportCase` with a **type** (trip issue, billing, account, verification, trust and safety,
claim, reimbursement, safety, data request, other), a **requester** (renter or host, never both in one account, as in
the rest of the system), optional **subject references** (booking, listing, payment, payout, review, damage), Zendesk's
statuses (On-hold included, for "waiting on the insurer / roadside partner / provider") and a **queue** per team.

## 3. Priority and SLAs

Zendesk measures **first reply time** (creation to the first public agent comment; internal notes don't count) and
**next reply time** (oldest unanswered customer comment to the next public reply), each with a target per priority,
in business or calendar hours [Z-sla]. Its own example: urgent tickets answered in 10 minutes, solved in 2 hours
[Z-sla]. Vendor benchmarks range from 15 minutes (urgent) to 24 hours (low) [Z-sla-eesel].

**Suggested targets for us** (to be decided; a one-person staff team today):

| Priority | Examples | First reply | Next reply | Hours |
|---|---|---|---|---|
| Urgent | Can't get into the car at pick-up, car unsafe at check-in, breakdown or accident mid-trip (after the phone call), safety report | 15 min | 30 min | Calendar (24/7) |
| High | Trip starts within 24 h, money taken wrongly, payout failed, chargeback opened, account locked | 2 h | 4 h | Calendar |
| Normal | Claims, reimbursements, refunds questions, listing problems | 8 business h | 8 business h | Business |
| Low | How-to questions, feedback, data requests (legal deadline tracked separately) | 24 business h | 24 business h | Business |

Priority comes from **rules, not the requester**: case type + how close the trip is (`booking.Trips`) + the booking
status. An urgent case also texts the on-call agent (Notifications' SMS).

## 4. Trip issues (renter)

- **At pick-up:** Turo tells the guest not to check in when the car is unsafe or unclean and to contact support;
  usually Turo cancels the trip and helps find another car, or refunds in full [T-unsafe, T-cancel]. Airbnb: report
  within 72 hours of discovery; rebooking help at a comparable price or a refund, depending on severity and evidence;
  documented with photos; "not insurance" [A-rebook].
- **During the trip:** Turo says tell the host first; there is no published mid-trip refund rule (*unverified*)
  [T-unsafe]. Breakdown: host first, then Turo roadside [T-road].
- **Our hooks:** check-in inspection (eight photos, dashboard, damage) is the evidence; `Booking.cancel` and the
  `RefundPolicy` decide the refund; a new rule is needed for "car refused at check-in" (full refund like a host
  cancellation, the host's reliability counts it).

## 5. Damage claims and reimbursements (host)

| | Turo | Airbnb |
|---|---|---|
| Deadline | Damage: 24 h after the trip ends; late reports may be ineligible [T-claim] | Resolution Centre: within 60 days of checkout; damage evidence to Airbnb within 14 days [A-rc, A-dmg] |
| Evidence | Clear photos of the damaged areas; police or third-party reports when photos are not enough; **$25 fee** when there are no pre-trip photos; UK: photos without date, time and location metadata are invalid [T-claim] | Photos, videos, estimates, receipts [A-rc] |
| Flow | Report → claims associate contacts the host (pages say 24 business hours *or* 2–3 business days) → paid once the vehicle is recovered or after 30 days [T-claim] | Host requests money → **guest has 24 h** → paid, partly paid, declined or no answer → host "involves Airbnb" [A-rc] |
| Smaller costs | Cleaning, smoking, late return: 72 h, reported as issues in the app, not invoices; fuel invoice + $10 fee; tolls within 90 days; smoking fee $150; invalid invoices cost the host $50 / $200 / $500 [T-reimb] | Same Resolution Centre [A-rc] |

**Our hooks:** the **damage register** (`CarDamage`, `CarDamageReported`) separates known from new damage, and both
inspections are time-stamped Media images uploaded during the trip: better evidence than Turo's uploads after the
fact. The odometer and fuel at check-in and check-out answer most fuel and extra-distance disputes. What is missing:
the **claim itself** (amount, evidence, renter's answer, decision) and **charging a renter after the trip** (an
off-session charge on a saved card, which Payments can't do today and which may need the renter's 3-D Secure, so it can
fail and needs a fallback: a payment link).

## 6. Refunds and goodwill

- Policy refunds already exist and are decided by Payments (`RefundPolicy`, early return). Support only **explains**
  them (the case shows `GET /payments/me/bookings/{id}/cancellation-refund`'s answer to staff too).
- **Goodwill** (a refund or credit outside the policy) is a staff decision with a **limit per role** (common practice in
  Zendesk / Freshdesk setups through custom roles; no public numbers). It needs: who pays (platform, not the host, unless
  the case decides the host is at fault), a reason code, a link to the case, and an approval above the agent's limit.
- In our system: a goodwill refund is a `Refund` on the `TripPayment` with a new reason (`GOODWILL`) and a **bearer**
  (`PLATFORM` or `HOST`); Balances must then take only host-borne refunds from the earning and book platform-borne
  ones on `PLATFORM_LOSSES` (today every refund is split with the host). A host goodwill payment is a Balances
  `ADJUSTMENT` entry (the manual adjustment already on slice 6's waiting list). An account credit (wallet) is **later**.

## 7. Chargebacks (bank disputes)

Already built (Payments slice 6): `TripPaymentDisputed` / `TripPaymentDisputeClosed`, the platform bears lost disputes,
the host's payouts stop while one is open. Evidence goes in Stripe's Dashboard. Support adds: **a case opened
automatically per dispute** with the trip's evidence gathered (inspections, messages, booking timeline), a due date
from Stripe's evidence deadline, and the host told why payouts paused.

## 8. Trust, safety, fraud and identity

- **Turo:** a separate verification team asks for more photos or documents (passport, IDP, proof of residence, bank
  statement); support agents **can't see** the reason for a trust and safety restriction; closures for fraud or safety
  are immediate and without notice; an appeal exists only if the email offers one, otherwise the decision is final;
  linked accounts (same licence, email or phone as a removed account) are blocked [T-ts, T-closure, T-verif-guide,
  T-linked].
- **Uber / Airbnb:** in-trip safety reporting goes to a specialised safety team [U-safety, A-urgent].
- **EU (DSA):** a hosting platform must offer a way to report illegal content (Art. 16), give the affected user a
  **statement of reasons** for a restriction (Art. 17), and run a free, electronic **internal complaint system** for
  at least six months after the decision (Art. 20), then point to out-of-court settlement (Art. 21) [DSA-16-20,
  DSA-husovec]. Exact scope for a small platform (micro and small enterprises are exempt from some obligations) is
  *unverified* here and needs legal advice.
- **Our hooks:** `RenterAccount.suspend()` and `HostAccount.suspend()` exist but carry **no reason, no end and no
  reinstatement**; licence checks are automatic (Veriff); there is no fraud scoring. Needed: suspensions with a
  reason code, a statement of reasons sent to the account, a `reinstate`, an appeal case type handled by someone other
  than the decider, and a "need to know" permission so frontline agents see *that* an account is restricted but not
  *why*.

## 9. AI assistant and automation

- **Intercom Fin** answers first; its *resolution rate* is the share of conversations it closes without a human, and
  *automation rate* = involvement × resolution; when it hands over, the agent gets the conversation, the customer's
  details and a summary of what was tried; Fin sets attributes that drive routing [I-fin, I-fin-report].
- **Automations** (Zendesk): close Solved tickets after N days, send CSAT one day after Solved (email) or at once
  (messaging) [Z-status, Z-csat].
- **For us:** rule-based automation first (priority, routing, auto-cases from events, reminders before an SLA breach,
  auto-close). An AI assistant over the help centre and the requester's own bookings (an LLM through its API, read-only
  tools: "where is my refund?", "when is my payout?") is **v2**, always with a "talk to a person" exit and the summary
  handed to the agent.

## 10. The agent console

- **Context panel** (Zendesk): next to the ticket, the requester's profile, recent tickets and interaction history,
  plus third-party profiles and events [Z-ctx].
- **Internal notes** next to public replies; filter between them; side conversations with third parties [Z-ctx].
- **Roles** (Freshdesk): default roles, custom roles on top; several roles grant the highest privileges among them;
  only an account admin makes another admin [F-roles].
- **Macros / canned responses:** one click sets fields, adds a reply and changes status.
- **Collision detection** (two agents on one ticket): Freshdesk has it, reliability debated [F-roles].

**For us:** a staff app (new Next.js area or separate app, same theme) with a **case view** (thread, notes, macros,
status, priority, SLA clock) and a **context panel that the staff frontend fills by fanning out** over each module's
own admin read endpoints (account, bookings, payment and refunds, balance and payouts, inspections and damage,
reviews, conversation), the same pattern as the host dashboard (CONVENTIONS.md section 22), so Support never chains calls.

## 11. Help centre and knowledge base

Every app splits articles by **country and role** (Turo: "US hosts", "UK guests") [T-road]. For us: articles per role
(renter / host) in Macedonian and English, tagged by case type, so the contact form suggests articles before opening a
case ("deflection"); macros link to the same articles. MVP: static MDX pages in the frontend. v2: a `knowledge` area
in Support (draft / published, versions) so staff edit without a deploy, and the AI assistant reads it.

## 12. Quality: CSAT, QA and analytics

- **CSAT** once per solved case (Zendesk: email one day after Solved, in messaging right away, not on closed tickets)
  [Z-csat]. 1–5 or good / bad plus a comment.
- **QA scorecards** (Zendesk QA): categories such as greeting, empathy, spelling and grammar, closing, solution
  offered, tone, readability, comprehension; AutoQA scores closed conversations automatically; reviewers can override
  [Z-qa].
- **Analytics:** volume by type and channel, first and next reply times, SLA breaches, resolution time, reopen rate,
  CSAT, backlog age, cases per 100 trips, refunds and goodwill paid by reason, claims paid and recovered.

## 13. Audit and privacy (GDPR)

- **Access requests:** answer within **one month**, extendable by two more months for complex requests if the person
  is told within the first month; free unless manifestly unfounded or excessive; a refusal is explained within the
  month [GDPR-edpb, GDPR-dpc, GDPR-ec].
- **Erasure:** without undue delay, except where the law requires keeping the data (Art. 17(3)(b); e.g. accounting
  records) [GDPR-ec]. Our "no hard deletes" rule means erasure is **anonymisation** of personal fields (and Envers
  `_aud` rows) while keeping the business facts; to be designed, not decided here.
- **Staff access is itself personal-data processing:** log every time staff open an account, a conversation or
  inspection photos (who, when, which case). Envers already records every change with `changed_by = staff:<sub>`;
  reads need their own access log.
- North Macedonia's personal data law is aligned with the GDPR (*not checked in this research*).

---

# Part B: mapping to our modules

| Capability | Owner today | What exists | What is missing |
|---|---|---|---|
| Who the requester is | `renters`, `hosts` | `RenterContacts`, `HostContacts`; admin `GET` | Admin search by email / phone / name |
| Suspend, close, reinstate | `renters`, `hosts` | `suspend()`, `close()`, `/admin/…/suspension` | Reason, statement of reasons, end date, `reinstate`, appeal |
| Licence / identity | `renters` | Automatic `LicenseCheck` (Veriff) | Staff view of check history; manual re-check request |
| Listing problems | `listing` | `pause`, `delist` (host) | Staff pause / delist with reason (unsafe car, misleading listing) |
| Trip facts | `booking` | `booking.Trips`, full lifecycle, early return | Staff cancel with reason `SUPPORT` (e.g. car refused at check-in), admin read of a booking with its timeline |
| Evidence | `inspections` | Check-in / check-out photos, odometer, fuel, damage register | Staff read of both inspections side by side |
| Policy refunds | `payments` | `RefundPolicy`, refunds, early-return refund | — |
| Goodwill refund | `payments` + `balances` | — | `Refund` reason `GOODWILL` + bearer; Balances books platform-borne refunds on `PLATFORM_LOSSES` |
| Charge a renter after the trip (claims, fuel, tolls) | `payments` | Saved cards | Off-session charge, payment link fallback |
| Chargebacks | `payments`, `balances` | Disputes, freeze, reconciliation | Auto-case, evidence pack |
| Host money | `balances` | Earnings, payouts, `PayoutFailed`, reconciliation issues | Staff freeze / unfreeze, manual `ADJUSTMENT` (slice 6 waiting list) |
| Renter ↔ host chat | `messaging` | Conversations, notices | Logged staff read access for a case |
| Reviews | `reviews` | Staff removal with reason | Report-a-review creates a case |
| Notifications | `notifications` | Email + SMS, templates, preferences | Case templates (received, replied, solved, CSAT), on-call SMS |
| Support itself | — | — | The `support` module (Part C) |

---

# Part C: `support` as its own bounded context

## C1. Ubiquitous language

- **Case**: one request for help or one matter staff handle (Zendesk's ticket). Has a type, priority, status, queue,
  assignee, requester, subject references, a thread of **entries** (public reply, internal note, system event) and SLA
  clocks.
- **Requester**: a renter or host account (or an anonymous contact-form email before sign-in, v2).
- **Agent**: a staff account. **Queue**: a team (general, trips, claims, trust and safety, finance, privacy).
- **Claim**: a host asking to be paid for damage or costs after a trip, with evidence, an amount, the renter's answer
  and a decision (v2; may become its own `claims` context, see C5).
- **Macro**: a saved reply plus field changes. **Article**: a help-centre page.
- **Decision**: what staff decided on a case (refund, goodwill, suspension, claim paid) with the reference of the
  action the owning module performed.

## C2. Aggregates

- `SupportCase` (`support.cases`, `support.case_entries`, audited): `open`, `assign`, `replyPublicly`, `addNote`,
  `awaitRequester` (Pending), `hold` (On-hold), `solve`, `reopen` (requester replied while Solved), `close` (job), `rate`
  (CSAT once), `escalate` (other queue), `recordDecision`. Rules in the aggregate: an internal note is never shown to the
  requester; a closed case never changes; CSAT once per solve; trust and safety cases visible only to that queue; the
  SLA due times are computed from the `SlaPolicy` value object (versioned, copied onto the case like `FeePolicy`).
- `Agent` (`support.agents`): local profile of a staff account (display name, queues, goodwill limit, on-call). Roles
  come from Keycloak (`staff` realm roles or groups: `AGENT`, `SENIOR_AGENT`, `TRUST_SAFETY`, `CLAIMS`, `FINANCE`,
  `PRIVACY`, `SUPPORT_ADMIN`), checked by Spring Security on `/api/v1/admin/**`.
- `Macro`, later `Article` and `QaReview`.

## C3. How it talks to other modules (fits section 2's rules)

- **Listens** (`@ApplicationModuleListener`, idempotent) and opens or updates cases automatically:
  `payments`: `TripPaymentDisputed`, `TripPaymentDisputeClosed`, `TripPaymentRefundFailed`;
  `balances`: `PayoutFailed`, (reconciliation findings as an event, new);
  `inspections`: `CarDamageReported` (attached to the trip's case if one exists; v2 starts a claim window);
  `booking`: `BookingCancelled` (by host, for the reliability record), `EarlyReturnMissed`;
  `renters` / `hosts`: `RenterSuspended`, `HostSuspended` (the statement of reasons and appeal case);
  `reviews`: `CarReviewRemoved`, `RenterReviewRemoved` (closes a report).
- **Queries (one hop):** `booking.Trips` (is a trip active, when does it start: for priority and the urgent lane),
  `renters.RenterContacts` / `hosts.HostContacts` (names, emails for replies, through Notifications). Support never
  calls a third module to answer.
- **Actions belong to the owner.** Support never changes another module's state. The staff app calls the owner's
  admin endpoint (`POST /api/v1/admin/payments/trip-payments/{id}/refunds {amount, reason: GOODWILL, bearer, caseId}`,
  `POST /admin/renters/{id}/suspension {reason, statement, caseId}`, `POST /admin/bookings/{id}/cancellation {reason:
  SUPPORT, caseId}`); the owner checks its own rules and publishes its event carrying `caseId`; Support listens and
  writes the decision into the case. After a split, the staff app just calls another service.
- **Publishes** (`support.events`): `CaseOpened`, `CaseRepliedByAgent`, `CaseSolved`, `CaseReopened`,
  `CaseRated`, later `ClaimFiled`, `ClaimDecided`. Notifications listens and emails (case received, agent replied,
  solved + CSAT link), and texts on-call staff for urgent cases.
- **Dependencies:** `shared`, `booking` (root), `renters`, `hosts` (roots, contacts), and the `events` of booking,
  payments, balances, inspections, renters, hosts, reviews. Nothing depends on Support except Notifications (events).
- **Staff context panel:** filled by the staff frontend from each module's admin read endpoints (Part B), not by
  Support.

## C4. Staff security

- Separate realm already exists; add realm roles above, require **MFA (OTP or WebAuthn)** in the `staff` realm.
- Frontline agents see that an account is restricted, not the trust and safety notes.
- Every staff read of personal data or of a renter–host conversation is logged (`support.access_log` or a shared
  technical audit), with the case id.

## C5. Open design questions (for the plan)

1. Claims inside `support` or its own `claims` context? Claims have money rules, deadlines and two parties answering;
   recommendation: **own context `claims` in v2**, Support keeps the conversation around it.
2. Live chat: reuse Messaging's STOMP broker (move the WebSocket setup to `shared.infrastructure`) or poll + email
   for MVP? Recommendation: REST + email for MVP.
3. Staff app: a `/staff` area in the existing frontend vs a separate Next.js app. Separate login realm already; a
   separate app keeps staff code out of the public bundle (recommended).
4. Build vs buy: Zendesk or Intercom with an integration is faster for the helpdesk part, but trip-aware priority,
   auto-cases and actions through our modules would all be integration code. Recommendation: **build the small case
   module**, keep the help centre static, revisit when there is a team.
5. Roadside partner and insurance: business decisions outside the code (which partner in North Macedonia, who pays).

---

# Part D: priorities

| | MVP | v2 | Later |
|---|---|---|---|
| Channels | Help centre (static), contact form from a booking or the account, email replies, urgent lane (partner phone number + 112, shown around active trips) | Live chat in the app, AI assistant with hand-over | Phone callback queue, social channels |
| Cases | `SupportCase` with types, statuses, priority rules, queues, assign, notes, macros, SLA clocks, auto-close | Merge duplicates, side conversations (roadside partner, insurer), attachments from Media | Collision detection, skills-based routing |
| Auto-cases | Disputes, failed refunds, failed payouts | Damage reported, missed early returns, reconciliation findings | Fraud signals |
| Trip issues | Car refused at check-in → staff cancel with full refund | Rebooking help (similar cars nearby) | Automatic refund rules |
| Money | Goodwill refund (platform-borne) with role limits and approval | Host `ADJUSTMENT`, freeze / unfreeze | Account credit / wallet |
| Claims | — (handled as a case, paid by a manual adjustment) | `claims` context: 24 h damage / 72 h costs windows, renter 24 h answer, off-session charge | Insurance partner integration |
| Trust and safety | Suspension reasons, statement of reasons email, reinstate, appeal case | Report a user / listing / review (DSA Art. 16) | Fraud scoring, linked-account checks |
| Console | Case view + context panel (fan-out), staff MFA, access log | QA scorecards, saved views | AutoQA |
| Quality | CSAT after solve, basic counts | SLA and CSAT dashboards | NPS by trip |
| Privacy | Data export and erasure cases with the one-month clock (manual steps) | Automated export, anonymisation | Self-service privacy centre |

---

# Part E: scenarios

Names: Ana (renter), Boris (host, BMW 320d in Skopje), Mila (agent), Petar (senior agent / Marko for now).

## Renter

**R1. Finds the answer alone.** Ana wonders when her cancelled trip's money comes back. She opens Help, picks "Trips →
Refunds", reads the article; the trip page already shows the refund amount and its status from Payments. No case.

**R2. Asks a question about a trip.** Not satisfied, she taps "Contact support" on the trip. The form is pre-filled with
the booking, suggests two articles, and asks for a topic (Refunds). A `Billing` case opens, priority Normal (no active
trip), 8 business hours. She gets "We got your request" by email. Mila replies with a macro "Refund timing" plus the
real amount from the context panel; the case goes to Pending. Ana answers "thanks", the case reopens, Mila solves it.
The next day Ana gets a CSAT email and rates 5.

**R3. The car is not as described at pick-up.** At 10:00 Ana starts the check-in and sees a warning light and a cracked
windscreen not in the listing. The trip page offers "Problem with the car? Don't start the trip". She reports it with
the check-in photos already taken; the case is **Urgent** (pick-up day, trip not started), Mila's phone gets a text.
Mila sees the photos and the damage register (the crack is not known damage), calls Boris (side note in the case),
and cancels the booking from the console with reason `SUPPORT_CAR_REFUSED`: Booking cancels as host-caused, Payments
refunds in full, Boris's cancellation rate counts it. Mila suggests two similar cars nearby (v2: rebooking help).
Boris gets a case of his own: the listing is paused by staff until he confirms the repair.

**R4. Breakdown mid-trip.** On day 2 the car won't start. The trip page (active trip) shows the urgent lane: "Call
roadside assistance" (partner number), "In danger? Call 112", and "Tell us what happened". Ana calls the partner, then
reports it; an Urgent case links the booking. Mila puts it On-hold "waiting for roadside" and messages Boris. The car is
towed; Mila ends the trip early with the unused days refunded (staff early return, platform-borne refund if the car's
fault). CSAT follows.

**R5. Accident.** Ana scrapes a pillar in a garage. She reports it from the trip; the case asks for photos and a police
report number if any. At check-out the damage step records it as new damage, which lands in the damage register and is
attached to the same case. Boris will file a claim (H1).

**R6. She disagrees with a claim.** Boris claims 450 € for the bumper. Ana gets an email and a case view with Boris's
photos, the check-in and check-out photos side by side and 24 hours to accept, offer less or decline. She declines
with a comment. The claim goes to the Claims queue (v2) and both get the decision with its reasons.

**R7. Her account is suspended.** Trust and safety suspends Ana after three reports of smoking. She gets a statement of
reasons (what, why, which rule, how to appeal within six months). Her "Appeal" opens a case in the Trust and safety
queue, handled by someone other than the decider. Mila (frontline) sees "account restricted, appeal open" but not
the notes.

**R8. She wants her data.** Ana asks for a copy of her data and then erasure. A Privacy case opens with a one-month
due date. Staff export per module, then anonymise her personal fields where the law doesn't require keeping them
(payments and invoices stay); she is told what was kept and why.

## Host

**H1. Damage after a trip.** Boris sees a dented door at return (14:00). The app offers "Report damage" on the completed
trip until 14:00 the next day (24 h). He attaches the check-out damage entry and an estimate; a claim opens (v2), Ana
has 24 hours to answer. She doesn't; it goes to Claims. Petar compares check-in (no dent) and check-out (dent, new
damage), approves 380 €; Payments charges Ana's saved card off-session (or sends a payment link if her bank wants 3-D
Secure); Balances pays Boris through his next payout. In MVP the same flow is a case and Petar pays Boris by a manual
adjustment, recovering from Ana manually.

**H2. Fuel and extra costs.** Check-out shows fuel 2/8 against 8/8 at check-in. Boris files a reimbursement within 72
hours; the amount follows a fuel rule (eighths × tank size × price + fee). Ana pays or disputes, like H1.

**H3. Renter doesn't return the car.** The return day passes and the trip is still running. The case is High; staff try
Ana, then treat it as a safety / theft matter (Urgent, police) if unreachable.

**H4. "Where is my payout?"** Boris asks about a missing payout. The case is Billing / High; the context panel shows the
earning (`AVAILABLE`), the payout (`FAILED`, attempt 3, provider said account restricted) and the payout account
(`RESTRICTED`). Mila sends the macro "Finish your payout details" with a link to the onboarding. Usually the case
already exists: `PayoutFailed` opened it automatically after the fifth attempt.

**H5. A chargeback freezes payouts.** Ana's bank disputes a charge. `TripPaymentDisputed` opens a case for Finance with
the evidence deadline; Boris is told why his payouts paused and is asked for anything that helps (photos, messages are
already there). Finance submits the evidence pack in Stripe; `TripPaymentDisputeClosed` records won or lost on the
case. Lost: the platform bears it, Boris keeps his share.

**H6. Reporting a renter.** Boris reports Ana for letting someone else drive (he saw it at return). Trust and safety
queue, evidence from inspections and messages; a decision to suspend goes through Renters' admin endpoint with a
reason.

**H7. Unfair review.** Boris reports a review that names his home address. Case in Trust and safety; staff remove it
with reason `PERSONAL_INFORMATION` (existing review moderation); the case closes on `CarReviewRemoved`.

## Staff

**S1. Morning triage.** Mila signs in to the staff app (staff realm, OTP). Her queue view is sorted by SLA due time: two
Urgent (red, under 15 minutes), five High, twelve Normal. Unassigned cases in her queues are offered first.

**S2. Working a case.** She opens a trip case: left, the thread (public replies and yellow internal notes); right, the
context panel loaded from the admin endpoints (renter, booking timeline, both inspections, payment and refunds, the
renter–host chat, opening it logs her access). She uses the macro "Car refused at check-in", edits it, and sends.

**S3. Goodwill over her limit.** Ana's trip had a dirty interior; Mila wants to give 40 € back, her limit is 25 €. The
case requests approval; Petar approves; the staff app calls Payments' goodwill refund with `bearer = PLATFORM` and the
case id; `TripPaymentRefunded` carries the case id back; Balances books it on platform losses; the case shows the
decision.

**S4. Suspension with reasons.** Trust and safety agent picks the reason "repeated policy breach: smoking", writes the
statement, suspends through Renters; `RenterSuspended` opens the appeal-ready case and Notifications sends the
statement.

**S5. Auto-cases from events.** Overnight a refund failed and a payout hit its last attempt: two cases wait in the
Finance queue with everything linked. Mila didn't have to notice them.

**S6. SLA breach warning.** A High case is 30 minutes from its next-reply target; it turns amber and its assignee gets a
reminder; at breach the team lead is told.

**S7. Quality review.** Weekly, Petar samples five solved cases per agent and scores them on a scorecard (correct
policy, tone, solution, closing); CSAT comments are reviewed with the agent.

**S8. Reporting.** The supervisor dashboard shows cases per 100 trips, first reply times by priority, breaches, CSAT,
goodwill paid by reason, claims paid and recovered, and the top article searches that still ended in a case (articles
to write).

**S9. Privacy request.** A Privacy case due in 18 days: the agent runs the export steps per module, checks off each, and
sends the file; the access log shows who opened what.

---

## Sources

Turo help centre (help.turo.com, pages dated mid-2026):
- [T-chat] Chat with customer support, US: https://help.turo.com/en_us/chat-with-turo-support-rJjkS4eE9.md
- [T-bill] Billing chat: https://help.turo.com/en_us/chat-with-turo-billing-support-BkE5r4x4q.md
- [T-verif] Verification chat: https://help.turo.com/en_us/chat-with-customer-support-verification-us-HyagNVx4c.md
- [T-vq] Vehicle quality chat: https://help.turo.com/en_us/chat-with-turo's-vehicle-quality-support-team-rytaS4eN9.md
- [T-power] Power Host chat: https://help.turo.com/en_us/chat-with-power-host-support-rJrL6kZ_n.md
- [T-road] Roadside assistance, US guests: https://help.turo.com/en_us/roadside-assistance-or-us-guests-BJBiEVgE9.md
- [T-road-h] Roadside assistance, US hosts: https://help.turo.com/en_us/roadside-assistance-us-hosts-r1V8NgVc.md
- [T-claim] Damage claim process, US hosts: https://help.turo.com/en_us/turos-damage-claim-process-us-hosts-SymY8VlN5.md
- [T-reimb] Reimbursement invoice and damage report policy: https://help.turo.com/en_us/ineligible-reimbursement-invoices-and-damage-reports-SJ4FBNlV5.md, tolls: https://help.turo.com/en_us/how-to-charge-guests-for-tolls-hosts-SkCOrNlE9.md, refuelling: https://help.turo.com/en_us/how-to-charge-guests-for-vehicle-refueling-hosts-S1d_r4xV5.md
- [T-unsafe] Reporting a vehicle that's unsafe or unsatisfactory: https://help.turo.com/en_us/reporting-a-car-that's-unsafe-or-unsatisfactory-ry7j4ElV5.md
- [T-cancel] Cancellation policy: https://turo.com/policies/cancellation
- [T-ts] Trust and safety issues: https://help.turo.com/en_us/trust-and-safety-issues-SJIT4Ve4q.md
- [T-closure] Account closures, hosts: https://help.turo.com/en_us/account-closures-hosts-H1VFT5tQp.md
- [T-verif-guide] Account verification guide: https://help.turo.com/en_us/account-verification-guide-SycgNVlV9.md
- [T-linked] Multiple or linked accounts: https://help.turo.com/en_us/multiple-or-linked-accounts-S1ZTVVlV9.md
- [T-elliott] Consumer directory (third party): https://www.elliott.org/company-contacts/turo/

Airbnb:
- [A-urgent] Urgent Support Line: https://news.airbnb.com/announcing-the-global-expansion-of-the-urgent-support-line, https://news.airbnb.com/expanding-the-urgent-support-line
- [A-rc] Resolution Centre: https://www.airbnb.com/help/article/767/what-is-the-resolution-center
- [A-dmg] Host damage protection: https://www.airbnb.com/help/article/4291
- [A-rebook] AirCover for guests and the Rebooking and refund policy: https://www.airbnb.com/aircover, https://www.airbnb.com/help/article/3218

Uber:
- [U-inapp] In-app support: https://www.uber.com/blog/in-app-support-how-uber-is-helping-resolve-rider-issues
- [U-inapp-2016] In-app messaging replacing email (2016): https://www.engadget.com/2016/03/30/uber-improves-support/
- [U-phone] Driver phone support: https://www.uber.com/info/driver-phone-support
- [U-safety] Safety Toolkit and RideCheck: https://www.uber.com/us/en/newsroom/ridecheck/, https://www.uber.com/ride/safety/

Getaround (third-party sources only; the official help centre was not checked):
- [G-cmp] https://www.comparably.com/companies/getaround/faqs
- [G-rid] https://www.ridester.com/?p=563466
- [G-gh] https://gethuman.com/customer-service/Getaround

Support tools:
- [Z-status] Zendesk ticket lifecycle: https://support.zendesk.com/hc/en-us/articles/8263915942938-About-the-ticket-lifecycle-and-ticket-statuses
- [Z-sla] Zendesk SLA policies: https://support.zendesk.com/hc/en-us/articles/5600997516058-About-SLA-policies-and-how-they-work, https://support.zendesk.com/hc/en-us/articles/4408829459866-Defining-SLA-policies
- [Z-sla-eesel] Vendor benchmark (third party): https://www.eesel.ai/blog/zendesk-sla-policy-metrics-by-priority
- [Z-ctx] Zendesk context panel: https://support.zendesk.com/hc/en-us/articles/4408836526362-Using-the-context-panel
- [Z-csat] Zendesk CSAT after solving: https://support.zendesk.com/hc/en-us/articles/4408887007386-How-can-I-send-satisfaction-surveys-when-tickets-gets-solved
- [Z-qa] Zendesk QA autoscoring categories: https://support.zendesk.com/hc/en-us/articles/7043747123354-Understanding-autoscoring-categories
- [I-fin] Intercom Fin: https://www.intercom.com/help/en/articles/8286630-deploy-fin-ai-agent-over-chat, https://www.intercom.com/en/enterprise
- [I-fin-report] Fin report (resolution and automation rate): https://www.intercom.com/help/en/articles/7837533-fin-report
- [F-roles] Freshdesk roles: https://support.freshdesk.com/en/support/solutions/articles/96909

Law:
- [DSA-16-20] DSA Article 20 text: https://www.springlex.eu/en/packages/dsa/dsa-regulation/article-20/ ; overview of Articles 16, 17, 20: https://www.crowell.com/en/insights/client-alerts/notice-and-action-mechanisms-in-the-dsa-balancing-the-removal-of-illegal-content-and-the-freedom-of-expression
- [DSA-husovec] Husovec, notice handling → statement of reasons → internal appeals: https://husovec.eu/wp-content/uploads/2025/12/Chapter-11-open-access.pdf
- [GDPR-edpb] EDPB, respect individuals' rights: https://www.edpb.europa.eu/sme/be-compliant/respect-individuals-rights_en
- [GDPR-dpc] Irish DPC, access and portability: https://dataprotection.ie/en/organisations/know-your-obligations/access-and-portability
- [GDPR-ec] European Commission, dealing with individuals' requests: https://commission.europa.eu/law/law-topic/data-protection/rules-business-and-organisations/dealing-individuals-requests_en
