# Migration step 0b, as built: contact copies (v1)

Date: 9 December 2026. Branch `ms/step-0b-contact-copies`, merged into `microservices`, tag `ms-step-0b-contact-copies`.
Plan: `microservices-migration-plan-v1.md`, step 0b and decision D1.

## What changed and why

Before this step five modules asked the account owners synchronously whenever they needed a person's name or email:
Notifications (`RenterContacts`, `HostContacts`, `AgentContacts`), Messaging, Reviews, Damage claims and Support
(names). After a split every one of those calls would become an HTTP call back into Accounts (or Support), on every
email and every chat. Step 0b replaces them with **event-carried state transfer** (Fowler): the owner publishes the whole
contact as a snapshot after every change, and each reader keeps its own copy.

| Owner | Snapshot event | Compacted topic (key) |
|---|---|---|
| Renters (`RenterAccount`) | `RenterContactDetailsChanged(renterId, email, firstName, lastName, tripUpdateEmails, tipsAndOfferEmails, closed)` | `carsharing.renters.renter-contacts` (renter id) |
| Hosts (`HostAccount`) | `HostContactDetailsChanged(..., mobileNumber, tripUpdateTexts, closed)` | `carsharing.hosts.host-contacts` (host id) |
| Support (`SupportAgent`) | `AgentContactDetailsChanged(agentId, name, email)` | `carsharing.support.agent-contacts` (agent id) |

Published by the aggregate (`registerEvent`) on: opening, every change of name, confirmed email, email preferences,
SMS preferences and verified mobile number, a login that brings a different name or email, and closing. An agent
publishes when first linked and when a sign-in brings a different name or email.

| Reader | Copy (own schema) | Port, unchanged | New adapter |
|---|---|---|---|
| Notifications | `notifications.recipient_contacts`, `notifications.agent_contacts` | `IRecipientDirectory`, `IAgentDirectory` | `CopiedRecipientDirectory`, `CopiedAgentDirectory` |
| Messaging | `messaging.participant_names` | `IParticipantDirectory` | `CopiedParticipantDirectory` |
| Reviews | `reviews.reviewer_names` | `IReviewerDirectory` | `CopiedReviewerDirectory` |
| Damage claims | `claims.party_names` | `IPartyDirectory` | `CopiedPartyDirectory` |
| Support | name and email on `support.requester_standings` | `IRequesterDirectory` | `CopiedRequesterDirectory` |

Every copy is an audited, soft-deleted aggregate (`_aud` table, `BaseAggregateRoot`); "later `occurredAt` wins", so a
repeated or late event changes nothing. Support keeps the contact on its existing per-account `RequesterStanding`
with its own `contact_changed_at`, so the standing's and the contact's clocks never mix. The open host services
`RenterContacts`, `HostContacts`, `AgentContacts` and their records are deleted, and the five readers' `package-info`
now allow only `renters :: events` and `hosts :: events`.

Migrations: V163 messaging, V164 reviews, V165 claims, V166 support, V167 notifications (new schema). They are folded
into the fresh baseline in step 1.

## Deviations from the plan, and why

1. **No backfill runner and no `live|copy` switch.** Marko decided (9 December 2026) that the microservices branch
   starts from a fresh database. Every account then publishes its first snapshot when it is opened, so there is
   nothing to backfill, and the rollback is the branch itself (`main` keeps the monolith with the old ports).
2. **A retry job for Notifications** (`UndeliveredNotificationsJob`), not in the plan. With copies, a message can
   arrive before the account's first snapshot: `RenterRegistered` (welcome email) and `RenterContactDetailsChanged`
   are published together but handled by two asynchronous listeners. The lookup now fails as a *transient*
   `NotificationDeliveryException` instead of logging "does not exist", the event publication stays incomplete, and
   the job resubmits Notifications' failed publications (every 15 s, the pause doubling up to 1 h, at most 10
   attempts; after that it stays parked as `FAILED` in `event_publication`). Spring Modulith alone retries only on
   restart. This is the in-process form of the "redelivery, then park" rule the inbound relay (step 3) gets on Kafka.
3. **Agent snapshots carry no `active` flag:** staff agents have no deactivation in the model yet.

## How it was verified

The branch ran on `:8091` beside the working monolith on `:8080`: database `carsharing_ms` (fresh) on the same
Postgres, the same Keycloak realms, its own Kafka on `:9192` (UI `:8095`) and mail catcher (`:5090`), from
`docker-compose/docker-compose.side-by-side.yml`.

- Build compiles; Spring Modulith `detectViolations()`: 16 modules, 0 violations.
- 80 event types externalized to 17 topics (77 + 3 snapshots; 14 + 3 compacted topics). `kafka-topics --describe`
  shows `cleanup.policy=compact` on the three contact topics; records carry key = account id and the
  `event-type` / `event-id` headers.
- `seed-demo.sh`: one renter, one host. Every copy has one row per account (Notifications 2, Messaging 2, Reviews 2,
  Claims 2, Support 2). The three sign-up emails that raced the first snapshot failed once and were sent by the retry
  job about 15 to 60 seconds later; the outbox then had 0 incomplete entries.
- The host changed name, SMS preference (off, on) and email preferences: all six copies showed "Anastasija Hostovska"
  within a second; the chat shows "Anastasija H.".
- A staff login linked the agent: `notifications.agent_contacts` has its name and email.
- A booking (fake card, instant): "New booking" to the host, "Booking confirmed" to the renter, the host's text in the
  log; a support case: "We got your request". Outbox empty at the end.

## Rollback

Revert the merge on `microservices`, or check out `v1-modular-monolith`. The new tables and topics are additive.
