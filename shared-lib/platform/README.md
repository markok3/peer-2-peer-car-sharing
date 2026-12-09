# carsharing-platform

The technical half of the shared kernel (`com.carsharing.shared`), used by every deployable: security, auditing, the
outbox and Kafka messaging, scheduling, OpenTelemetry. No business rules. The domain half (`BaseEntity`, `Money`, ...)
is `shared-lib/kernel`. Built in migration steps 1–3 (`docs/architecture/migration-step-3-platform-plumbing-v1.md`).

## What a new deployable (service) needs

1. **Dependencies:** `carsharing-platform` (brings the kernel), plus the modules it runs.
2. **Flyway:** copy [`migration-template/V1__platform.sql`](migration-template/V1__platform.sql) to
   `src/main/resources/db/migration/platform/V1__platform.sql`. It creates `public.event_publication` (the outbox),
   `audit.revisions` (Envers), `audit.staff_actions` (mapped by the platform, see below), `public.shedlock` and
   `public.messaging_inbox`. The service's own schema starts at V2. One database and user per service (D7).
3. **Configuration** (`application.yml`):

   ```yaml
   spring:
     application:
       name: media                        # also the consumer group: carsharing-media
   app:
     events:
       owned-modules: media               # only these modules' events go to Kafka; their topics are created
       inbound:
         enabled: true                    # only if it listens to other deployables' events
         topics: carsharing.booking.bookings,carsharing.renters.renter-contacts
     audit:
       staff-actions:
         sink: kafka                      # its staff requests go to the deployable that keeps the log
   server:
     tomcat:
       keep-alive-timeout: 60s            # longer than the gateway (15 s) and the JDK HTTP client (30 s) keep idle
                                          # connections, so no caller sends on a connection Tomcat closed (step 11)
   ```

4. **Images:** `jib.skip` false and `jib.image.name` in the pom (`carsharing/<name>`).
5. **Gateway:** a route with every path the service serves and its `<NAME>_URL`. There is no catch-all since step 11:
   a path no route names is a 404.

## Messaging

- **Out (outbox):** an event annotated `@Externalized("carsharing.<module>.<aggregate>::#{<id>()}")` is stored with
  the business transaction (event publication registry) and sent to Kafka by Spring Modulith, with the headers
  `event-type`, `event-id` and `__TypeId__` (`EventExternalizationConfig`). `ExternalizationResendJob` sends again what
  Kafka did not take. Only events of `app.events.owned-modules` (empty: all; the shared kernel always; never a
  module switched off with `app.modules.<module>.enabled=false`) are sent and only their topics created, so an event
  the relay republishes is never sent back (no echo).
- **In (inbox, D9):** with `app.events.inbound.enabled=true`, `InboundEventRelay` reads `app.events.inbound.topics`
  (group `carsharing-<spring.application.name>`, from the earliest offset, manual acknowledgement). Per record:
  event type from `event-type` (unknown: logged and skipped), then in one transaction the `event-id` into
  `messaging_inbox` (seen before: skipped) and `publishEvent`, so the module's `@ApplicationModuleListener`s run exactly
  as in the monolith, with the registry's retries. The offset is committed after the commit. A record that cannot be
  read goes to `<topic>.dlt` after `read-attempts` (3); any other failure is retried without limit (the partition
  waits, nothing is lost or reordered). Event records are read by their simple name, so the same record class must be
  on the consumer's classpath; fields only ever grow, and unknown fields are ignored.
- **Listeners fed by the relay run in parallel** (async, one transaction each). A burst for one aggregate (a
  compacted topic still holds every snapshot until its segment is compacted) can make two listeners insert the same
  local copy, or update it at once. Such a failure happens at commit, which also rolls back the entry's "failed" mark,
  so the entry stays `PROCESSING`. Set `spring.modulith.events.staleness.processing` (the notifications service: 2
  minutes, checked every 30 s) so it counts as failed, and turn on `app.events.retry.enabled` (step 6:
  `FailedListenersRetryJob` resubmits failed entries of the deployable's own listeners with a doubling pause, at most
  10 times); the retry finds the copy and the latest snapshot wins. Set the logger
  `org.springframework.modulith.events.core.DefaultEventPublicationRegistry` to WARN, or the staleness check logs every
  30 s.

## Scheduled jobs

Every `@Scheduled` job also carries `@SchedulerLock(name = "<module>.<Job>", lockAtMostFor = "...")` (ShedLock,
`SchedulingConfig`, table `public.shedlock`, database time). With two instances a job runs on one at a time.
`lockAtMostFor` only frees the lock of an instance that died mid-run: set it well above the job's usual run time.

