# Support system v4: domain-driven research

Follows `support-system-v1-research.md` (what modern apps do), `support-system-v2-plan-in-app-messaging.md` (the
plan that was built) and `support-system-v3-separate-staff-app.md` (the staff console as its own app). All kept as
they were.

Marko asked (2026-12-07) for domain-driven research on support, and whether support should be a different
frontend. v2 and v3 were already built when the question arrived, so this document does two things:

1. Models the support domain from scratch with DDD's tools: subdomains, bounded contexts, event storming,
   ubiquitous language, aggregates and the context map.
2. Checks the built `support` module and the two frontends against that model, and lists what should change.

Short answer: the built model holds up. Support is a supporting subdomain in its own bounded context. The case is
the right aggregate, and the frontends split by who uses them, not by module. The research finds six gaps (section 9).
None of them is a wrong boundary. They are missing time-based events and policies, and two terms to sharpen.

---

## 1. The problem space: what support is for in a car-sharing marketplace

A peer-to-peer marketplace sells trust between strangers: a renter drives a stranger's car, a host lends it.
When something goes wrong (the car isn't there, a charge looks wrong, a payout is missing, someone feels unsafe),
support is how the platform keeps that trust. Turo, Getaround and Airbnb all treat support as a promise that is
part of the product: 24/7 safety lines, help during trips, and someone who decides when the two sides disagree.

What the domain experts (support agents, team leads) care about, from v1 Part A:

- **Who needs help, and how badly.** A renter stuck at the pick-up spot at 9 pm is urgent. A host asking how to
  change a photo is not.
- **That nobody waits too long.** Response-time targets (SLAs) per urgency, and seeing who is waiting the longest.
- **Context without asking.** The trip, the payment and the account, so agents don't ask questions the platform can
  already answer.
- **One owner per matter.** A case has an assignee and a history. Notes that only staff see, replies the customer
  sees.
- **Closure and learning.** Solved, then closed. A satisfaction rating. Later, numbers per topic.

## 2. Subdomains (problem space)

| Subdomain | Type | Why |
|---|---|---|
| Booking, Listing, trips, pricing | **Core** | What makes the marketplace different and earns money |
| Trust & safety (verification, fraud, safety incidents) | Core, partly bought | Decides whether strangers can trust each other (license checks are already bought: Veriff) |
| **Customer support** (cases, SLAs, agents) | **Supporting** | Needed, and tied to our own concepts (trips, holds, payouts), but not what customers choose us for. A great helpdesk doesn't win a renter; a bad one loses them |
| Claims (damage, reimbursements, liability) | Supporting, later core | Its own language (claim, deductible, liability, evidence) and rules; v1 section 5 |
| Help centre (articles, search) | Generic | Any knowledge base does it; buy or keep static pages |
| Email, SMS, identity (Keycloak) | Generic | Already bought or generic modules (`notifications`, Keycloak) |

What this means for how we build it, following the usual DDD guidance on subdomain types:

- **Supporting means build it simply.** Don't over-engineer and don't make it core: no event sourcing, no CQRS (also a
  project rule), plain aggregates and queries on the same model. That is what v2 did.
- **Build or buy.** A supporting subdomain is a candidate to buy (Zendesk, Freshdesk, Intercom). v2 builds because
  the context agents need lives in our own modules (trips, holds, payouts, disputes) and must stay in-app. A bought
  helpdesk would need the same adapters, plus a second login and per-agent fees. Revisit this if the team grows
  past roughly ten agents or needs phone and omnichannel routing. The split-ready design keeps the swap possible:
  everything Support needs from others is a port or an event.
- **Keep claims out.** Claims will grow their own rules: money, evidence, deadlines and the insurer. Put them in
  Support and the context becomes a big ball of mud. A claim may *start* from a case, but it lives in its own
  context (section 6).

## 3. Event storming (big picture, then process level)

Written as an event-storming board: **domain events** (past tense), **commands** that cause them, **actors**,
**policies** ("whenever X, then Y"), **read models** people look at, **external systems** and **hot spots** (open
questions). ✓ = built in v2, ○ = not built.

### 3.1 Timeline of one case

| Actor / trigger | Command | Domain event | Policy that follows |
|---|---|---|---|
| Renter or host | Ask for help (topic, subject, trip?, message) | ✓ **Case opened** (`SupportCaseOpened`) | ✓ Set priority by rules; ✓ start the first-reply clock; ✓ email "we got it"; ✓ urgent → alert the team inbox |
| Staff (after a call) | Open a case for an account | ✓ Case opened (origin STAFF) | ✓ Same priority and clock; no "we got it" email |
| Payments / Balances event | (policy, no human) | ✓ Case opened (internal) | ✓ Refund failed, payout failed, bank dispute → internal case, high |
| Agent | Take the case / assign it | ✓ Case assigned (not published) | New → open |
| Agent | Reply (and then: pending, open, on hold, solved) | ✓ **Reply posted** (`SupportReplyPosted`) | ✓ Stop the clock; ✓ email "support replied"; ✓ first reply time recorded |
| Agent | Add an internal note | ✓ Note added (not published) | ✓ On an internal case the note is the answer: stops the clock |
| Requester | Write in the thread | ✓ Requester wrote (not published) | ✓ Pending or solved → open; ✓ restart the clock |
| Agent | Change priority | ✓ Priority changed (not published) | ✓ Due time moves to the new target |
| Clock | (time passes) | ○ **Reply overdue** | ○ Tell the assignee or the team (today only visible as "overdue" in the queue and the numbers strip) |
| Agent or requester | Mark solved | ✓ **Case solved** (`SupportCaseSolved`) | ✓ Email "solved, rate us" (not when the requester solved it) |
| Clock | (pending 10 days) | ✓ Case solved (by the system) | ✓ Same email |
| Requester | Rate the help | ✓ Satisfaction rated (not published) | Counts in the 30-day number |
| Clock | (solved 7 days) | ✓ Case closed (not published) | Closed for good: writing again means a new case |

### 3.2 Hot spots (open questions found while storming)

1. **Overdue replies are silent.** The SLA is the domain's central promise. Breaking it is a domain event (*reply
   overdue*), but today nobody is told: an agent must look at the queue. → gap G1.
