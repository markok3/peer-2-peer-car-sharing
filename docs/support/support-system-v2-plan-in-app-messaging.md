# Support system v2: plan, in-app support conversations and a staff console

Follows `support-system-v1-research.md` (kept as it was). Marko's decisions (2026-12-07):

- **Channel:** in-app messaging, not email first. Renters and hosts talk to support inside the app. Email only
  tells them that something happened ("support replied") and links back to the conversation.
- **Its own bounded context now**, with its own staff login (Keycloak realm `staff`) and its own staff area in the
  frontend, built so it can become a separate app later (the split-readiness rules of `CONVENTIONS.md` section 2).
- **Scope:** the basics, production-ready. Build, not buy. Claims become their own context later; they are not part
  of this version.

## 1. What v2 builds

| Area | In v2 |
|---|---|
| Renter / host | Open a support request (topic, subject, optional trip, first message); see their requests; chat with support in the request's thread; mark it solved; rate the help (CSAT) once it is solved; a badge when support replied |
| Staff | Sign in to `/staff` (staff realm); queues (mine, unassigned, open, waiting, solved, closed, internal) sorted by SLA; a case view with the thread, internal notes, macros, status, priority and assignee; a context panel (requester account, the trip as Booking sees it now, the requester's other cases); open a case for a renter or host (after a phone call); manage macros; a small numbers strip (open by priority, breached, unassigned, CSAT of the last 30 days) |
| Automation | Priority from rules (topic and how close the trip is); SLA due times per priority; reopening when the requester writes after a solve; auto-close of solved cases after 7 days; auto-solve of cases waiting on the requester for 10 days; internal cases opened automatically for failed refunds, failed payouts and bank disputes |
| Notifications | Emails: request received, support replied, request solved (with the rating link); an alert email to the support inbox for urgent requests |
| Safety lane | The request form shows "In danger? Call 112" and the roadside number (when configured) before anything else, and the safety topic is always urgent |

Not in v2 (later versions): live push over the WebSocket (v2 polls: 5 s in an open thread, 60 s for badges),
attachments (Media's private images), claims, goodwill refunds and other money actions from the console, staff roles
beyond `STAFF`, the staff access log, a help-centre CMS, an AI assistant, business-hours SLAs, CSAT/QA dashboards.

## 2. Ubiquitous language

- **Support case** (*request* in the renter's and host's words): one matter support handles. A topic, a subject, a
  requester, optionally a trip, a priority, a status, an assignee and a thread.
- **Requester**: the renter or host account the case is about. A renter's cases and a host's cases are separate,
  like their accounts.
- **Entry**: one item of the thread, numbered 1, 2, 3... in the case: a requester message, an agent reply (public),
  an internal note (staff only) or a system line ("Solved", "Reopened").
- **Agent**: a staff account working cases. Linked on the first staff login (`PUT /admin/support/agents/me`).
- **Internal case**: opened by the system from another module's event; only staff see it and agents can only add
  notes to it.
- **Macro**: a saved reply an agent inserts and edits before sending.
- **SLA due**: when the next agent reply is due (first reply, then next reply after every requester message).
- **Satisfaction rating**: 1–5 and an optional comment, once per case, after it was solved.

## 3. Model (`com.carsharing.support`, schema `support`)

**`SupportCase`** (aggregate root, `support.cases`, audited)
- `requester` (`Requester`: kind `RENTER`/`HOST`, account id, display name), `topic` (`CaseTopic`), `subject`
  (≤ 120), `trip` (`CaseTrip`, a copy of Booking's answer when the case was opened: booking id, car, dates, status),
  `origin` (`REQUESTER`, `STAFF`, `SYSTEM`), `internal`, `sourceEventId` (system cases: the event, unique).
- `priority` (`URGENT`, `HIGH`, `NORMAL`, `LOW`), `status` (`NEW`, `OPEN`, `PENDING`, `ON_HOLD`, `SOLVED`, `CLOSED`),
  `assignee` (`Assignee`: agent id and name).
- Thread counters: `lastSequence`, `lastPublicSequence`, `lastAgentReplySequence`, `requesterLastReadSequence`,
  `lastActivityAt`, `lastPreview`.
- SLA: `firstReplyDueAt`, `firstRepliedAt`, `nextReplyDueAt` (`null` while nobody waits on support).
- `solvedAt`, `closedAt`, `satisfaction` (`Satisfaction`: rating, comment, rated at).
- Behaviour: `openByRequester`, `openByStaff`, `openInternal`, `requesterWrites`, `agentReplies`, `agentAddsNote`,
  `assign`, `reprioritize`, `putOnHold`, `awaitRequester`, `reopenByAgent`, `solve` (agent), `solveByRequester`,
  `autoSolve`, `close`, `rate`, `markReadByRequester`, `ensureVisibleTo`.
- Rules: at most 5 cases not yet solved per requester; a trip must be the requester's own; a closed case never
  changes (writing again means a new case); internal cases take no public replies and are never shown to the
  requester; the requester's message reopens a solved case and puts the SLA clock back on; a public agent reply stops
  it; one rating, only once solved; read markers only move forward.

**`CaseEntry`** (aggregate root created by the case, `support.case_entries`, audited): sequence, author role
(`REQUESTER`, `AGENT`, `SYSTEM`), author id and name, `visibility` (`PUBLIC`, `INTERNAL`), text (1–5000), time.
Posting saves the locked case and the entry together (the same documented exception as Messaging's `Conversation`
and `Message`).

**`SupportAgent`** (`support.agents`, id = the staff `sub`): display name and email from the token.

**`SupportMacro`** (`support.macros`): title, body, `active`. Retired, never deleted.

**Priority rules** (`CasePriority`): safety → urgent; a trip problem while the trip runs or on its pick-up day or the
day before → urgent; any other topic about such a trip → high; payments, payouts, account, damage, bookings →
normal; listings and other → low. System cases: high. Staff may change it.

**SLA targets** (`SlaPolicy`, calendar time, `app.support.sla.*`): urgent 15 min / 30 min, high 2 h / 4 h, normal
8 h / 8 h, low 24 h / 24 h (first reply / next reply).

## 4. How it talks to other modules

- **Queries, one hop:** `booking.Trips` (the trip of a case: whose, when, its status) through the port `ITripDirectory`
  (adapter `infrastructure.booking.BookingTripDirectory`); `renters.RenterContacts` / `hosts.HostContacts` for
  names of system cases' and staff-opened cases' requesters through `IRequesterDirectory`.
- **Listens** (internal cases, idempotent by event id): `payments :: events` `TripPaymentRefundFailed` (about the
  renter), `TripPaymentDisputed` (about the host); `balances :: events` `PayoutFailed` (about the host).
- **Publishes** (`support.events`): `SupportCaseOpened`, `SupportReplyPosted`, `SupportCaseSolved`. Notifications
  listens (emails, urgent alert). Nothing else depends on Support.
- **Never changes another module.** Money and account actions stay with their owners' admin endpoints.
- Allowed dependencies: `shared`, `booking`, `renters`, `hosts`, `payments :: events`, `balances :: events`.
  Notifications adds `support :: events`.

## 5. API

Requester (`RENTER` or `HOST`), `/api/v1/support/**`:

| | |
|---|---|
| `GET /support/cases` | My requests, latest activity first |
| `POST /support/cases` | `{topic, subject, bookingId?, message}` → 201 |
| `GET /support/cases/{id}` | One request |
| `GET /support/cases/{id}/messages?before=&limit=` | Public thread, oldest to newest (cursor = sequence) |
| `POST /support/cases/{id}/messages` | `{text}` |
| `PUT /support/cases/{id}/read-marker` | `{upToSequence}` |
| `POST /support/cases/{id}/resolution` | The requester says it is solved |
| `PUT /support/cases/{id}/satisfaction` | `{rating, comment?}` |
| `GET /support/unread` | `{cases}`: requests with a reply not yet read (badge) |

Staff (`STAFF`), `/api/v1/admin/support/**`:

| | |
|---|---|
| `PUT /agents/me`, `GET /agents` | Link the staff login; list agents |
| `GET /cases?queue=&requesterId=` | Queues (`MINE`, `UNASSIGNED`, `OPEN`, `WAITING`, `SOLVED`, `CLOSED`, `INTERNAL`) |
| `POST /cases` | Open a case for a renter or host |
| `GET /cases/{id}` | Case with the trip as Booking reports it now |
| `GET /cases/{id}/entries?before=&limit=` | The whole thread with notes |
| `POST /cases/{id}/replies` | `{text, then}`: reply and leave it `PENDING` (default), `OPEN`, `ON_HOLD` or `SOLVED` |
| `POST /cases/{id}/notes` | `{text}` |
| `PUT /cases/{id}/assignee` | `{agentId}` (null = unassign) |
| `PUT /cases/{id}/priority`, `PUT /cases/{id}/status` | Change them |
| `GET /stats` | Open by priority, breached, unassigned, CSAT of the last 30 days |
| `GET/POST /macros`, `PUT /macros/{id}`, `POST /macros/{id}/retirement` | Macros |

## 6. Frontend

- Feature `support` (components, hooks, store, api, models, schemas), polling hooks.
- Renter: `/support`, `/support/new?bookingId=`, `/support/[caseId]` (renter login), "Contact support" in the account
  menu and "Get help with this trip" on the trip page.
- Host: `/host/support`, `/host/support/new`, `/host/support/[caseId]` in the portal, a sidebar link with the badge
  and "Get help" on the host's trip page.
- Staff: a third login, `/staff/login` (provider `keycloak-staff`, secret `KEYCLOAK_STAFF_CLIENT_SECRET`), and the
  console `/staff` (queues), `/staff/cases/[caseId]`, `/staff/macros`, in its own layout, guarded by the proxy.

## 7. Before production

- Staff realm: require OTP (Keycloak required action `CONFIGURE_TOTP`) for every staff user; no self sign-up (already).
- `SUPPORT_ALERTS_EMAIL` (urgent alerts), `NEXT_PUBLIC_ROADSIDE_PHONE` once a roadside partner is chosen.
- Decide business hours before promising SLAs publicly; v2 measures calendar time.
- Migrations V120–V121 (support schema).

## 8. Scenarios v2 covers

1. Ana asks about a refund from her trip page: a normal request with the trip attached; Mila replies with a macro and
   leaves it pending; Ana answers "thanks" and marks it solved; she rates it 5.
2. Ana can't unlock the car on pick-up day: "Trip problem" on today's trip is urgent (15 minutes), the support inbox
   gets an alert email, Mila takes it from the Unassigned queue.
3. Boris asks why a payout is late: the context panel shows his account; Petar adds an internal note for Finance and
   puts the case on hold.
4. A payout fails five times: an internal case about Boris appears in the Internal queue with the amount and reason.
5. A solved case reopens when Ana writes again within 7 days; after that it is closed and she opens a new request.
6. Boris calls; Mila opens the case for him from the console, writes the summary and replies in the app.