## Module switch (strangler toggle)

`app.modules.<module>.enabled=false` (for example `APP_MODULES_VEHICLECATALOG_ENABLED=false`) keeps a module's beans
out of the context (`ModuleSwitches`, a `TypeExcludeFilter` registered before component scanning). Its tables,
migrations and repositories stay. A bean of another module that still needs it fails at startup: that dependency must
become an HTTP call or an event first.

## Staff audit log (D10)

`StaffActionRecorder` records staff requests under `/api/v1/admin/**` and hands each entry to `IStaffActionSink`
(`app.audit.staff-actions.sink`):

- `jpa` (default, the monolith): `audit.staff_actions`. This deployable also stores the entries services send
  (`StaffActionsFromServices`), once it reads `carsharing.audit.staff-actions` through its inbound relay.
- `kafka` (services): `StaffActionRecorded` through the outbox to `carsharing.audit.staff-actions`, keyed by staff
  member.

## HTTP clients between services (conventions, first used in step 7)

Synchronous queries stay one hop, read-only and behind a port the caller owns (CONVENTIONS.md section 2). When a port's
implementation moves to another service, its adapter becomes an HTTP client:

- **One `@HttpExchange` interface per remote port adapter**, in the caller's `infrastructure.<target>` package, mapped
  to the owner's `/internal/...` endpoints (never routed by the gateway), and imported with
  `@ImportHttpServices(group = "<target>", types = ...)`.
- **Base URL and timeouts per group:** `spring.http.serviceclient.<target>.base-url` (`${<TARGET>_URL}`),
  `.connect-timeout` (1 s) and `.read-timeout` (2 s); defaults for all in `spring.http.clients.*`.
- **Resilience4j** (`resilience4j-spring-boot4`): a circuit breaker per target and a retry for reads only. A port the
  business needs to go on (D13 lists them) fails the request with 503 rather than answering from stale data.
- **Service identity (D13):** a client-credentials token of the caller's own Keycloak client, added by Spring
  Security's `OAuth2ClientHttpRequestInterceptor`; the owner accepts it only on `/internal/**`.

As built in step 7 (the support service asks Listing, `support.infrastructure.listing`), worth copying:

- Dependencies: `spring-boot-starter-restclient`, `spring-boot-starter-security-oauth2-client` and
  `resilience4j-spring-boot4`, with `resilience4j-bom` 2.4.0 imported in the service's own `dependencyManagement`
  (Spring Cloud manages an older Resilience4j without the Boot 4 module; the gateway keeps that one).
- The token: a `spring.security.oauth2.client.registration.services` (client credentials, `token-uri` of the realm
  `services` on `KEYCLOAK_INTERNAL_URL`) and an `AuthorizedClientServiceOAuth2AuthorizedClientManager` with a fixed
  service principal, so the token is cached once for the service and works outside requests (listeners, jobs). Add
  the interceptor to the group with a `RestClientHttpServiceGroupConfigurer` (`groups.filterByName(...)`).
- A new caller needs its own client in the realm: add it to `CALLERS` in `scripts/keycloak-services-realm.sh` and to
  `deploy/compose/keycloak/realms/services-realm.json`.
- Resilience4j programmatically (`Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(breaker, call))`, no
  AOP); a 404 is an answer, caught inside the call so the breaker counts it as a success. Record and retry only
  `ResourceAccessException` and `HttpServerErrorException`. Expose `circuitbreakers` in the actuator: the platform's
  `SecurityConfig` lets `/actuator/circuitbreakers` through (the gateway never routes `/actuator`).
- The owner's side needs nothing but the controller under `/internal/v1/`: the platform's `internalCallsFilterChain`
  checks the token (realm `services`, audience `app.security.internal-audience`, default `carsharing-internal`).

As built in step 10 (the accounts service asks Balances, `hosts.infrastructure.balances`):

- **Fail closed only where the answer decides something.** Hosts' activation needs Balances' answer and answers 503
  without it; the account's own responses only display the payout account and show it as not ready when Balances does
  not answer. Decide per use case; a read that only shows a hint should not break when another service is down.
- **Logins are not platform code any more:** `ILoginAccounts`, `ICurrentPasswordCheck` and the Keycloak adapter live in
  the accounts service (step 11 removed the monolith's copy). A service that changes Keycloak users brings its own.
