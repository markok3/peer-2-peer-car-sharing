# Migration step 12, v8: distributed tracing and centralized logs in the cluster

Step 2 (`migration-step-2-gateway-v1.md`, D16) gave the gateway and every service OpenTelemetry: traces and log records
over OTLP to Grafana LGTM, but only in Docker Compose. In the k3s cluster the platform chart had `otel-lgtm` switched
off (about 1 GB), so the cluster had metrics (v4, v6) and no traces or searchable logs, and Kafka cut every flow in
two: a booking's trace ended at the Trips service, and Notifications, Community and Support started traces of their
own (or none) when they read its events.

Marko (2026-12-10): bring distributed tracing and centralized logs into the cluster, the way the microservices course
does it (section 17), and go further so that one booking is one trace across the services.

## What the course does, and where we stand

| Course (section 17) | Here |
|---|---|
| One `grafana/otel-lgtm` Deployment and Service | Same, in `carsharing-platform` (`otelLgtm`), now **on**, with a 3 GB volume and a memory limit |
| OTLP URLs in Helm `global.*` → ConfigMap → env | `global.otel.{enabled,tracesUrl,logsUrl}` (environment values) → the shared ConfigMap `carsharing-config` → `OTLP_EXPORT_ENABLED`, `OTLP_TRACES_URL`, `OTLP_LOGS_URL`; `application.yml` maps them to `management.opentelemetry.tracing/logging.export.otlp.*` (since step 2) |
| Per-service `otelEnabled` flag | `otelEnabled: true` in each Spring chart; `false` renders `OTLP_EXPORT_ENABLED=false` for that deployable only (`carsharing-common` 0.4.0) |
| `MANAGEMENT_OTLP_METRICS_EXPORT_URL` | Not used: metrics stay with Prometheus scraping `/actuator/prometheus` (v4), so they are not stored twice. `OTLP_METRICS_ENABLED` still exists for Compose |
| `opentelemetry-logback-appender`, `OpenTelemetryAppender` with `mdcAttributesIncluded=*`, installed on `ApplicationReadyEvent` | Already there since step 2 (`logback-spring.xml` and `OpenTelemetryLoggingConfig` in the platform library and the gateway) |
| Console pattern with `[traceId,spanId]` | Spring Boot 4's default correlation pattern already prints `[traceId-spanId]` on every line once tracing is on; kept as it is |
| Gateway returns `X-Trace-Id` | Already there (`TraceIdResponseFilter`, step 2) |
| `ObservationRestClientCustomizer` on `RestClient` | Service-to-service clients (`@HttpExchange` groups) use Boot's builder and were traced; the hand-built clients now are too (below) |
| `ContextExecutorService` around the Resilience4j pool | Not needed: our circuit breakers and retries run on the caller's thread (`breaker.executeSupplier`), no time limiter or bulkhead pool. The thread hop we do have is `@Async` listeners, handled below |

## Decisions

### D1. One Grafana: Tempo and Loki as data sources of the cluster's Grafana

