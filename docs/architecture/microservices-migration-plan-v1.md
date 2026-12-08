# Microservices migration plan v1: strangler fig in a monorepo, step by step

Date: 8 December 2026. Status: **plan for Marko to read and approve. Nothing in it is built yet**, and no code was
changed to write it.

Question asked: "Make a detailed, step-by-step plan for moving out into microservices that I can read and approve."

Built on, and not repeating:

- `microservices-grouping-v1-by-the-book.md`: the eight services and the books behind them.
- `microservices-grouping-v2-review-media-first.md`: the same eight services, the runtime-call rule, Media first, a
  step 0, and the open decisions D1 to D6.
- `kafka-step0-v1.md`: done and merged. 77 event types go to 14 topics through Spring Modulith `@Externalized`, with
  the event publication registry as the outbox.
- `docs/diagrams/11-context-map-v6-by-the-book` and `18-event-flows-v6-by-the-book`.
- The code on `main` at `a316f04`: 16 Modulith modules (15 contexts plus `shared`), 15 `@Scheduled` jobs, and the
  synchronous ports listed in grouping v2.
- Marko's course project (`Documents/microservices`, sections 14 to 20). It is the reference for conventions: a
  WebFlux Spring Cloud Gateway, Jib images, Helm charts with a common library chart, Kafka in Kubernetes, and
  OpenTelemetry with Grafana.

Diagram: `docs/diagrams/20-microservices-migration-roadmap-v1.excalidraw` (and `.png`), also the first tab of
`diagrams-viewer-v6-migration-roadmap.html`.

---

## 1. The plan on one page

**Method.** This is a strangler fig in the same repository. The monolith keeps running the whole time. Each step moves
one service out, routes its traffic to the new service, and lets the monolith's copy of the code go quiet. Only after a
quiet week is that code deleted. Every step ends in a working, releasable system. Every step has its own rollback.

**Already decided** (Marko, 8 December 2026, through the project chat):

- The repository becomes a **monorepo**. First the tag `v1-modular-monolith`, then a multi-module Maven build: a parent
  `pom.xml`, `monolith/`, `services/<name>/`, `gateway/`, `shared-lib/`, `deploy/compose` and `deploy/k8s`.
- **Spring Cloud Gateway** stays thin: routing and JWT checks only. It runs in Docker Compose and in Kubernetes, with an
  Ingress in front of it in Kubernetes.
- **No Eureka.** Services find each other by Kubernetes DNS and Compose service names. They call each other with
  `@HttpExchange` clients, wrapped in Resilience4j.
- **Kafka between services. Events stay in-process inside a service.**
- **A database per service**, on one Postgres server at first.
- **Docker Compose** for local development and **Kubernetes manifests** for production. **ShedLock** stops scheduled
  jobs from running twice when there is more than one replica.
- **Order:** finish step 0 (D1, contact copies), then the monorepo, the gateway, Media, Notifications, and then the
  rest. **Trips stays last, as the core.**

**The steps:**

| Step | What | Size | Can stop after it? |
|---|---|---|---|
| 0a | Kafka mirror of 77 events (**done**) | – | yes |
| 0b | D1: contact copies from compacted contact topics | M–L, 3–4 days | yes |
| 1 | Tag `v1-modular-monolith`, monorepo, `shared-lib`, `deploy/compose` | M, 1–2 days | yes |
| 2 | Gateway in front of the monolith, containers, Kubernetes skeleton | L, 3–5 days | yes |
| 3 | Messaging plumbing: inbound relay and inbox, owned topics, ShedLock, module switch | M, 2–3 days | yes |
| 4 | **Media** service | L, 4–6 days | yes |
| 5 | **Notifications** service | L, 3–5 days | yes |
| 6 | **Community** service (Messaging, Reviews), with D4 and D5 | L, 4–5 days | yes |
| 7 | **Support** service, with D4, the first internal HTTP call and the staff audit log | L, 3–5 days | yes |
| 8 | **Host payouts** service (Balances), only with a named driver (D17) | M, 2–3 days | optional |
| 9 | **Catalog** service (Listing, Favourites, Vehicle catalog), with D2 | L, 4–5 days | yes |
| 10 | **Accounts** service (Renters, Hosts) | L, 3–5 days | yes |
| 11 | The monolith becomes the **Trips** service | M, 1–2 days | yes |
| 12 | Production hardening in Kubernetes | XL, 1–2 weeks | – |

Sizes assume one developer: S is up to a day, M is 1 to 3 days, L is 3 to 6 days, XL is 1 to 2
weeks. In total that is roughly **10 to 13 weeks** of focused work.

**An honest note for the thesis** (grouping v2, Newman: "Microservices are not the goal"). Only Media, and maybe
Community, have a business driver today. Everything after step 5 repeats the same recipe on more contexts. For the
thesis, steps 0b to 5 already show every pattern: gateway, database per service, outbox, Kafka, inbox, cutover and
rollback. Steps 6 to 11 add internal HTTP calls with fallbacks, WebSocket state and the upstream contexts. The plan can
stop cleanly after any step.

---

## 2. Rules that hold in every step

1. **One step at a time, and each step ends releasable.** `main` always runs. Each step is a feature branch, merged
   locally once it is verified, and given a local tag (`step-4-media`, ...) so the thesis can diff the steps. Nothing is
   pushed.
2. **Cut the coupling first, then move the code.** Newman says data first, then code. Every synchronous dependency that
   would cross the new service line is turned into an event copy, or into a port whose adapter can become HTTP. That
   happens inside the monolith, and Spring Modulith verifies it there before anything moves.
3. **Between services, state changes travel only as events on Kafka.** Synchronous calls are queries only: one hop,
   through a port the caller owns, as an `@HttpExchange` client with a timeout, a circuit breaker and a fallback.
   These are the same rules as `CONVENTIONS.md` section 2. The network makes them stricter, not different.
4. **Inside a service, events stay in-process.** A service's own modules keep `@ApplicationModuleListener` and the
   event publication registry. Kafka is used only where a service boundary is crossed (D9).
5. **Contracts only grow** (D6, `kafka-step0-v1` section 4). Add fields only. A breaking change is a new event type or
   a new topic. No step may need two services deployed together.
6. **Every service owns its database:** its tables, its outbox (`event_publication`), its Envers revisions, its Flyway
   history and its ShedLock table (D7). No service reads another service's database, not even for a backfill.
7. **No data is ever deleted.** When a module leaves the monolith, its tables are made read-only, and at the end of the
   step its schema is renamed `retired_<module>`. It is never dropped. This is the project's no-hard-delete rule,
   applied to the migration itself.
8. **The frontend does not change.** The gateway takes port 8080 and the same `/api/v1/...` and `/ws` paths. The
   Next.js `/auth` proxy to Keycloak stays as it is.
9. **Package names do not change.** `com.carsharing.media...` stays `com.carsharing.media...` in `services/media`.
   Listener ids in the outbox, the event type names on Kafka, `git log --follow` and the course-style layers all stay
   valid.
10. **Verification without test code** (this project has no tests). Each step uses the same tools as step 0:
    - the throwaway Spring Modulith `detectViolations()` runner, on every deployable that changed;
    - the smoke flows (`scripts/seed-demo.sh`, the booking flow, plus the flows each step names);
    - kafbat kafka-ui (topics, keys, headers, consumer lag);
    - an outbox check: `select listener_id, count(*) from event_publication where completion_date is null group by 1`
      must come back empty in every database.

---

## 3. Where it ends: the target picture

```
                       browser (Next.js :3000, staff app :3001)
                                     │  /api/v1/**, /ws          /auth ──► Keycloak (renters, hosts, staff realms)
                    Kubernetes: Ingress (Compose: port 8080)
                                     │
                          ┌──────────▼──────────┐
                          │  gateway (WebFlux)  │  routes, JWT check, CORS, timeouts, circuit breakers
                          └──┬───┬───┬───┬───┬──┘
   ┌───────────┬─────────────┘   │   │   │   └──────────────┬─────────────┬──────────────┐
   ▼           ▼                 ▼   ▼   ▼                  ▼             ▼              ▼
 accounts   catalog            trips  media  community   support   host payouts   notifications
 (renters,  (listing,         (booking,                  (messaging,               (balances)    (no HTTP API)
  hosts)     favourites,       payments,                  reviews)
             vehicle catalog)  inspections,
                               claims)
   │           │  ◄── /internal HTTP (one hop) ──►  │            │             │              │
   └───────────┴──────────────── Kafka: carsharing.<module>.<aggregate> topics ───────────────┘
   each service: its own Postgres database (outbox, Envers revisions, Flyway history, ShedLock, inbox)
```

