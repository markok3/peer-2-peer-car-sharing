# Migration step 4: the media service (v1, as built)

Plan: `microservices-migration-plan-v1.md`, step 4. Branch `ms/step-4-media-service`, merged into `microservices` and
tagged `ms-step-4-media-service`. The first module out of the monolith: Media runs as its own deployable with its own
database and Flyway history, publishes its events through its own outbox to Kafka, and the monolith's six listeners
get them through the inbound relay from step 3, unchanged.

## What was built

- **`contracts/media-events`** (artifact `carsharing-media-events`): `ImageProcessed`, `ImageRejected` and their
  `package-info` (`@NamedInterface("events")`), moved with `git mv`, package `com.carsharing.media.events` unchanged.
  The service and the monolith both depend on it, so producer and consumers share one record per event.
- **`services/media`** (artifact `carsharing-media`, image `carsharing/media`, port 8082): `MediaServiceApplication`
  in `com.carsharing` (`@Modulithic`, the same annotations as the monolith's) and a copy of `com.carsharing.media`
  (api, application, domain, infrastructure), the S3 SDK, Thumbnailator, TwelveMonkeys and `webp-imageio`. Its
  `application.yml` holds only what Media needs: `app.media.*`, `app.events.owned-modules: media`, the Kafka audit
  sink (`STAFF_ACTIONS_SINK=kafka`), the security issuers (no CORS: the gateway answers it), OpenTelemetry.
- **Database `carsharing_media`, user `carsharing_media`** (D7): `deploy/compose/postgres/init/03-create-service-databases.sh`
  (idempotent, also run by hand on an existing volume). Flyway history of its own: `V1__platform.sql` (the step-3
  template) and `V2__media_baseline.sql` (the monolith's `media/V15__media_baseline.sql`, unedited). Media's next
  migration is V3, in the service.
- **Gateway:** route `media-api` (`/api/v1/media/**`, `/api/v1/admin/media/**`) to `MEDIA_URL` (default
  `http://localhost:8082`), above the monolith's catch-all, with its own circuit breaker `media` and the GET retry.
- **Monolith** (`application.yml`): `app.modules.media.enabled: false` (`APP_MODULES_MEDIA_ENABLED`), the relay on
  for `carsharing.media.images` and `carsharing.audit.staff-actions` (group `carsharing-monolith`). Hosts, Listing,
  Inspections, Claims, Messaging and Support keep their `MediaEventsListener`s as they were. The media code stays in
  the monolith, switched off, for the rollback (see "Finish" below).
- **Owned modules follow the switches** (platform change): a module switched off with `app.modules.<module>.enabled`
  is never owned, so the monolith needs only the switch; `app.events.owned-modules` stays empty there. The log line
  reads "Events of all modules but [media] are externalized to 17 Kafka topics".
- **`logback-spring.xml`** moved to the platform library, so every deployable exports its logs the same way.
- **Compose:** `media` in `docker-compose.apps.yml` and `media-ms` (port 8092, database `carsharing_ms_media`) in
  `docker-compose.side-by-side.yml`; both gateways get `MEDIA_URL`.
- **`scripts/cutover-media-service.sh`**: the cutover below, for the side-by-side stack (names are variables).

## Cutover (as run on the side-by-side stack)

1. No open publication for a `com.carsharing.media.*` listener in the monolith (no image half-processed).
2. Start the service on its empty database: Flyway V1, V2.
3. Maintenance: stop the monolith (locally the whole API is down for about a minute; in production the gateway's media
   routes would answer 503 instead).
4. Copy the `audit.revisions` rows `media.images_aud` refers to, with the same ids, and move the sequence past them.
   This has to come before step 5: `images_aud.rev` has a foreign key to `audit.revisions` (the plan had it after).
5. `pg_dump --data-only --schema=media` from the monolith's database into the service's: 32 images, 96 history rows.
6. Set the monolith's consumer group to the end of `carsharing.media.images` (`kafka-consumer-groups --reset-offsets
   --to-latest`): the older records are events the monolith published itself. The audit topic is read from the start.
7. Start the new monolith (Media off, relay on) and the new gateway (media route).
8. `REVOKE INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA media` from the monolith's user: the old tables stay,
   read-only.

**Rollback (during the soak):** `APP_MODULES_MEDIA_ENABLED=true` and the relay without `carsharing.media.images`
(`EVENTS_INBOUND_TOPICS=carsharing.audit.staff-actions`), `MEDIA_URL` pointing at the monolith, the grants restored,
and the images the service created after the cutover copied back with their history rows.

**Finish (after the soak, not done yet):** `git rm` the media code from the monolith with its libraries and
`app.media.*`, `spring.flyway.ignore-migration-patterns: "*:missing"`, and `ALTER SCHEMA media RENAME TO retired_media`
in a monolith migration. Until then Media's code exists twice; a change to Media goes into the service only.

## Deviations from the plan

- **Media's Flyway history is V1 + V2**, not V1 + V2 + V3 (old V8 and V14): step 1 squashed the history into one
  baseline per schema (Marko: fresh database on this branch).
- **Revisions are copied before the images** (foreign key), see cutover step 4.
- **No Helm chart for Media** (and no HPA): Kubernetes is the last step (Marko, 2026-12-09).
- **The monolith's owned modules come from the switches** instead of an explicit list without `media`.

## What was verified (Docker Compose, side by side)

- `./mvnw -DskipTests package` and `jib:dockerBuild` for the gateway, the monolith and Media.
- Modulith verify: the monolith 16 modules, 0 violations (`media` still there, holding the contract package from the
  jar, risk R15); the service 2 modules (`shared`, `media`), 0 violations.
- Startup: the service migrated V1 and V2 and sends to 2 topics (`carsharing.media.images` and
  `carsharing.audit.staff-actions`); the monolith logged Media switched off, 17 topics, the relay on both topics.
- `seed-demo.sh` through the gateway: the host's profile photo and six cars with 15 photos, all processed by the
  service (48 images there: 32 copied, 16 new). The monolith's inbox has 16 `ImageProcessed`, and each of the six
  `MediaEventsListener`s ran 16 times with none open.
- Each place an image shows: a chat photo `READY` for the other side (Messaging), a support case photo `READY`
  (Support), the host's photo on the car page (Hosts and Listing). Staff reprocessing through the gateway answered 202
  and is in the monolith's `audit.staff_actions` ("Sam Admin", `CHANGE`, `media.reprocessing`), sent by the service
  over Kafka. Inspections and Claims: their listeners ran for every relayed image (above); no trip was driven through
  check-in or a claim in this step.
- Consumer group `carsharing-monolith`: lag 0 on all partitions of both topics. Both outboxes empty.
- Kafka stopped for two minutes: an upload went through (202, `READY` in the service, one open outbox entry there),
  Hosts refused the photo while it had not heard of it (422); after Kafka came back the outbox resent the event and
  Hosts accepted the photo (about a minute later). Both outboxes empty afterwards.
- One side effect of the step-3 test: the monolith's relay read the audit topic from the start and stored the staff
  search made on the step-3 throwaway instance ("renters.search"). A real action, only on another database.

## Not verified / open

- Images are built for linux/amd64 (Jib's default) and run emulated on Apple silicon; startup is still about 15 s.
- Two replicas of the service (job locks, the relay's consumer group) wait for a later step.
- The finish (removing the media code from the monolith) is left for after the soak.
