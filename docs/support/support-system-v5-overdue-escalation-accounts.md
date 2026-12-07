# Support system v5: overdue alerts, trip escalation and closed accounts

Iteration 5 of the support system. Earlier iterations stay as they were:
`support-system-v1-research.md`, `support-system-v2-plan-in-app-messaging.md`,
`support-system-v3-separate-staff-app.md`, `support-system-v4-domain-driven-research.md`.

v4 checked the built module against a domain-driven model and listed six gaps. v5 builds the four it recommended
(G1–G4). G5 (more published events) and G6 (merging duplicate cases) wait until there is a reader or a bigger team.

## 1. What changed, in the domain's words

| Gap | Rule now in `SupportCase` | Who triggers it |
|---|---|---|
| **G1** Reply overdue | `reportOverdue(now)`: when an urgent or high case's reply due time has passed and support hasn't replied, the case registers `SupportReplyOverdue` **once per due time** (`overdue_reported_for` = the due time reported). A new due time (a reply, a requester message, a priority change) can be reported again. Normal and low cases are never reported, to keep the noise down | `CaseHousekeepingJob` (every `app.support.housekeeping`, 15 minutes) |
| **G2** Trip escalation | `raisePriorityForTrip(...)`: `PriorityRules` applied again to the trip as Booking reports it today. Only upwards, only while the case is active, never once staff chose the priority (`priority_set_by_staff`, set by `reprioritize`). An internal system line says why: "Priority raised from Normal to Urgent: the trip starts tomorrow." The reply due time is worked out again for the new priority | `CaseHousekeepingJob`, for trip cases whose trip starts within a day and hasn't ended (`SupportCaseSpecifications.tripPriorityMayRise`) |
| **G3** Suspended or closed accounts | `requesterAccountChanged(state)`: an internal line "The host's account was closed." on every unsolved case of that account; `requester_account_state` shows it in the console. A **closed** account's pending case is solved at once (nobody can answer), without the "solved" email. A closed account takes notes only: a public reply or setting it to pending is refused (422). Idempotent | `AccountEventsListener` on `RenterSuspended`, `RenterClosed`, `HostSuspended`, `HostClosed`, each case in its own transaction |
| **G4** "Requester" | No rename (columns, API and events stay). The staff console says **Requester** for cases the account opened and **About** for cases staff or the system opened | Staff console only |

## 2. Who is told about an overdue reply

`SupportReplyOverdue(caseId, subject, priority, internal, assigneeId, dueAt)` is published from `support.events`.
Notifications' `SupportNotificationsListener.alertOverdue` emails `SUPPORT_REPLY_OVERDUE` (category `ACCOUNT`, link
`STAFF_APP_URL` + `/cases/{id}`):

- to the **assigned agent**, whose email it asks Support through the new open host service `support.AgentContacts`
  (`contactOf(agentId)` → `AgentContact(agentId, name, email)`, from `SupportAgent`). Notifications reaches it only
  through its own port `IAgentDirectory` (adapter `infrastructure.directory.SupportAgentDirectory`), like
  `IRecipientDirectory` over `RenterContacts`/`HostContacts`;
- to the **support inbox** (`SUPPORT_ALERTS_EMAIL`) when the case is unassigned or the agent has no email; nobody when
  that is empty too.

The requester is never told: the overdue alert is for staff only.

## 3. Module dependencies

- Support now also depends on `renters :: events` and `hosts :: events` (G3). Still one-way: neither knows Support.
- Notifications now depends on `support` (root: `AgentContacts`), next to `support :: events`. Support never depends
  on Notifications, so no cycle.

## 4. Database (V121)

`support.cases` and `support.cases_aud` gain:

| Column | Meaning |
|---|---|
| `overdue_reported_for TIMESTAMP(6)` | The reply due time already reported as overdue |
| `priority_set_by_staff BOOLEAN NOT NULL DEFAULT FALSE` | Staff chose the priority: the trip rule leaves it alone |
| `requester_account_state VARCHAR(20)` | `SUSPENDED` or `CLOSED` (check constraint), `NULL` = active |

The late-reply query uses the V120 index on status and due time.

## 5. Staff console

- Queue column "Account" (was "Requester") with an *Account suspended* / *Account closed* badge.
- Case page: the account panel is captioned "Requester" or "About" (G4) and shows the same badge.
- The composer is **notes only** for internal cases and for closed accounts, with the reason shown.
- The status menu offers Open, Pending, On hold and Solved. Pending is hidden when nobody can answer (internal case,
  closed account). Closed is no longer offered: only housekeeping closes a case (the backend refused it already).

## 6. How it was checked

Against a scratch database and a second API instance with short SLAs (urgent 1 minute, high 2 minutes) and a
1-minute housekeeping run:

- an unassigned high case's overdue email went to the support inbox once; an assigned one to the agent once;
- suspending a host added the note; closing the host solved its pending case without an email; a reply to it
  returned 422 and a note was accepted;
- staff setting the priority set `priority_set_by_staff`;
- the console showed the badges, the "About" caption and the notes-only composer.

The trip escalation (G2) was checked by build and review only: it needs a real confirmed booking a day ahead.

## 7. Still not built

G5 (case assigned / reopened / closed / rated events), G6 (merge duplicates), business-hours SLAs, live push,
attachments, money actions from the console.