2. **Priority is decided once.** A "booking" case opened a week before pick-up stays normal when the pick-up day
   arrives, though the rule would make it high on that day. → gap G2.
3. **The account goes away.** When a renter or host account is closed or suspended (`RenterClosed`,
   `HostSuspended`, ...), their open cases carry on as if nothing happened. Pending cases wait for someone who can't
   log in, and agents don't see the account's state on the case list. → gap G3.
4. **"Requester" on cases nobody requested.** Internal cases (a failed payout) and staff-opened cases are *about* a
   host, who never asked. The word fits two of the three origins. → gap G4 (language).
5. **"Request" or "case"?** Renters and hosts say *request* (and see "My requests"); agents say *case*. → language
   decision, section 4.
6. **Trip facts change.** The trip is copied when the case is opened (`CaseTrip`), and the staff view also asks
   Booking for the trip as it is now. Which one is the truth? → decided: the copy is "what the requester was looking
   at", the live answer is "what is true now"; the console shows the live one with the copy as a fallback. Fine as built.
7. **Duplicate cases.** A renter may open two cases about one trip. → v2 caps open cases at 5 per requester;
   merging cases is a later console feature (Zendesk's "merge"). Not a model problem.
8. **A case about money.** Agents will want to refund or compensate from the case. → never in Support: Payments owns
   money, so the console links to Payments' own admin actions later (rule: Support never changes another module).

## 4. Ubiquitous language (the `support` context)

| Term | Meaning | Not to be confused with |
|---|---|---|
| **Support case** | One matter support handles, from opening to closing | A *conversation* (Messaging: renter ↔ host chat), a *claim* (later context) |
| **Request** | The word renters and hosts see for *their* case. Same concept; only the UI word differs | — |
| **Requester** | The renter or host account a case is about (see G4) | The *agent* |
| **Origin** | How it was opened: by the requester, by staff, by the system | — |
| **Internal case** | A case only staff see; the requester is never told | An internal *note* |
| **Entry** | One numbered item of a case's thread: requester message, agent reply, internal note, system line | A *message* in Messaging |
| **Reply** | An agent's public entry; the requester sees it and is emailed | A *note* |
| **Note** | An agent's internal entry; staff only | — |
| **Agent** | A staff account that works cases (staff realm `sub`) | A *host* or *renter* |
| **Assignee** | The agent who owns the case now | — |
| **Priority** | Urgent, high, normal, low: set by rules, changed by staff | Topic |
| **Topic** | What the case is about, as the requester picks it | Priority |
| **Status** | New, open, pending (waiting for the requester), on hold (waiting for someone else), solved, closed | Booking status |
| **SLA / reply due** | When support's next reply is due: first reply, then after every requester message | — |
| **Overdue** | Reply due has passed and support has not replied (G1 makes it an event) | — |
| **Macro** | A saved reply an agent inserts and edits before sending | A template email (Notifications) |
| **Satisfaction rating** | 1–5 and a comment, once a case is solved | A *review* (Reviews context: trips) |

Decisions on language:

- **Case is the model's word; request is only a UI word.** The ubiquitous language belongs to the domain experts,
  who are the agents. Renters and hosts are customers of the context, not its experts. So the code says
  `SupportCase` everywhere, and the requester's screens say "request". This is translation at the edge, like
  "booking" being called "trip" on the renter's screens. Keep.
- **Status names follow the helpdesk industry** (Zendesk's new, open, pending, on hold, solved, closed). New agents
  already know them. In this lifecycle, only the system closes a case, and a requester's reply reopens a solved
  one. v2 follows both rules (`AGENT_SETS` has no `CLOSED` and no `NEW`).
- **Support's "message" is not Messaging's "message".** That is why it is called an *entry*: the same word with two
  meanings in two contexts is fine in DDD, but here a distinct word avoids mix-ups in shared frontend code.

## 5. Why Support is its own bounded context (and not part of Messaging)

Both have "threads of messages", so the tempting design is "support is just another conversation". The languages
and rules say otherwise:

| | Messaging | Support |
|---|---|---|
| Parties | A renter and a host, equals | A requester and a team (any agent may answer) |
| Lifecycle | Lives as long as the pair has trips | New → … → closed, with SLAs |
| Rules | Read markers, reactions, photos | Priority, due times, assignee, internal notes, rating |
| Who sees what | Both see everything | Notes and internal cases are staff only |
| Time | No promises | Promised response times |

Different rules and a different lifecycle make a different model. Forcing both into one `Conversation` aggregate
would give it flags (`isSupport`, `internal`, `assignee`) that mean nothing for renter ↔ host chats. Two bounded
contexts is the DDD answer, and v2 does that. They share only generic pieces: Notifications for emails and, later,
Media for attachments.

Inside Support, the subparts (cases, agents, macros, satisfaction) share one language and one team, so they stay one
bounded context. Splitting them would create chatty contexts with no independent rules.

## 6. Context map

```
                      ┌──────────────┐  OHS booking.Trips          ┌──────────────┐
                      │   Booking    │────────────────────────────▶│              │
                      └──────────────┘   (ACL: ITripDirectory)     │              │
   ┌──────────┐  OHS RenterContacts / HostContacts                 │              │   events (published language)
   │ Renters, │───────────────────────────────────────────────────▶│   SUPPORT    │──────────────────────────▶ Notifications
   │  Hosts   │   (ACL: IRequesterDirectory)                       │ (supporting) │   SupportCaseOpened,         (emails)
   └──────────┘                                                    │              │   SupportReplyPosted,
   ┌──────────┐  events: TripPaymentRefundFailed,                  │              │   SupportCaseSolved
   │ Payments │───────── TripPaymentDisputed ─────────────────────▶│              │
   └──────────┘   (ACL: MoneyEventsListener → internal case)       │              │
   ┌──────────┐  events: PayoutFailed                              │              │
   │ Balances │───────────────────────────────────────────────────▶│              │
   └──────────┘                                                    └──────┬───────┘
   ┌──────────────────┐  conformist: agent id = staff `sub`               │ OHS /api/v1/admin/support/**
   │ Keycloak (staff) │──────────────────────────────────────────▶        ▼
   └──────────────────┘                                          Staff console (separate app)
```

| Relationship | Pattern | Notes |
|---|---|---|
| Booking → Support | Customer/supplier; Booking publishes an **open host service** (`booking.Trips`), Support translates it in an **anticorruption layer** (`BookingTripDirectory` → `Trip`) | One hop; becomes a REST call after the split |
| Renters, Hosts → Support | Open host services (`RenterContacts`, `HostContacts`) behind Support's ACL (`AccountModulesRequesterDirectory`) | Names only |
| Payments, Balances → Support | **Published language** (their events); Support's listener is the ACL that turns a money event into an internal case | Support depends on their events, never on their models |
| Support → Notifications | Support publishes events; Notifications conforms to them | Nothing else depends on Support |
| Keycloak → Support | **Conformist**: an agent's id is the staff realm's `sub` | Generic subdomain |
| Support → staff console | Open host service (REST) | The console holds no domain rules |
| Support ↔ Claims (later) | Customer/supplier: a case may *start* a claim through Claims' API; Claims publishes `ClaimDecided`, which Support may note on the case | Keep the languages apart |

Split-readiness check (the project's rules): Support owns its tables, keeps local copies (`Requester` name,
`CaseTrip`, `Assignee` name), changes no other module, asks one hop and publishes events. To extract it, replace the
two directory adapters with REST clients and put its events on a broker. Nothing else changes.

## 7. Aggregates (solution space)

Following Vernon's rules: protect true invariants inside one aggregate, keep aggregates small, reference other
aggregates by identity, and use eventual consistency outside the boundary.

### 7.1 Invariants and where they must live

| Invariant | Needs | Aggregate |
|---|---|---|
| Entries are numbered 1, 2, 3 … with no gaps | The case's `lastSequence` | `SupportCase` |
| A closed case takes nothing new | Case status | `SupportCase` |
| An internal case takes no public reply and is never shown to its requester | `internal` | `SupportCase` |
| The requester's message reopens a pending or solved case and restarts the clock | Status + SLA fields | `SupportCase` |
| A public reply stops the clock; the first reply time is kept | SLA fields | `SupportCase` |
| One rating, only while solved | Status + satisfaction | `SupportCase` |
| Read markers only move forward and never past the last entry | Counters | `SupportCase` |
| At most 5 unsolved cases per requester | A count over cases | Checked when opening (count passed in), the only cross-case rule |
| An entry's text and author never change | The entry | `CaseEntry` |
| A retired macro is not offered | The macro | `SupportMacro` |

Every rule that changes with a new entry is about the *case*, not the entries. So the case is the consistency
boundary, and entries hold no rule that needs other entries.

### 7.2 Why entries are their own aggregate (and saved with the case)

A thread grows without bound. Putting entries inside `SupportCase` would load the whole history for every reply:
the "large cluster" aggregate Vernon warns against. v2 makes `CaseEntry` its own aggregate, referenced by the case
only through numbers (`lastSequence`, `lastAgentReplySequence`, read markers). The case decides, and the entry
records. Posting saves the locked case and the new entry in one transaction. This is the same documented exception
as Messaging's `Conversation` and `Message`, because the sequence and the SLA must change atomically with the entry.
**Verdict: right as built.**

### 7.3 The other aggregates

- **`SupportAgent`**: a local copy of a staff identity (name, email), conformist to Keycloak. It is its own
  aggregate because an agent outlives cases. Cases hold `Assignee` (agent id and name, a copy) by value.
- **`SupportMacro`**: independent, no rule shared with cases. Retired, never deleted.
- **Value objects**: `Requester`, `CaseTrip`, `Assignee`, `Satisfaction`, `SlaTargets`. Domain services and policies
  as plain objects: `PriorityRules`, `SlaPolicy`.

### 7.4 Read side without CQRS

Queues, the numbers strip and "my requests" are queries on the same model (`SupportCaseSpecifications`, repository
finders), as the project rules require. The queue sorting (overdue first, then due time) relies on `replyDueAt` being
a column on the case. That is one more reason the SLA belongs to the case.

## 8. Frontends: one per audience, not one per context

Marko's question: "support should be a different frontend, don't you think?" Yes for staff, no for requesters.

- **A frontend follows its users, not the backend's modules.** In DDD terms, a UI is not a bounded context. It
  composes several contexts for one audience. The main app composes Booking, Listing, Messaging, Reviews and Support
  for renters and hosts. The staff console composes Support and, later, other staff tools for agents.
- **Staff get their own app (v3, built).** It is a different audience with a different identity provider realm,
  different risks (agents see every account) and a different release pace. Later it can sit behind a VPN. It will
  also hold other staff tools (account review, claims, payments admin), so it is "the staff app", not a "support
  app".
- **Requesters stay in the main app (v2, built).** Help belongs where the problem is: on the trip page ("Get help")
  and in the account menu. A separate support site for renters and hosts would mean a second login and lose the trip
  context. Every marketplace studied in v1 keeps help inside its main app.
- **When Support becomes a service**, both frontends call it over the same API. Nothing in either app has to move.

## 9. Check of the built model, and what should change

| # | Finding | Verdict | Change |
|---|---|---|---|
| — | Support is its own bounded context, separate from Messaging and Claims | Right | — |
| — | `SupportCase` as root, `CaseEntry` separate and saved with the locked case | Right | — |
| — | Status lifecycle and who may set what (system-only close, no way back to new) | Right, matches the industry | — |
| — | Context map: OHS + ACL for queries, events for state, no changes to others | Right | — |
| — | Staff console separate, requester screens in the main app | Right | — |
| **G1** | Breaking the SLA is the domain's key event, but it is not modelled: no *reply overdue* event, nobody is told | Gap | `SupportCase.flagOverdue(now)` from the housekeeping job, once per due time (`overdue_notified_at`); event `SupportReplyOverdue`; Notifications emails the assignee, or the team inbox when unassigned. Urgent and high only, to avoid noise |
| **G2** | Priority is decided once; trip cases don't escalate as the trip day nears | Gap | The housekeeping job re-applies `PriorityRules` to open trip cases each day (only upwards, never over a staff change: `priority_set_by_staff`); system line "Priority raised: pick-up tomorrow" |
| **G3** | Closed or suspended accounts leave their cases waiting | Gap | Listen to `RenterClosed`, `HostClosed` (and suspended): note it on the open cases ("Account closed"), and solve pending ones so they don't wait for nobody. Agents keep internal ones |
| **G4** | "Requester" is wrong for internal and staff-opened cases | Language | Keep the field (renaming columns and the API costs more than it brings). Define it in the glossary as "the account the case is about". The console shows "Requester" for requester-opened cases and "About" for the rest |
| **G5** | Events that agents and reports will need are not published: case assigned, reopened, closed, satisfaction rated | Later | Publish them when there is a listener (QA dashboards, CSAT follow-up); recording them as internal events now costs little but has no reader yet |
| **G6** | No *merge* of duplicate cases | Later | A console feature on the same aggregate (`mergeInto(otherCase)`: a system line, the source solved). No model change needed now |

Recommendation: build G1–G4 as the next small iteration (v5). They are the time-based and account-based policies
the event storming found, plus one label. They need no new aggregate and no new context: a migration for two columns
(V121), one event, one listener and one email template. G5 and G6 can wait until there is a reader or a team big
enough to create duplicates.

## 10. Sources

- Vaughn Vernon, *Effective Aggregate Design*, parts I–III (DDD Community):
  https://www.dddcommunity.org/wp-content/uploads/files/pdf_articles/Vernon_2011_1.pdf,
  https://www.dddcommunity.org/wp-content/uploads/files/pdf_articles/Vernon_2011_2.pdf,
  https://www.dddcommunity.org/wp-content/uploads/files/pdf_articles/Vernon_2011_3.pdf
- Vaughn Vernon, *Implementing Domain-Driven Design*, chapter 10 (Aggregates):
  https://www.oreilly.com/library/view/implementing-domain-driven-design/9780133039900/ch10lev1sec3.html
- Microsoft, *Using tactical DDD to design microservices*:
  https://learn.microsoft.com/azure/architecture/microservices/model/tactical-ddd
- The Open Group, *Domain-Driven Design: Strategic Patterns*:
  https://pubs.opengroup.org/architecture/o-aa-standard/DDD-strategic-patterns.html
- Zendesk, *About the ticket lifecycle and ticket statuses*:
  https://support.zendesk.com/hc/en-us/articles/8263915942938-About-the-ticket-lifecycle-and-ticket-statuses
- Zendesk, *About open vs pending and on-hold tickets*:
  https://support.zendesk.com/hc/en-us/articles/4408843029658-About-open-vs-pending-and-on-hold-tickets
- v1 research (`support-system-v1-research.md`), sections 2, 3, 10 and Part C, and its sources.