otel-lgtm brings its own Grafana. We use only its collector, Tempo and Loki: the Grafana of kube-prometheus-stack
(http://grafana.localhost:8070, v4) gets `Tempo` (uid `tempo`, `http://otel-lgtm.carsharing.svc:3200`) and `Loki`
(uid `loki`, `:3100`) as `additionalDataSources`, so dashboards, metrics, traces and logs are behind one login and one
URL. Linked both ways: a span opens "Logs for this span" (Loki, filtered by trace id and `service.name`), a log line
with a `trace_id` opens its trace. otel-lgtm's own Grafana is not exposed (port-forward only). The alternative, a
second Ingress host for otel-lgtm's Grafana, would have meant a second Grafana without login next to the real one.

### D2. A volume and a memory limit for otel-lgtm

PVC `otel-lgtm-data` (3 GB, local-path) on `/data`, `Recreate` strategy, requests 768 Mi, limit 1.5 Gi. Tempo and
Loki keep their own short local retention. The k3s container went from 11 to 12.5 GB (`docker update`, swap
unchanged): the cluster used 9.4 of 11 GB before, otel-lgtm takes about 0.7 GB.

### D3. One trace across Kafka

- **Producer:** `spring.kafka.template.observation-enabled: true` in every service. Spring Modulith's Kafka
  externalizer sends through Boot's `KafkaTemplate`, so every externalized event gets a producer span and a W3C
  `traceparent` header next to our `event-type` and `event-id` (the event contract, section 28, does not change: the
  body and our headers stay as they are).
- **Consumer:** the inbound relay (`InboundEventRelay`) uses its own container factory, which Boot's
  `spring.kafka.listener.observation-enabled` does not reach, so `InboundEventsConfig` turns observation on in code.
  Each record continues the publisher's trace. The property is set too, for any listener on Boot's factory.
- **After the relay:** the relay republishes the event in-process, and the `@ApplicationModuleListener`s run later
  on the `@Async` executor. `spring.task.execution.propagate-context: true` (Boot 4.2,
  `TaskExecutorContextPropagationConfiguration`) decorates that executor with a `ContextPropagatingTaskDecorator`, so
  a listener runs under the trace of the work that published its event: Notifications' email logs carry the booking's
  trace id. This also joins in-process listeners to their request's trace in every service.
- **Community** has executors of its own (the WebSocket broker's channel executors, `MessagingWebSocketConfig`), so
  Spring Boot left out `applicationTaskExecutor` there and `@Async` fell back to a new `SimpleAsyncTaskExecutor`
  thread per call, without the decorator (found in the first verified trace: "More than one TaskExecutor bean
  found"). `spring.task.execution.mode: force` creates Boot's executor anyway and makes it the `@Async` executor
  (`fix(community)`, community 1.1.1). Any service that adds an `Executor` bean needs the same.
- Events sent again by `ExternalizationResendJob` carry the trace of that job run, not the original request's: the
  outbox does not store trace context. Accepted.

### D4. Every outgoing HTTP call traced

The clients built with `RestClient.builder()` had no observation: Keycloak's Admin API (`KeycloakLoginAccounts`,
accounts), NHTSA vPIC (`VpicVehicleDataSource`, catalog), Veriff and Twilio Verify (accounts), SendGrid and Twilio
(notifications). They now take Spring Boot's `RestClient.Builder` (a prototype bean with the observation customizer)
by constructor, as the course does with `ObservationRestClientCustomizer`. Notifications gets
`spring-boot-starter-restclient` for the builder.

### D5. No noise: actuator and security filter spans left out

Sampling stays at 1.0 (`TRACING_SAMPLING_PROBABILITY`), so every Prometheus scrape (30 s) and kubelet probe (10 to
15 s) of every pod would be a trace, many times more than the users' requests. An `ObservationPredicate`
(`shared.infrastructure.observability.TraceNoiseConfig`, and the gateway's own reactive one) drops:

- server requests to `/actuator/**`, and in the services everything observed while serving one (a health check's
  Redis ping would otherwise become a root span, its parent being dropped);
- `spring.security.*` observations: a dozen filter spans per request that only say the filters ran. A refused request
  still shows as its server span with 401 or 403.

Metrics are not affected: HTTP and JVM meters come from Micrometer, not from these spans.

### D6. Argo CD's controller gets 1 GB

Syncing kube-prometheus-stack (for the data sources) OOM-killed the application controller at its 512 Mi limit (the
fifth time that day). `environments/local/argocd.yaml` gives it 1 Gi, applied with `scripts/install-argocd.sh`.
A manual sync started by patching `operation` must repeat `ServerSideApply=true` for kube-prometheus-stack (its CRDs
are too big for a client-side apply annotation); Argo CD's Sync button reads it from the Application.

## Rollout

- Backend: `feat` commits on `feature/distributed-tracing-k8s`, merged into `main`, release-please Release PR merged:
  all eight deployables and `shared-lib` 1.1.0, images `1.1.0-e8c9dca` written to the GitOps repository by CI (one
  image job failed to reach Maven Central and was re-run). Then `fix(community)` → community 1.1.1 (`1.1.1-59628e6`).
- GitOps: `feature/tracing-and-logs` (otel-lgtm on, `global.otel`, `otelEnabled`, `carsharing-common` 0.4.0, Grafana
  data sources, README "Traces and logs"), merged and pushed; Argo CD synced `carsharing-platform`,
  `kube-prometheus-stack` and the eight deployables one at a time.

## How to look at a booking

1. Book a car. The answer of `POST /api/v1/bookings` carries `X-Trace-Id`.
2. Grafana → Explore → Tempo → TraceQL `{ trace:id = "<X-Trace-Id>" }` (or Search, service `trips`).
3. The trace: `gateway` → `trips` `http post /api/v1/bookings` → its Kafka producer spans
   (`carsharing.booking.bookings send`, ...) → `notifications`, `community`, `support` consumer spans
   (`... receive`/`process`) → their listeners' outgoing calls (SMTP has no span; its log lines are there).
4. "Logs for this span", or Explore → Loki `{service_name=~".+"} | trace_id="<id>"`: every service's log lines of
   that booking, the notification emails included.

## Verified (2026-12-10, on the k3s cluster)

- `otel-lgtm` Running on its volume; Grafana provisioned the `Tempo` and `Loki` data sources; Tempo answers on
  `otel-lgtm:3200`, Loki on `:3100` (Service proxy).
- A renter's name change through the Ingress (`PUT /api/v1/renters/me/name`, `X-Trace-Id: 092ae736...`) is **one
  trace in six services**:

  ```
  gateway: http put [SERVER]
    gateway: evalsha [CLIENT]                                   (Redis rate limit)
    gateway: HTTP PUT [CLIENT]
      accounts: http put /api/v1/renters/me/name [SERVER]
        accounts: http get / http put [CLIENT]                  (Keycloak Admin API, D4)
        accounts: carsharing.renters.renter-contacts send [PRODUCER]
          notifications | support | trips | community: carsharing.renters.renter-contacts process [CONSUMER]
  ```

  Loki `{service_name=~".+"} | trace_id="<id>"` returns the log lines of that request from the services, the
  producer's lines on Accounts' async `task-1` thread included (D3, propagation into `@Async`).
- No `/actuator` traces in Tempo after the rollout; the remaining background traces are the scheduled jobs
  (`failedListenersRetryJob`, `externalizationResendJob`, ...), one short trace per run.
- The first trace showed Community's `@Async` falling back to `SimpleAsyncTaskExecutor`; fixed in community 1.1.1 (D3).
- **A booking** follows the same path (gateway → trips `POST /api/v1/bookings` → `carsharing.booking.bookings send` →
  notifications, community, support consumers → their emails, notices and case copies). The checkout's card form is
  Stripe's (test mode) and needs a person to approve its frame in the browser, so the end-to-end booking trace was
  left for Marko: book a car, copy `X-Trace-Id` from the `POST /api/v1/bookings` answer, open it in Tempo.

## Limits and next steps

- **Exemplars:** Prometheus could link a latency bucket to a trace (Micrometer exemplars, `enableFeatures:
  exemplar-storage`). Not done.
- **Service graph:** Tempo's span metrics go to otel-lgtm's own Prometheus, not the cluster's, so the Tempo data
  source has no service map. Pointing Tempo's metrics generator at the cluster's Prometheus (remote write) would add it.
- **The web apps** (Next.js) start no trace: a trace begins at the gateway. The browser sees `X-Trace-Id`.
- **Production:** `otelLgtm.enabled: false` and `global.otel.*` pointing at a real collector (Grafana Cloud, Tempo and
  Loki on object storage, or a vendor), sampling below 1.0 with parent-based sampling so a sampled trace stays whole.
- **JDBC spans** (datasource-micrometer) are not added: SQL shows only in logs.