The two internal HTTP calls that remain at the end (grouping v2 found both crossing pairs to be reads):

- Catalog asks Trips which cars are taken for the searched dates (D2). It is one batched call with a "no date filter"
  fallback.
- Accounts asks Host payouts whether payouts are ready (D3). This happens only while a host onboards.

Support also asks Catalog for a car on record (`ListedCars`). That is a one-way read.

**Repository layout after step 1, filled in step by step:**

```
peer-2-peer-car-sharing/                 tag v1-modular-monolith = the old single-module layout
├── pom.xml                              parent: Boot parent, BOMs (Modulith, Spring Cloud, AWS), plugin config, <modules>
├── mvnw, CONVENTIONS.md, README.md, docs/, scripts/
├── shared-lib/
│   ├── kernel/                          com.carsharing.shared.domain: BaseEntity, BaseAggregateRoot, DomainEvent,
│   │                                    Money, DateRange, Email, PersonName, PhoneNumber, Guard, domain exceptions
│   └── platform/                        security (3 issuers), auditing and Envers, staff action recorder, outbox to
│                                        Kafka, inbound relay and inbox, ShedLock, HTTP client conventions, error handler
├── contracts/                           published language: event records only, one Maven module per producer,
│   ├── media-events/                    added the first time another deployable needs them (D8)
│   └── ...
├── monolith/                            the modular monolith, shrinking; becomes services/trips in step 11
├── gateway/
├── services/
│   └── media/ notifications/ community/ support/ payouts/ catalog/ accounts/ (trips/ at the end)
└── deploy/
    ├── compose/                         docker-compose.yml (infra), docker-compose.apps.yml (gateway + services),
    │                                    postgres/init (one database and one user per service), keycloak/realms
    └── k8s/                             Helm (D12): carsharing-common (library chart), carsharing-platform,
                                         one chart per deployable, values-local.yaml, values-prod.yaml
```

**Ports in Compose:**

| Port | What |
|---|---|
| 8080 | gateway (what the frontend already calls) |
| 8081 | monolith, later trips |
| 8082 | media |
| 8083 | notifications |
| 8084 | community |
| 8086 | support |
| 8087 | host payouts |
| 8088 | catalog |
| 8089 | accounts |

8085 is kafka-ui, as today. Infrastructure keeps its ports: Postgres 5432, Keycloak 8180, Kafka 9092, S3Mock 9090,
smtp4dev 5080. Redis is new, on 6379, from step 6.

---

## 4. The extraction recipe (steps 4 to 10 all follow it)

This is the strangler fig (Fowler) with Newman's "copy, then switch, then delete":

1. **Cut the remaining synchronous dependencies inside the monolith.** Use copies from events, or a port whose adapter
   can become an HTTP client. Run Modulith verify.
2. **Publish the contracts.** Move the module's `events` package to `contracts/<module>-events`. Do the same for every
   producer the new service listens to that has no contract module yet. The package name does not change (D8).
3. **Build `services/<name>`:**
   - an application class in `com.carsharing`, and a **copy** of the module code (the monolith keeps its copy until
     the soak is over);
   - its own `application.yml`, with `app.events.owned-modules` and `app.events.inbound.topics`;
   - its own database and Flyway history: `V1__platform.sql` plus the module's migrations, as new versions;
   - a Jib image, a Compose service and a Helm chart.
4. **Add gateway routes** for its paths, above the catch-all route to the monolith.
5. **Cut over:**
   1. Drain the monolith's outbox entries for the module's listeners.
   2. Freeze its writes for a minute.
   3. Copy its data: data only, plus the Envers revisions those rows reference.
   4. Set the new consumer group's offsets.
   5. Switch the module off in the monolith with the module switch from step 3.
   6. Switch the route to the new service.
