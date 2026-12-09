# Migration step 5: the notifications service (v1, as built)

Plan: `microservices-migration-plan-v1.md`, step 5. Branch `ms/step-5-notifications-service`, merged into
`microservices` and tagged `ms-step-5-notifications-service`. The second module out of the monolith and the first pure
consumer: Notifications follows 56 event types on 14 topics through the inbound relay, keeps its own contact copies
(step 0b) and has no HTTP API. The monolith's code that publishes those events is unchanged.

## What was built

- **Eight contract libraries** (`contracts/<module>-events`, artifacts `carsharing-<module>-events`): `renters`,
  `hosts`, `listing`, `booking`, `payments`, `claims`, `reviews` and `support`. Each is the module's `events` package
  moved with `git mv`, package names unchanged, built like `contracts/media-events` (depends only on the kernel and
  the Modulith API). The monolith depends on all of them; the service on the eight. The `events` packages imported
  only their own events and `shared.domain`, so nothing else had to move.
- **`services/notifications`** (artifact `carsharing-notifications`, image `carsharing/notifications`, port 8083):
  `NotificationsServiceApplication` in `com.carsharing` and a copy of `com.carsharing.notifications` with its email
  (`smtp`, `sendgrid`, `log`) and SMS (`log`, `twilio`) providers, the templates (`notifications/email`,
  `notifications/sms`), `spring-boot-starter-mail` and `app.notifications.*`. Secrets (SendGrid, Twilio) only from
  the environment, as in the monolith. `app.events.owned-modules: notifications` (it publishes nothing but the
  shared kernel's staff actions, and has no staff endpoints), the relay on the 14 topics (group
  `carsharing-notifications`), `management.health.mail.enabled: false` (readiness doesn't depend on the mail server).
- **Database `carsharing_notifications`, user `carsharing_notifications`** (`03-create-service-databases.sh`):
  Flyway `V1__platform.sql` (template) and `V2__notifications_baseline.sql` (the monolith's V14, unedited:
  `recipient_contacts`, `agent_contacts` and their history).
- **Stale processing entries are retried** (`spring.modulith.events.staleness.processing: PT2M`, check every 30 s).
  Found in this step: a listener whose transaction fails *at commit* rolls back its own "failed" mark too and stays
  `PROCESSING` for good, which `UndeliveredNotificationsJob` never resubmits. The relay delivered 30 snapshots of the
  same host at once (a compacted topic keeps duplicates until the segment is compacted), the parallel async listeners
  all tried to insert the first copy, and 25 of them hit the primary key. With the staleness setting they are marked
  failed after two minutes and the job resends them; the copy then exists and the latest snapshot wins. The same holds
  for optimistic-lock conflicts on an update.
- **No gateway route** (no controllers).
- **Monolith:** `app.modules.notifications.enabled: false` (`APP_MODULES_NOTIFICATIONS_ENABLED`). Its log reads
  "Events of all modules but [media, notifications] are externalized". The module's code stays, switched off, until
  the finish.
- **Compose:** `notifications` in `docker-compose.apps.yml` and `notifications-ms` (port 8093, database
  `carsharing_ms_notifications`, mail to `smtp4dev-ms`) in `docker-compose.side-by-side.yml`.

## Switch-over: no data moves (Marko, 2026-12-09)

Marko: existing data need not be moved and can be dropped. From this step on a service starts on an empty database,
with no cutover or copy scripts (`scripts/cutover-media-service.sh` stays as history). Notifications needs no data
anyway: its contact copies fill from the three compacted contact topics. What still matters is not sending old emails
again, so the side-by-side switch was done by hand once:

1. No open publication for a `com.carsharing.notifications.*` listener in the monolith.
2. Stop the monolith, note the time T.
3. The service's group `carsharing-notifications`: the three contact topics `--to-earliest`, the other eleven
   `--to-datetime T`. (The plan's separate contacts group was not needed: one group, two resets.)
4. Start the service, then the monolith with Notifications off.

Result: one renter, one host and one agent, and one copy of each. On a fresh environment none of this applies: both
start empty and the service reads every topic from the start.

## Deviations from the plan

- **One consumer group**, not a separate `carsharing-notifications-contacts` group with consumers held back.
- **56 event types**, not 53: the claims v3 and deposit events added since the plan.
- **No data copy, no cutover script** (Marko's decision above).
- **The staleness setting** above, not in the plan.
- No Helm chart (Kubernetes is the last step).

## What was verified (Docker Compose, side by side)

- `./mvnw -DskipTests package` and `jib:dockerBuild` for all deployables.
- Modulith verify: the monolith 16 modules, 0 violations; the service 11 modules (`notifications`, `shared` and the
  eight contract packages as modules with no code of their own), 0 violations.
- Startup: Flyway V1 and V2 in the service, the relay on 14 topics.
- The same flow before (monolith sending) and after (service sending), through the gateway: a booking cancelled by the
  host, an email change asked and cancelled, a support case answered and solved by staff. smtp4dev got the same eight
  emails by subject and recipient both times (`Booking confirmed`, `New booking`, `Booking cancelled`, `Your trip ...
  was cancelled`, `Confirm your new email address`, `Someone asked to change your account's email`, `We got your
  request`, `Your request is solved`), and the host's text went out once, from the monolith before and from the
  service after (log provider).
- Inbox: the group was moved back three records on the bookings topic. The two records from after T (already
  handled) sent nothing again; the older ones, never read by the service, sent their emails once. Before this step a
  redelivered publication sent its email twice.
- The 25 stuck contact copies above were resent after the staleness fix and completed. Lag 0 on all 14 topics (and
  on the monolith's group); no open publication in the service or in Media.

## Not verified / open

- One open publication in the monolith, not caused by this step: Balances' `TripPaymentRefunded` arrived before the
  earning of the same payment (the flow cancels a second after booking), so the listener threw "No earning yet" as
  designed. The monolith resends failed publications only on restart; Balances needs a retry job like Notifications'
  (or the staleness and resubmission setting in the platform). The same is true on main.
- SendGrid and Twilio were not called (log and smtp providers locally).
- The finish (removing the notifications code from the monolith) is left for after the soak, as for Media.