6. **Verify** (section 2, rule 10, plus the step's own flows).
7. **Soak for about a week of normal use.** Rollback during the soak:
   1. Switch the module back on in the monolith and point the route back.
   2. Copy back the rows the service wrote since the cutover. UUID ids never collide.
   3. Replay the events from the cutover time through a temporary consumer group in the monolith.

   The copy-back script is written **before** the cutover, not when it is needed.
8. **Finish:**
   - delete the module's code from the monolith (`git rm`, code only);
   - let the monolith's Flyway ignore the migrations that are now missing;
   - rename the old schema to `retired_<module>`;
   - update `CONVENTIONS.md` and the docs, draw a new diagram iteration, tag `step-N-<name>` and merge.

**Definition of done for an extraction:**

- [ ] Modulith verify passes in the monolith and in the new service.
- [ ] Both outboxes are empty. The new consumer groups have lag 0.
- [ ] The step's smoke flows pass through the gateway on 8080.
- [ ] The service runs in Compose and in the local Kubernetes cluster, with readiness and liveness probes.
- [ ] The gateway returns 404 for `/internal/**` and 401 for a forged token.
- [ ] The rollback was rehearsed once on a throwaway copy of the database. Step 0 used a test instance on `:8081` with
      its own database for this.
- [ ] Docs written: a new section in `CONVENTIONS.md`, a short "as built" note under `docs/architecture/`, and the roadmap
      diagram's next iteration.

---

## 5. The steps

### Step 0b. Contact copies (D1): finish step 0

**Goal:** remove the last synchronous calls from future services into Accounts and Support (`RenterContacts`,
`HostContacts`, `AgentContacts`). After this, Notifications, Community, Support and Claims can each leave without
calling Accounts on every message.

**Exact changes:**

- **Three new snapshot events**, each carrying the whole contact (Fowler's event-carried state transfer):
  - `RenterContactDetailsChanged(renterId, email, firstName, lastName, tripUpdateEmails, tipsAndOfferEmails, closed)`.
  - `HostContactDetailsChanged(..., mobileNumber, tripUpdateTexts, closed)`.
  - `AgentContactDetailsChanged(agentId, name, email, active)`.

  They are published at registration and after every change of name, confirmed email, email preferences, verified
  mobile number or SMS preferences, and on close. Today none of these changes has an event (only `...Registered` and
  `...EmailChanged`), so the aggregates `RenterAccount`, `HostAccount` and `SupportAgent` each get one
  `registerEvent` in those methods.
- **Three compacted topics**, keyed by the account id: `carsharing.renters.renter-contacts`,
  `carsharing.hosts.host-contacts` and `carsharing.support.agent-contacts`, with `cleanup.policy=compact`. Kafka keeps
  the latest snapshot per account for ever. A new consumer, such as the Notifications service in step 5, builds its
  copy by reading from offset 0, and needs no database backfill. `ExternalizedEventTypes` gets per-topic settings
  (`app.event-topics.overrides.<topic>.cleanup-policy`).
- **Six local copies**, each in its own module's schema, filled by in-process listeners (the "later `occurredAt` wins"
  rule):

  | Module | Copy | Port that reads it (unchanged) |
  |---|---|---|
  | Notifications | `notifications.recipients`: renters, hosts and agents with everything `Recipient` needs | `IRecipientDirectory`, `IAgentDirectory` |
  | Messaging | `messaging.participants`: names | `IParticipantDirectory` |
  | Reviews | `reviews.reviewers`: names | `IReviewerDirectory` |
  | Claims | `claims.parties`: names | `IPartyDirectory` |
  | Support | names on its `Requester` | `IRequesterDirectory` |

- Each port gets a new adapter that reads the copy. The old adapter stays one week behind
  `app.<module>.directory=live|copy`, then is deleted.
- `RenterContacts`, `HostContacts` and `AgentContacts` are deleted from the root packages, and the five modules drop
  `renters`, `hosts` and `support` from `allowedDependencies`. Notifications stops being stateless, so `CONVENTIONS.md`
  section 13 is rewritten.

**Data migration:** a one-time "republish contact snapshots" runner in Renters, Hosts and Support, behind
`app.backfill.contact-snapshots=true`. It publishes one snapshot per existing account. That single pass fills the six
in-process copies and seeds the compacted topics. It reads only its own module's tables.

**Sync ports:** `RenterContacts`, `HostContacts` and `AgentContacts` become events. No synchronous call is left from a
future service into Accounts.

**Rollback:** set `app.<module>.directory=live`. The old adapters still exist during the soak. After that, revert the
merge. The new tables and topics are additive and harm nothing.

**Verify:**

- Modulith verify: 16 modules, 0 violations, and the five modules no longer depend on `renters` or `hosts` roots.
- Row counts: every copy has exactly as many rows as there are accounts.
- Change a host's name, phone, SMS setting and email: every copy follows within a second.
- kafka-ui shows the three compacted topics, and their config says `compact`.
- Smoke flows: a booking flow (renter emails, host texts in the log), a support reply (the agent's email) and a damage
  claim (party names). Compare the smtp4dev count with the same flow on `main` before the step.

**Size:** M–L, 3–4 days.

---

### Step 1. Tag, monorepo and `shared-lib`

**Goal:** the same application in a new build layout that can hold more deployables. Nothing changes at runtime.

**Exact changes:**

- `git tag -a v1-modular-monolith -m "Modular monolith before the move to microservices"` on `main`. It is local and
  never pushed.
- The root `pom.xml` becomes the parent `carsharing-parent` (packaging `pom`):
  - parent `spring-boot-starter-parent` 4.2.0;
  - `dependencyManagement`: `spring-modulith-bom`, AWS BOM, MapStruct, Lombok, ShedLock, Resilience4j, and later
    `spring-cloud-dependencies`;
  - `pluginManagement`: the compiler's annotation processor order (Lombok, binding, MapStruct), `spring-boot-maven-plugin`
    and `jib-maven-plugin`, as in the course;
  - `<modules>`: `shared-lib/kernel`, `shared-lib/platform` and `monolith`.
- Move the code with `git mv`, so history follows:
  - `git mv src monolith/src`, plus a new `monolith/pom.xml` (artifact `carsharing-monolith`);
  - `com.carsharing.shared.domain` goes to `shared-lib/kernel`, and the rest of `com.carsharing.shared` goes to
    `shared-lib/platform`. The package names stay. `package-info.java` (`@ApplicationModule(type = OPEN)`) moves
    with them, so Modulith still sees one `shared` module.
- `git mv docker-compose deploy/compose`. Update the paths in `README.md`, `CONVENTIONS.md` section 12, `scripts/*.sh` and
  the Keycloak theme mount.
- `.env.local` moves to `monolith/`, because `spring.config.import` resolves it from the working directory. The
  IntelliJ run configuration gets working directory `monolith/`.
- Commands: `./mvnw -pl monolith -am spring-boot:run` and `./mvnw -DskipTests package` for everything.

**Data migration:** none.

**Sync ports:** none change.

**Rollback:** `git revert -m 1 <merge>`, or check out the tag. No data is touched.

**Verify:**

- The full build passes.
- Modulith verify: 16 modules, 0 violations, the same as step 0.
- The app starts from IntelliJ and from Maven.
- `git log --follow monolith/src/main/java/com/carsharing/booking/domain/model/Booking.java` shows the full history.
- `seed-demo.sh` and the booking flow pass.
- The same 17 topics (14 plus the 3 contact topics) carry the same messages.

**Size:** M, 1–2 days.

---

### Step 2. Gateway, containers and a Kubernetes skeleton

**Goal:** put the gateway in front of the unchanged monolith, and run everything in containers in Compose and in a
local Kubernetes cluster. The frontend notices nothing.

**Exact changes:**

- **`gateway/`**, built on Spring Cloud Gateway Server WebFlux (`spring-cloud-starter-gateway-server-webflux`, D11, as
  in course section 14). Spring Cloud 2026.0 ("Paddington") is the release train built on Boot 4.2. Its RC1 came out
  on 23 October 2026, so use the GA if it is out by then. The gateway is its own deployable, so it may otherwise run on
  Boot 4.1 with Spring Cloud 2025.1, as the course does.
  - **Port 8080.** The monolith moves to 8081 (`SERVER_PORT`).
  - **Routes, in order:** `/internal/**` gets a hard 404 and is never routed. `/ws` goes to the monolith (WebSocket).
    `/api/v1/**` goes to the monolith (the catch-all). Later steps add more specific routes above the catch-all.
    Targets come from environment variables, such as `MONOLITH_URL` (default `http://monolith:8081`). One deployable
    can therefore run in IntelliJ while the rest runs in Docker (`http://host.docker.internal:8081`).
  - **JWT only.** The gateway is an OAuth2 resource server with the same three-issuer allow-list as the monolith. It
    gets the signing keys from `KEYCLOAK_INTERNAL_URL`, and the issuer stays the public `http://localhost:3000/auth/...`.
    It turns away a bad or expired token with 401 and lets requests without a token through. Role rules stay in each
    service's `SecurityConfig` (defence in depth). The `Authorization` header is passed on unchanged.
  - **CORS moves to the gateway** (`CORS_ALLOWED_ORIGINS`). The services stop answering CORS.
  - Timeouts: connect 1 s and response 30 s. Retries for `GET` only. A Resilience4j circuit breaker per route, whose
    fallback is a 503 in the shape of the existing `ErrorResponse`.
  - The services set `server.forward-headers-strategy=framework`, so redirects and Swagger see the public host.
- **Images:** Jib for `gateway` and `monolith` (`carsharing/gateway`, `carsharing/monolith`). No Dockerfiles, as in the
  course.
- **Compose:**
  - `deploy/compose/docker-compose.yml` keeps the infrastructure.
  - The new `docker-compose.apps.yml` adds the gateway and the monolith, with `DB_HOST=postgres`,
    `KAFKA_BOOTSTRAP_SERVERS=kafka:19092` and `KEYCLOAK_INTERNAL_URL=http://keycloak:8080/auth`.
  - S3Mock is reached as `s3mock:9090` by the API but as `localhost:9090` by the browser: `app.media` already separates
    the endpoint from the public endpoint.
- **Kubernetes skeleton** (`deploy/k8s`, Helm, D12, modelled on course sections 16 and 17):
  - `carsharing-common`: a library chart with Deployment, Service, ConfigMap, probes and resources.
  - `carsharing-platform`: Postgres, Kafka, Keycloak and an S3 stand-in, for a local cluster.
  - Charts `gateway` and `monolith`, and environment values `values-local.yaml`.
  - An Ingress sends `/api` and `/ws` to the gateway and `/auth` to Keycloak.
  - Probes come from actuator (`management.endpoint.health.probes.enabled=true`).
  - The monolith keeps `replicas: 1` and `strategy: Recreate`. ShedLock, D5 and the in-memory throttles come later.
- **Observability, minimal** (D16): OpenTelemetry tracing in the gateway and the monolith. Traces and logs go to
  `grafana/otel-lgtm` in Compose, as in the course. One trace id runs from the gateway into the monolith.

**Data migration:** none. The monolith container uses the same database.

**Sync ports:** none change.

**Rollback:** the monolith goes back to port 8080 (`SERVER_PORT=8080`) and the gateway is stopped. The change is purely
additive.

**Verify:**

- Every flow through `:8080`: log in as renter, host and staff; `seed-demo.sh`; search; the booking flow; chat over
  `/ws` through the gateway; the webhook endpoints; the staff console on 3001.
- A forged or expired token gets 401 at the gateway, and `/internal/x` gets 404.
- `actuator/gateway/routes` lists the routes.
- `docker compose up` works from empty volumes.
- `helm install` works in `kind` or Docker Desktop Kubernetes, and `curl` through the Ingress succeeds.

**Size:** L, 3–5 days. Kubernetes is most of it.

---

### Step 3. Messaging plumbing and the platform pieces

**Goal:** build everything a second deployable needs into `shared-lib/platform`, and switch it on in the monolith
without changing behaviour. Step 4 is then only about Media.

**Exact changes:**

1. **Inbound relay with an inbox (D9).** `shared.infrastructure.messaging.inbound`:
   - A Spring Kafka listener for the topics in `app.events.inbound.topics`. The consumer group is
     `carsharing-<deployable>`, with manual acknowledgement.
   - For each record, it finds the event class from the `event-type` header, using a registry of the event records on
     the classpath, by simple name. That is the same scan as `ExternalizedEventTypes`.
   - Then, in **one database transaction**, it inserts `event-id` into `messaging_inbox` (primary key; a conflict means
     a duplicate, which is skipped) and calls `ApplicationEventPublisher.publishEvent(event)`. The event publication
     registry stores one entry per in-process listener in that same transaction.
   - After the commit, it acknowledges the offset.
   - The in-process listeners stay exactly as they are, with the registry's retries.
   - An unknown `event-type` is logged and skipped (tolerant reader).
   - A record that cannot be read goes to `<topic>.dlt` after three tries (`DefaultErrorHandler` and
     `DeadLetterPublishingRecoverer`).
   - It is off by default (`app.events.inbound.enabled=false`).
2. **Owned modules.** The deployable declares `app.events.owned-modules`. The Kafka externalizer then sends only events
   of those modules, through a selection filter on Spring Modulith's `EventExternalizationConfiguration`, and
   `ExternalizedEventTypes` creates only their topics. Without this, an event that the relay republishes in-process
   would be sent to Kafka a second time (an echo). In the monolith, all 15 modules are owned today.
3. **ShedLock.** Add `shedlock-spring` and `shedlock-provider-jdbc-template` (7.x supports Spring Boot 4) and a
   `public.shedlock` table. `@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")` goes in `SchedulingConfig`, and
   `@SchedulerLock(name = "<job>")` goes on all 15 jobs:
   - booking: 3;
   - payments: 4;
   - balances: 3;
   - claims: 1;
   - reviews: 1;
   - support: 1;
   - shared: `ExternalizationResendJob`.

   Each `lockAtMostFor` is set well above the job's usual run time (ShedLock README).
4. **Module switch (strangler toggle).** `app.modules.<module>.enabled=false` keeps a module's controllers, listeners
   and jobs out of the context, through a component-scan exclude filter by package in `shared-lib/platform`. Its tables
   stay. A bean in another module that still needs it fails at startup, which is the right outcome, because that port
   should have become HTTP first.
5. **Platform migration template** for new services, documented in `shared-lib/platform/README.md`. `V1__platform.sql`
   creates `event_publication`, `audit.revisions`, `shedlock` and `messaging_inbox`.
6. **HTTP client conventions** (first used in step 7):
   - one `@HttpExchange` interface per remote port adapter, imported with `@ImportHttpServices(group = "<target>")`;
   - base URL and timeouts from `spring.http.serviceclient.<group>.base-url`, `.connect-timeout` and `.read-timeout`
     (Spring Boot 4.2 HTTP service clients);
   - Resilience4j (`resilience4j-spring-boot4`) circuit breaker and retry, for reads only;
   - a client-credentials token through Spring Security's `OAuth2ClientHttpRequestInterceptor` (D13).
7. **The staff action recorder gets a port** (D10): a local JPA sink in the monolith, and a Kafka sink
   (`carsharing.audit.staff-actions`) in services.

**Data migration:** two new tables in the monolith (`public.shedlock`, `public.messaging_inbox`), in the `shared`
migration folder.

**Sync ports:** none change.

**Rollback:** each piece is behind a property and defaults to today's behaviour. Otherwise, revert.

**Verify:**

- Modulith verify: 16 modules, 0 violations.
- A booking flow produces byte-identical Kafka messages (topic, key, headers, body) before and after the step.
- `shedlock` has a row for every job after its first run.
- With `app.modules.vehiclecatalog.enabled=false` on a throwaway instance, `/api/v1/vehicle-catalog` gives 404 and the
  rest works. Vehicle catalog is a harmless module to test with.

**Size:** M, 2–3 days.

---

### Step 4. Media service: the first extraction

**Goal:** prove the whole chain on the easiest context:

- its own database and Flyway history;
- outbox to Kafka;
- the relay;
- the six listeners in the monolith, which do not change.

Media depends on nothing (grouping v2), so it is the one service with no dependency back to the monolith.

**Exact changes:**

- `git mv monolith/.../media/events contracts/media-events/...` (`ImageProcessed`, `ImageRejected`). The monolith and
  the service both depend on it.
- `services/media/`, with `MediaServiceApplication` in `com.carsharing`:
  - a copy of `com.carsharing.media` (api, application, domain, infrastructure);
  - Thumbnailator, TwelveMonkeys, `webp-imageio` and the S3 SDK;
  - `app.media.*`;
  - `app.events.owned-modules: [media]`;
  - the `StaffActionRecorder` Kafka sink for `/api/v1/admin/media/reprocessing`.
- **Database** `carsharing_media`, with user `carsharing_media`, created by `deploy/compose/postgres/init`. Flyway, with
  its own history:
  - `V1__platform.sql`;
  - `V2__media_images.sql`, which is the old `V8` SQL, unedited;
  - `V3__media_history_tables_in_own_schema.sql`, which is the old `V14`.
- **Gateway:** `/api/v1/media/**` and `/api/v1/admin/media/**` go to `media:8082`, above the catch-all.
- **Compose and Helm:** a `media` service. In Kubernetes it gets CPU requests and limits sized for image decoding,
  `replicas: 2` and an HPA on CPU, the first real use of a separate service.
- **Monolith:**
  - relay on for `carsharing.media.images` (group `carsharing-monolith`);
  - `owned-modules` without `media`;
  - `app.modules.media.enabled=false` at cutover.

  Hosts, Listing, Inspections, Claims, Messaging and Support keep their `MediaEventsListener`s exactly as they are.
  They now get the events from the relay.

**Data migration (cutover):**

1. Wait until `event_publication` in the monolith has no incomplete entry whose `listener_id` starts with
   `com.carsharing.media.`. No image is half-processed.
2. Point the gateway's media routes at a 503 "maintenance" filter. A minute is enough locally.
3. Start the service on an empty database: Flyway creates V1 to V3.
4. Run `pg_dump --data-only --schema=media carsharing | psql carsharing_media` (`images`, `images_aud`).
5. Copy the `audit.revisions` rows that `media.images_aud` references, with the same ids, then
   `setval(...)` above the highest id.
6. Switch the route to `media:8082`. Set `app.modules.media.enabled=false` in the monolith and restart it.
7. Run `REVOKE INSERT, UPDATE ON ALL TABLES IN SCHEMA media FROM carsharing_app` in the monolith. The old tables are
   kept, read-only.

The monolith's consumer group starts at `latest`. It could safely start at `earliest`, because the six listeners are
idempotent (upsert by `imageId`, ignore a lower `specVersion`), but that would only repeat work.

The images in S3 do not move: it is the same bucket and the same keys, and the service gets the bucket's credentials.

**Sync ports:** none. Media has none. Its two events now cross the process boundary on Kafka.

**Rollback (during the soak):**

1. Point the route back and set `app.modules.media.enabled=true`.
2. Copy the `images` rows the service created or changed after the cutover, and their `_aud` rows, back to the monolith.
3. Restore the grants.
4. Turn the monolith's relay off for this topic.

**Finish (after the soak):**

- `git rm` the media module from the monolith, and drop its libraries and `app.media.*` from the monolith.
- Monolith Flyway: `spring.flyway.ignore-migration-patterns: "*:missing"`, because V8 and V14 are no longer on its
  classpath.
- A monolith migration runs `ALTER SCHEMA media RENAME TO retired_media`.

**Verify:**

- Modulith verify in both deployables. The service shows `media` plus `shared`. The monolith still shows `media`,
  holding only its contract `events` package; confirm this early (risk R15).
- `seed-demo.sh` through the gateway: a host photo and six cars' photos.
- Every listener that follows Media gets its event, so check each place an image appears:
  - the host avatar on the car page (Hosts and Listing copies);
  - a photo in chat (Messaging);
  - the 8 check-in photos (Inspections);
  - claim photos (Claims);
  - a support attachment (Support);
  - staff reprocessing, which must also appear in the audit log.
- kafka-ui: `carsharing.media.images` is produced by client id `carsharing-media`, and `carsharing-monolith` has lag 0.
- Both outboxes are empty.
- Stop Kafka for two minutes: uploads still work, and photos appear after Kafka is back.

**Size:** L, 4–6 days. The first extraction carries most of the learning.

---

### Step 5. Notifications service

**Goal:** the second extraction, a pure consumer. It follows 53 event types on 14 topics, owns its recipient copies
from 0b, and has no HTTP API.

**Exact changes:**

- **Contract modules** for every producer it follows: `renters-events`, `hosts-events`, `listing-events`,
  `booking-events`, `payments-events`, `claims-events`, `reviews-events` and `support-events` (`git mv` of the
  `events` packages, names unchanged).
- `services/notifications/`:
  - the module, with its email and SMS providers and templates, and `app.notifications.*`;
  - Twilio and SendGrid secrets (in Kubernetes, a Secret of its own);
  - database `carsharing_notifications`, holding `recipients` and the platform tables.
- **Relay topics:**

  | Group | Topics |
  |---|---|
  | Renters and hosts | renter-accounts, host-accounts, both email-change-requests topics, renter-contacts, host-contacts |
  | Support | agent-contacts, cases |
  | Listing and booking | listings, bookings |
  | Payments | claim-charges, security-deposits |
  | Claims and reviews | damage-claims, trip-reviews |

  The inbox now gives Notifications the deduplication it never had: today a redelivered publication sends its email
  twice (`CONVENTIONS.md` section 13).
- **No gateway route.** Notifications has no controllers.
- **Monolith:** `app.modules.notifications.enabled=false` at cutover.

**Data migration (cutover):** this is the step where replaying old events would do harm: old emails would go out again.

1. Start the service with its consumers **stopped** (`app.events.inbound.auto-startup=false`).
2. Fill its contact copies by reading the three compacted contact topics from offset 0, in a separate group
   (`carsharing-notifications-contacts`). Check the counts against the accounts. No database copy is needed: that is
   the payoff of compaction in 0b.
3. In a quiet moment, wait until the monolith has no incomplete entry for `com.carsharing.notifications.*` listeners.
   Then restart it with `app.modules.notifications.enabled=false`, and note the time **T**.
4. Run `kafka-consumer-groups.sh --group carsharing-notifications --reset-offsets --to-datetime T --all-topics --execute`.
5. Start the consumers.

The window: an event committed just before T but sent to Kafka after T (the outbox lag is milliseconds, or up to a
minute after a resend) can cause one duplicate email. That is accepted and written down.

**Sync ports:** none are left after 0b.

**Rollback:** stop the service's consumers, note T2, and switch the module back on in the monolith. Nothing needs a
replay, because everything up to T2 was sent by the service.

**Finish:** `git rm` in the monolith. There is no schema to retire: Notifications had none in the monolith before 0b.
Its 0b copy schema is renamed `retired_notifications`.

**Verify:**

- **Before the cutover,** run the smoke flows against the monolith and record the smtp4dev count and the SMS log lines
  per template, as the baseline. **After the cutover,** repeat the same flows: the counts must match. The flows cover:
  - register as a renter and as a host;
  - a booking requested, confirmed, declined and expired;
  - a trip started and completed, an early return, and the reminders (run `TripReminderJob`);
  - a cancellation;
  - license verified and host activated;
  - the email change link (the token topic) and password changed;
  - support opened, replied and solved;
  - a claim filed and decided, and the claim charge reminders.
- Lag 0 on all 14 topics.
- `messaging_inbox` counts duplicates: replay one record on purpose and check that no second email goes out.
- In production, the Kafka ACL lets only this service read the email-change topics (step 12).

**Size:** L, 3–5 days. The work is in the number of flows to check, not in the code.

---

### Step 6. Community service (Messaging, Reviews)

**Goal:** the first service with two modules, a WebSocket and a job.

**Before the move, inside the monolith:**

- **D4 for Reviews.** Reviews keeps `reviews.trips`, filled from `BookingConfirmed`, `BookingCancelled` and
  `BookingCompleted`: renter, host, listing and dates. It is backfilled once by an in-process runner that pages
  through `booking.Trips` while both still share a process. `ITripDirectory` then reads the copy, and Reviews drops
  `booking` from its allowed dependencies. The check "a host asking for a renter's reviews hosts that renter" uses the
  copy.
- **D5, part one.** The extraction runs with `replicas: 1` and `strategy: Recreate`, the same as the monolith today.
  Presence, realtime tickets and Spring's in-memory STOMP broker (`enableSimpleBroker`) all live in one JVM. Part two,
  scaling to two replicas, is described below and is optional.

**Exact changes:**

- **Contracts:** `messaging-events` (no reader outside yet; added for completeness) and `reviews-events` (already
  there from step 5).
- `services/community/`, with modules `messaging` and `reviews` plus `shared`. It has one database,
  `carsharing_community`, with two schemas (`messaging`, `reviews`): each module keeps its own schema inside the service.
- **Relay topics:** bookings, media images, host-accounts (`HostPublicProfileChanged`), and renter-contacts and
  host-contacts (names).
- **Gateway:** `/api/v1/conversations/**`, `/api/v1/messaging/**`, `/api/v1/car-reviews/**`,
  `/api/v1/renter-reviews/**`, `/api/v1/trip-reviews/**`, `/api/v1/admin/trip-reviews/**` and **`/ws`** (WebSocket
  through the gateway) go to `community:8084`.
- `ReviewPeriodJob` runs under ShedLock.
- **Monolith:** `app.modules.messaging.enabled=false` and `app.modules.reviews.enabled=false`.

**D5, part two (optional, before `replicas: 2`):**

- Presence and single-use tickets move to Redis (tickets with a TTL and `GETDEL`).
- Pushes fan out across instances, through Redis pub/sub or a STOMP broker relay, so a message reaches a user
  connected to the other pod. The recommendation is in D5.

**Data migration:** the same as step 4, for both schemas. Drain, freeze, copy data only with the referenced
revisions, switch.

**Sync ports:** Reviews to `booking.Trips` becomes a copy (D4). Names come from copies (0b). No synchronous call is
left.

**Rollback:** the recipe. The copy-back covers conversations, messages and reviews written after the cutover. Booking
news the monolith missed is replayed from the bookings topic since T, through a temporary consumer group.

**Verify:**

- Chat between a renter and a host while a booking moves (system messages in the thread), with live push over `/ws`
  through the gateway, a photo in a message, and presence.
- The full review flow, including double-blind publication by the job.
- Notifications still sends the review emails (they come from Community's events now).
- Restart the Community pod mid-chat: the client reconnects with a new ticket.

**Size:** L, 4–5 days. Add 2–3 days for D5 part two.

---

### Step 7. Support service

**Goal:** the first internal HTTP call with a fallback, and a staff-only service.

**Before the move, inside the monolith:**

- **D4 for Support.** Support keeps its own trip copy from booking events, and `ITripDirectory` reads it. It already
  has `support.domain.model.Trip` and `CaseTrip`; check at the start whether they cover what the directory returns,
  and extend them if not. Backfill it as in step 6.
- **`ListedCars` becomes HTTP-ready.** Listing gets an internal endpoint, `GET /internal/v1/listed-cars/{listingId}`,
  that answers through the `ListedCars` open host service. Support's `ICarDirectory` gets an `@HttpExchange` adapter,
  `ListedCarsClient`.

**Exact changes:**

- `services/support/`, with database `carsharing_support`.
- **Relay topics:**

  | Group | Topics |
  |---|---|
  | Payments | trip-payments (refund failed, disputed), claim-charges (`ClaimChargePaid` and the collection events) |
  | Balances and claims | payouts (`PayoutFailed`), damage-claims |
  | Accounts | renter-accounts, host-accounts (standing) |
  | Other | media images, bookings (D4) |

- **`ICarDirectory` over HTTP**, to `MONOLITH_URL/internal/v1/listed-cars/...`:
  - timeout 500 ms, a circuit breaker and one retry;
  - fallback: the case view shows "car details unavailable right now" instead of failing.
  - Service-to-service authentication follows D13.
- **The staff audit log moves to Support** (D10):
  - every deployable publishes `StaffActionRecorded` on `carsharing.audit.staff-actions`, and Support consumes it into
    its own append-only `staff_actions` table (triggers refuse UPDATE, DELETE and TRUNCATE, as today);
  - `GET /api/v1/admin/audit-log` is routed to Support;
  - the monolith switches its recorder from the local sink to the Kafka sink.
- **Gateway:** `/api/v1/support/**`, `/api/v1/admin/support/**` and `/api/v1/admin/audit-log` go to `support:8086`.
- `CaseHousekeepingJob` runs under ShedLock.
- **Monolith:** `app.modules.support.enabled=false`.

**Data migration:** the recipe, for the `support` schema, plus `audit.staff_actions` with its triggers. It is
append-only, so it is copied with its ids.

**Sync ports:**

- `booking.Trips` becomes a copy (D4).
- `ListedCars` becomes HTTP, to the monolith now and to Catalog in step 9. Only the base URL changes then.
- `AgentContacts` is already events (0b).

**Rollback:** the recipe. The staff log copy-back is append-only and only adds rows.

**Verify:**

- A renter opens a case, an agent replies, a supervisor reads the audit log, and the agent's email goes out.
- A case about a car shows the car.
- **Stop the monolith:** the same case view still opens, with "car details unavailable". The circuit breaker shows
  OPEN in `actuator/circuitbreakers`.
- Internal cases open from a failed refund and from `PayoutFailed`.
- Terminating an account marks the requester's cases.

**Size:** L, 3–5 days.

---

### Step 8. Host payouts service (Balances): only with a named driver

**Goal:** isolate the ledger and its batch jobs. Grouping v2 showed that security is not a reason: Payments and
Balances read the same Stripe key. Audit or ledger isolation is the reason. See D17: by default this step is
**skipped**, and Balances stays with Trips.

**If it is done:**

- `services/payouts/`, with database `carsharing_payouts`.
- **Relay topics:** bookings, trip-payments, claim-charges, security-deposits, and host-accounts (`PayoutHost`).
- **Webhook** `/api/v1/webhooks/payout-accounts`: routed without a token. The signature check stays in the service.
- `PayoutJob`, `EarningReleaseJob` and `ReconciliationJob` run under ShedLock.
- **D3:** an internal endpoint, `GET /internal/v1/payout-readiness/{hostId}`.
  - Hosts' adapter for `PayoutReadiness` becomes an `@HttpExchange` client that fails closed: if Payouts cannot be
    reached, onboarding answers 503 "try again". It never assumes the payouts are ready.
  - This is a call from the monolith to a service, a dependency in the direction Dehghani recommends.

**Verify:** for every host, the ledger sum, available balance and pending balance are identical before and after the
copy, and a reconciliation run passes on both sides. The Stripe test webhook reaches the service.

**Size:** M, 2–3 days.

---

### Step 9. Catalog service (Listing, Favourites, Vehicle catalog)

**Goal:** split the read-heavy search from the core. This is the one hot-path call that crosses a service line (D2).

**Before the move, inside the monolith:**

- **D2.** `ListingAvailability`, which Listing calls on every search with dates, gets an HTTP-ready shape: **one
  batched query**, "which of these listing ids are taken in this date range", instead of one per car.
- Booking serves it at `POST /internal/v1/car-availability`.
- If the call times out (300 ms) or the breaker is open, the search runs without the date filter and answers
  `datesChecked: false`. The frontend can then say "availability is confirmed when you book". Booking still enforces
  availability when the booking is placed, so nothing wrong can be booked.

**Exact changes:**

- `services/catalog/` (`listing`, `favourites`, `vehiclecatalog`), with database `carsharing_catalog` (schemas
  `listing` and `favourites`). Vehicle catalog has no tables.
- **Relay topics:** host-accounts, media images.
- **Monolith (Trips):** relay on for `carsharing.listing.listings`. Booking's `CarCalendar` and its other listing
  copies keep their listeners.
- **Support's `ListedCars` client:** only `spring.http.serviceclient.catalog.base-url` changes. This shows that a
  one-hop port moves without code changes.
- **Gateway:** `/api/v1/listings/**`, `/api/v1/admin/listings/**`, `/api/v1/favourites/**` and
  `/api/v1/vehicle-catalog/**` go to `catalog:8088`.
- `replicas: 2` and an HPA. Catalog has no jobs, but `ExternalizationResendJob` runs under ShedLock anyway.

**Data migration:** the recipe, for `listing` and `favourites`.

**Sync ports:**

- `ListingAvailability` becomes HTTP, batched, with a fallback.
- `ListedCars` stays in-process for Favourites, and becomes HTTP for Support, now to Catalog.

**Rollback:** the recipe. Listing writes after the cutover (new cars, price changes) are copied back, and Booking's
copies are already up to date from the topic.

**Verify:**

- Search with and without dates: the results are the same as before the step for the seed data.
- Measure p95 search latency before and after (thesis).
- **Stop Trips:** a search with dates still answers, with `datesChecked: false`.
- List a car, change its price and pause it: Booking's calendar follows (relay, lag 0), and a booking at the new price
  works.
- Favourite a car.
- The listing wizard's vehicle catalog lookups work.

**Size:** L, 4–5 days.

---

### Step 10. Accounts service (Renters, Hosts)

**Goal:** move the most upstream context. By now every reader of its events reads them from Kafka, so this step is
mostly moving the producer.

**Exact changes:**

- `services/accounts/` (`renters`, `hosts`), with database `carsharing_accounts`. Check for the old `accounts` schema
  from `V2`: retire it if it is empty, and carry it over if it is not.
- **`ILoginAccounts`, `KeycloakLoginAccounts` and `ICurrentPasswordCheck` move out of `shared-lib/platform`** into the
  accounts service. Only Renters and Hosts use them. This makes the shared library smaller, which is what the project
  rules want.
- **The wrong-password throttle** (5 tries in 15 minutes, in memory) moves to Redis before `replicas: 2`. Until then,
  the service runs one replica.
- **`PayoutReadiness`** stays an HTTP client: to Payouts after step 8, or to the Trips monolith if step 8 was skipped.
  Only the base URL differs.
- **Webhooks and dev endpoints:** `/api/v1/webhooks/license-checks` and `/api/v1/dev/fake-license-checks` (dev
  profile only) are routed.
- **Gateway:** `/api/v1/renters/**`, `/api/v1/hosts/**`, `/api/v1/admin/renters/**` and `/api/v1/admin/hosts/**` go to
  `accounts:8089`.
- **Relay topics:** media images (Hosts' uploaded images).
- The service owns the account topics, including the compacted contact topics.

**Data migration:** the recipe, for `renters` and `hosts`.

**Sync ports:** `PayoutReadiness` becomes HTTP (D3). Nothing else is left: since 0b nobody asks Accounts.

**Verify:**

- Sign up and log in for both realms. The first `PUT /renters/me` and `PUT /hosts/me` work.
- Change name, email (link), password and phone (fixed code `000000`).
- The automatic license check through the fake page.
- Host onboarding to ACTIVE, with the payout-readiness call.
- Every copy elsewhere follows: Booking's `Renter`, Listing's `Host`, `PayoutHost`, and the Notifications recipients.
- Suspend and terminate as a supervisor: open trips end (section 25), and the support cases are marked.

**Size:** L, 3–5 days.

---

### Step 11. The monolith becomes the Trips service

**Goal:** name what is left. It is Booking, Payments, Trip inspections and Damage claims (plus Balances if step 8 was
skipped), the core that grouping v2 keeps together because all three pairs inside it call each other on write paths.

**Exact changes:**

- `git mv monolith services/trips`, `TripsApplication`, image `carsharing/trips`. The database `carsharing` stays where
  it is and becomes the Trips database. The `retired_*` schemas stay archived in it.
- `owned-modules: [booking, payments, inspections, claims]`.
- **Gateway:** the catch-all `/api/v1/** → monolith` is replaced by explicit Trips routes:
  - bookings, car calendars, host calendars, host performance, trip inspections, car damages, payments, claims;
  - their `/admin/...` paths, and `/api/v1/webhooks/payments`.

  An unknown path is now a 404 at the gateway.
- The internal endpoint `car-availability` stays in Trips.
- **Not in this plan:** Payments leaving Trips. Grouping v2 says this needs a payments team, a PCI scope or a second
  provider, and then an orchestrated saga with Booking as orchestrator.

**Verify:**

- Modulith verify: 4 or 5 modules plus `shared`.
- The full smoke suite through the gateway, with every service up.
- `docker compose up` and `helm install` from scratch, then `seed-demo.sh` end to end.

**Size:** M, 1–2 days.

---

### Step 12. Production hardening in Kubernetes

**Goal:** turn the local Kubernetes setup into something that could run in production.

**Exact changes:**

- **Kafka:** Strimzi (KRaft), 3 brokers, replication factor 3, `min.insync.replicas` 2, TLS and SCRAM.
  - ACLs per service: each producer writes only its own topics, and only Notifications reads the email-change topics.
  - Topics become `KafkaTopic` resources, and the services stop creating topics in production.
  - Retention: at least 14 days, so it covers a soak and a replay. The contact topics are compacted.
- **Postgres:** CloudNativePG (D15). One cluster with a database and a user per service, then separate clusters for
  Trips and Payouts when load or audit asks for it. Backups and a restore drill per database.
- **Secrets:** Stripe, Twilio, SendGrid, the Keycloak admin clients and the database users, one Secret per service.
  Sealed Secrets or External Secrets later.
- **Scaling and safety:**
  - HPA for gateway, media and catalog;
  - PodDisruptionBudgets and resource requests and limits everywhere;
  - NetworkPolicies: only the Ingress reaches the gateway, and `/internal` is reachable only from the services that
    call it.
- **Observability** (D16): OpenTelemetry through gateway, services and Kafka (Spring Kafka observation), with Grafana
  dashboards for:
  - consumer lag;
  - the outbox backlog (the incomplete `event_publication` count as a gauge);
  - HTTP p95 per route;
  - circuit-breaker states.
- **Keycloak** in the cluster (operator or chart), under the same domain at `/auth`.

**Size:** XL, 1–2 weeks.

---

## 6. Synchronous calls: what each one becomes, and when

| Port (caller → owner) | Today | After | Step |
|---|---|---|---|
| `RenterContacts`, `HostContacts` (Notifications, Messaging, Reviews, Claims, Support → Accounts) | in-process | local copies from the compacted contact topics | 0b |
| `AgentContacts` (Notifications → Support) | in-process | copy from `agent-contacts` | 0b |
| `booking.Trips` (Reviews → Booking) | in-process | Reviews' trip copy (D4) | 6 |
| `booking.Trips` (Support → Booking) | in-process | Support's trip copy (D4) | 7 |
| `listing.ListedCars` (Support → Listing) | in-process | HTTP to the monolith, then to Catalog, with a fallback | 7, 9 |
| `listing.ListingAvailability` (Listing → Booking) | in-process | batched HTTP to Trips, with the "no date filter" fallback (D2) | 9 |
| `hosts.PayoutReadiness` (Hosts → Balances) | in-process | HTTP, fails closed (D3) | 8 or 10 |
| `booking.Trips` (Claims → Booking) | in-process | stays in-process (both in Trips) | – |
| `listing.ListedCars` (Favourites → Listing) | in-process | stays in-process (both in Catalog) | – |
| `PaymentAuthorizations`, `TripDeposits`, `TripQuotes`, `TripInspections`, `TripDamages`, `ClaimPayments` | in-process | stay in-process (Trips) | – |

At the end there are three internal HTTP endpoints:

- `car-availability` on Trips;
- `listed-cars` on Catalog;
- `payout-readiness` on Payouts, or on Trips if Balances stays there.

All three are reads, one hop each, under `/internal/v1`, and never routed by the gateway.

---

## 7. Open decisions, each with a recommendation

D1 to D6 come from grouping v1 and v2. D7 to D17 are new in this plan. Each is marked **Recommended**, and Marko
approves or changes it.

| # | Decision | Recommended | Why | The alternative |
|---|---|---|---|---|
| D1 | Contact lookups | Snapshot events on **compacted** contact topics. Six local copies (step 0b) | A new consumer rebuilds its copy from offset 0, with no backfill. It removes every call into Accounts | Per-field events (`...NameChanged`, ...) on the account topics. These need more event types, and a copy cannot be rebuilt once retention has passed |
| D2 | Search with dates | One batched HTTP call to Trips. A 300 ms timeout, then search without dates with `datesChecked: false` | Booking enforces availability at booking time anyway. A copy of Booking's dates in Catalog would couple the two both ways (grouping v1) | Move Listing into Trips, which makes a bigger core |
| D3 | Payout readiness | One HTTP call, onboarding only, **fails closed** | Off the hot path. A copy would make a two-way pair | – |
| D4 | Trip copies for Reviews and Support | Own copies from booking events, with a one-time in-process backfill before the split | Takes the last calls into Trips out of Community and Support | Keep HTTP calls to Trips: a dependency back to the core on every case view |
| D5 | Messaging presence and pushes | Extract with 1 replica and `Recreate`. Before 2 replicas: presence and tickets in Redis, pushes fanned out over Redis pub/sub | Redis is one small container, and it also serves the password throttle (step 10). Pub/sub is enough for "deliver to whoever holds the session" | STOMP broker relay to RabbitMQ (a second broker), or sticky sessions at the Ingress (still loses pushes across pods) |
| D6 | Broker and contracts | **Decided:** Kafka, add-only JSON, `event-type` and `event-id` headers (`kafka-step0-v1`) | – | – |
| D7 | Database per service | **A separate database per service, on one Postgres server**, each with its own user | Each service needs its own `event_publication`, `audit.revisions`, Flyway history, `shedlock` and inbox. In one shared database those collide (same table names, one revision sequence). Separate databases and users also make a cross-service join impossible, not just forbidden | Schemas per service in one database: cheaper, but the five technical tables need per-service names, and a stray join still compiles and runs |
| D8 | Event contracts in code | **One contract module per producer** (`contracts/<module>-events`): records only, same package, `@Externalized` kept on the record | The consuming listeners do not change at all. In a monorepo the compiler shows a removed field at once. The add-only rule still lets each service deploy alone | Each consumer keeps its own copy of the records (pure tolerant reader). This needs no shared code, but Notifications alone needs 53 copies, which drift |
| D9 | How a service consumes Kafka | **One inbound relay per deployable**: inbox by `event-id`, then republished in-process in the same transaction | The existing `@ApplicationModuleListener`s and the registry's retries keep working unchanged, which fits "events stay in-process inside a service". It is the outbox's mirror image (transactional inbox) | A `@KafkaListener` in every consuming module: more code per module, each with its own dedup and retry |
| D10 | Staff audit log across services | Each deployable publishes `StaffActionRecorded` to `carsharing.audit.staff-actions`, and **Support owns the log** from step 7 (the monolith consumes it until then) | One log for supervisors, whichever service the action hit. Support is the staff context | A table per service and a search that asks every service (a fan-out, which breaks the one-hop rule) |
| D11 | Gateway flavour | **Spring Cloud Gateway Server WebFlux** | The course uses it. WebSocket routing is mature there. A thin gateway does not care that the services use MVC | Gateway Server WebMVC: the same stack as the services, but its WebSocket support only arrives in Spring Cloud 2026.0 |
| D12 | Kubernetes packaging | **Helm**: a library chart (`carsharing-common`), a platform chart, one chart per deployable, values per environment | The same structure as course sections 16 and 17, so Marko already knows it. Values files fit dev and prod | Kustomize, base plus overlays: no templating, but every service repeats its Deployment |
| D13 | Authentication for `/internal` calls | OAuth2 **client credentials** from a fourth realm, `services` (one confidential client per caller, audience `carsharing-internal`), plus NetworkPolicies in Kubernetes | Machine identities stay out of the user realms. `/internal/**` trusts only that issuer | No token, network policies only: simpler, but anything inside the cluster can call it |
| D14 | Configuration | **No Config Server.** Environment variables (`.env` in Compose), ConfigMaps and Secrets in Kubernetes | The same "no Eureka" spirit: Kubernetes already provides it, and it is one service fewer | Spring Cloud Config, as in the course: refresh without a restart, but one more service to run |
| D15 | Kafka and Postgres in Kubernetes | Operators: **Strimzi** for Kafka, **CloudNativePG** for Postgres. Plain charts for a local cluster | Brokers, users, topics, ACLs and backups as resources. The usual production choice for self-hosting | A managed Kafka and Postgres from a cloud provider, once one is chosen |
| D16 | Observability | **OpenTelemetry to Grafana LGTM**, minimal from step 2, full in step 12 | The same stack as the course. A trace that crosses gateway, service and Kafka is the best thesis evidence | Logs only: cheaper, but blind across services |
| D17 | Host payouts (step 8) | **Skip unless there is a named driver** (audit or ledger isolation). For the thesis, describe it as a possible seam | Grouping v2: same Stripe key, so no security gain. One more service for one developer | Do it as a demonstration, framed honestly in the thesis |

---

## 8. Risks

| # | Risk | Where it bites | Mitigation |
|---|---|---|---|
| R1 | **Distributed monolith by lockstep releases.** Contract modules tempt you to "just change both sides" | every step | The add-only rule (D6), checked at review time. A change that needs two deployables released together is refused. Rule 5 in section 2 |
| R2 | **Echo of relayed events** back to Kafka | step 4 onwards | `owned-modules` (step 3). Check that `carsharing.media.images` has exactly one producer client id |
| R3 | **Duplicate or lost emails** at the Notifications cutover | step 5 | Reset the offsets to T, use the inbox, compare against the baseline counts, and write the accepted duplicate window down |
| R4 | **Order across topics is not guaranteed** (the outbox sends in parallel, resends reorder) | every consumer | Already the rule: idempotent by `event-id`, forward-only states, later `occurredAt` wins (`kafka-step0-v1` section 5) |
| R5 | **Kafka retention shorter than a soak or a replay** | rollbacks | At least 14 days of retention. Compacted contact topics. Copy-back scripts ready before each cutover |
| R6 | **Flyway history mismatch** in the monolith after a module leaves | steps 4 to 10 | `ignore-migration-patterns: "*:missing"`. New services start their own history (V1 platform plus copied SQL, never edited) |
| R7 | **Envers revisions split** across databases | every data copy | Copy the referenced `audit.revisions` rows with their ids, then `setval`. From then on each database numbers its own revisions |
| R8 | **In-memory state with two replicas**: Messaging presence, tickets and STOMP broker; the password throttle; the staff `VIEW` dedupe; the fake providers | steps 6, 10, 12 | `replicas: 1` and `Recreate` until each is moved to Redis. The fakes are dev-only |
| R9 | **A job runs twice** | as soon as replicas are above 1 | ShedLock on all 15 jobs in step 3, before any service scales |
| R10 | **Gateway route gaps**: some controllers map paths at method level (for example Inspections' `/api/v1/admin`) | each step's routes | Generate the route table from the controllers' mappings at each step. Smoke every endpoint. The catch-all stays until step 11 |
| R11 | **Token checks fail inside containers** (issuer is `localhost:3000`, keys from `keycloak:8080`) | step 2 | The issuer and the key URL are already separate settings. Test with a real token, a forged token and an expired token |
| R12 | **Memory on a laptop**: Postgres, Keycloak, Kafka, S3Mock, smtp4dev, Redis, LGTM, gateway and up to 8 JVMs | steps 6 onwards | Compose profiles (run only what the step needs), JVM memory flags, and services in IntelliJ against Dockerised infrastructure |
| R13 | **No tests in this project**, so a broken contract shows up late | every step | The smoke flows and the baseline comparisons in each step, Modulith verify, kafka-ui. Name it as a limitation in the thesis. Marko may decide to allow contract tests just for the thesis |
| R14 | **Spring Cloud 2026.0 not GA** for Boot 4.2 when step 2 starts | step 2 | The gateway is its own deployable: it can run on Boot 4.1 with Spring Cloud 2025.1, as the course does |
| R15 | **Modulith's view of the contract jars.** Packages like `com.carsharing.media.events` coming from a jar must still show as the `media :: events` interface | step 4 | A one-hour spike at the start of step 4. If it fails, use D8's alternative (consumer copies) for that consumer |
| R16 | **Rollback gets harder the longer a soak runs** | steps 4 to 10 | A bounded soak (about a week), and copy-back scripts written and rehearsed before the cutover |
| R17 | **Scope against the thesis deadline** | overall | A clean stopping point after every step. Steps 0b to 5 already show every pattern |

---

## 9. What to capture for the thesis, step by step

- **Before and after measurements**, with the same seed data, through the gateway:
  - startup time and memory (RSS) per deployable;
  - p95 latency for search, booking and an image upload until `ImageProcessed`;
  - consumer lag under `seed-demo.sh`;
  - image throughput with 1 and with 2 Media replicas.
- **Screenshots:** kafka-ui (topics, consumer groups, a record's headers), Grafana traces across gateway, service and
  Kafka, `actuator/gateway/routes`, `actuator/circuitbreakers` while OPEN, and `kubectl get pods`.
- **Local tags per step** (`v1-modular-monolith`, `step-1-monorepo`, ..., `step-11-trips`) and `git diff --stat`
  between them. This gives the "how much moved" table.
- **A new diagram iteration per step**, as the roadmap's next version (`20-microservices-migration-roadmap-v2-...`),
  never overwriting the earlier ones.
- **The decision log:** section 7 of this file, updated with what was chosen and why. Later iterations of this plan get
  new files (`-v2-...`).

---

## 10. Sources

Checked online on 8 December 2026:

- Spring Cloud 2026.0.0-RC1 ("Paddington") is based on Spring Boot 4.2.0-RC1, and Gateway MVC gains WebSocket
  support.
  [spring.io blog, 23 Oct 2026](https://spring.io/blog/2026/10/23/spring-cloud-2026-0-0-RC1-has-been-released/)
- The Spring Boot 4.2 HTTP service clients (`@ImportHttpServices`, groups, `spring.http.serviceclient.<group>.base-url`,
  `connect-timeout`, `read-timeout`).
  [Spring Boot reference](https://docs.spring.io/spring-boot/4.2/reference/io/rest-client.html)
- ShedLock 7.x supports Spring 7 and Spring Boot 4. It covers the JDBC provider, the PostgreSQL table, and
  `lockAtMostFor` "significantly longer" than the normal run time.
  [ShedLock README](https://github.com/lukas-krecan/ShedLock/blob/master/README.md)
- Resilience4j has a Spring Boot 4 module (`resilience4j-spring-boot4`, 2.4.0).
  [Maven Central](https://central.sonatype.com/artifact/io.github.resilience4j/resilience4j-spring-boot4/)
- Spring Cloud Gateway server starters (`...-gateway-server-webflux`, `...-gateway-server-webmvc`).
  [Spring Cloud Gateway reference](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webmvc/starter.html)
- Marko's course project, read locally: `section_14/gatewayserver` (WebFlux gateway, Spring Cloud 2025.1.2, Boot 4.1,
  Keycloak resource server, Resilience4j), `section_15/kubernetes`, `section_16`, `section_17/helm-eazybank` (library,
  platform and per-service charts), and `section_20` (Kafka, Jib, a BOM parent).

The sources quoted in grouping v1 and v2 and in kafka-step0 still apply: Newman, Evans and Vernon, Richardson,
Fowler and Dehghani, Team Topologies, Microsoft, Kleppmann and Spring Modulith.

From memory, not re-checked today:

- Fowler, *StranglerFigApplication*: grow the new system around the old one until the old one can go.
- Fowler, *What do you mean by "Event-Driven"?* (2017): event-carried state transfer, where an event carries the data
  so the consumer need not call back.
- Newman, *Monolith to Microservices*, chapters 3 and 4: strangler fig, parallel run, and "data first" splits.
- Richardson, microservices.io: the transactional outbox and the idempotent consumer (the inbox in step 3).
- Apache Kafka documentation: log compaction keeps at least the last value per key.
