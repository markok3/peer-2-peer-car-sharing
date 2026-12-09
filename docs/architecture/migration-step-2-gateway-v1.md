# Migration step 2 v1: the gateway, containers and a Helm skeleton (as built)

Plan: `microservices-migration-plan-v1.md`, step 2 (D11, D12, D14, D16). Branch `ms/step-2-gateway`, merged into
`microservices`, tag `ms-step-2-gateway`. Built 2026-12-09.

## What changed

| Piece | As built |
|---|---|
| **Gateway** (`gateway/`, artifact `carsharing-gateway`) | Spring Boot 4.2, Spring Cloud 2026.0.0 (GA), `spring-cloud-starter-gateway-server-webflux` 5.1. Port 8080. Package `com.carsharing.gateway`; it does not depend on the shared libraries (it holds no domain). |
| Routes | `monolith-websocket` (`/ws`, `/ws/**`), `monolith-api` (`/api/v1/**`, circuit breaker + GET retry), `monolith-api-docs` (Swagger). Target `MONOLITH_URL` (default `http://localhost:8081`; Compose `http://monolith:8081`). |
| `/internal/**` | `InternalPathsFilter`, a `WebFilter` at highest precedence: always 404, before security and routing, with or without a token. |
| Tokens | Reactive resource server, `JwtIssuerReactiveAuthenticationManagerResolver` over the same three issuers (`KEYCLOAK_URL` + `/realms/{renters,hosts,staff}`), keys from `KEYCLOAK_INTERNAL_URL`, default validators (expiry, issuer) plus audience `carsharing-api`. A bad, forged or expired token: 401. No token: passed on (public endpoints). Every request is `permitAll` here: role rules stay in each service (defence in depth). The `Authorization` header is forwarded unchanged. |
| CORS | `globalcors` (`CORS_ALLOWED_ORIGINS`, default `http://localhost:3000`; headers `Authorization`, `Content-Type`, `X-Support-Case`; exposes `X-Trace-Id`, `Retry-After`). See "Deviations". |
| Resilience | Connect timeout 1 s, response timeout 30 s. Resilience4j circuit breaker per route (window 10, open at 50 %, 10 s), fallback `forward:/fallback/unavailable` → `FallbackController`: 503 in the `ErrorResponse` shape (`path` is the caller's path, kept by `OriginalPathFilter`, because the forward resets the routing attributes). Retry: GET only, on 502/503/504, 2 retries, 100–500 ms backoff. |
| Tracing | `TraceIdResponseFilter` puts the trace id on every answer (`X-Trace-Id`), so a user's error report leads straight to the trace. |
| **Monolith** | `spring.application.name: monolith`, `server.forward-headers-strategy: framework`, actuator probes (`/actuator/health/liveness`, `/readiness`, both public in `SecurityConfig`). Runs on 8081 behind the gateway (`SERVER_PORT`). Otherwise unchanged. |
| **OpenTelemetry** (D16) | `spring-boot-starter-opentelemetry` in the platform library and the gateway, plus the OTel logback appender (`logback-spring.xml` in each deployable; `OpenTelemetryLoggingConfig` installs it at startup). Off by default; `OTLP_EXPORT_ENABLED=true` turns on traces and logs (`OTLP_TRACES_URL`, `OTLP_LOGS_URL`), `OTLP_METRICS_ENABLED` metrics. Sampling `TRACING_SAMPLING_PROBABILITY` (1.0 locally). An empty OTLP endpoint crashes Boot 4.2's exporter, so the endpoints always have a default and export is switched with `management.{tracing,logging}.export.otlp.enabled`. |
| **Images** | Jib 3.5.3 (parent `pluginManagement`, `jib.skip` true except in deployables): `carsharing/gateway`, `carsharing/monolith`, tags `latest` and the project version, base `eclipse-temurin:25-jre`, user 1000, devtools left out (Jib Spring Boot extension). `./mvnw -DskipTests package jib:dockerBuild`. Sizes: gateway 176 MB, monolith 252 MB. |
| **Compose** | `docker-compose.yml` gains `grafana/otel-lgtm` 0.42.0 (Grafana http://localhost:3030, OTLP 4317/4318). New `docker-compose.apps.yml`: gateway 8080 and monolith 8081 in the `car-sharing` project, with readiness healthchecks, `.env.local` from the repo root for secrets. `docker-compose.side-by-side.yml` gains `otel-lgtm-ms` (Grafana 3031) and, under profile `apps`, `gateway-ms` (8090) and `monolith-ms` (8091) on this branch's Kafka and mail and on main's Postgres (database `DB_NAME`, default `carsharing_ms_s1`), Keycloak and S3Mock (network `car-sharing_default`). |
| **Helm** (`deploy/k8s`, D12) | `carsharing-common` (library: Deployment with startup/readiness/liveness probes and `envFrom` the shared ConfigMap and Secret, Service, labels), `carsharing-platform` (ConfigMap, Secret, Ingress, and for a local cluster Postgres 18, Kafka 4.4 KRaft, Keycloak 26.8 with the realms ConfigMap, S3Mock, smtp4dev, Grafana LGTM off by default), charts `gateway` and `monolith` (1 replica, `Recreate`), `values-local.yaml`, `local-cluster.sh`, `README.md`. Ingress: `/api`, `/ws` → gateway, `/auth` → Keycloak, `/<bucket>` → S3Mock. |

## Deviations from the plan, and why

- **The monolith keeps answering CORS** (the plan said the services stop). The gateway's `DedupeResponseHeader`
  default filter keeps one `Access-Control-Allow-Origin`. Reason: the rollback of this step is "run the monolith on
  8080 again", and the monolith must still work for the browser then. Each extracted service will answer no CORS.
- **Kubernetes is deferred to the end** (Marko, 2026-12-09: "i thought to do kubernetes setup at end"). The charts
  were written and checked once (below) and stay as they are; everything else about Kubernetes, including
  `helm install` as a step check, moves to step 12. Until then the deployables run in Docker Compose, and a new
  service gets its chart when step 12 starts.
- **The local cluster serves the S3 bucket through the Ingress** (`/carsharing-media`), not on `localhost:9090`: the
  browser uploads with presigned URLs, so it must reach the cluster's S3Mock, and a cluster has no host port for it.
  Compose keeps `localhost:9090`.

## Verified

Side by side (images in Compose, gateway 8090, monolith 8091, Grafana 3031), all through the gateway:

- routes listed at `/actuator/gateway/routes`; readiness `UP` on both;
- public search 200; renter, host and staff `me`/agents 200; a renter calling `/admin` 403 (from the monolith);
- forged token (right shape, wrong signature) 401, garbage 401, expired token 401 (fresh 200, the same token after
  6 minutes 401 with `WWW-Authenticate: Bearer error="invalid_token"`);
- `/internal/x` 404 with and without a token; unrouted path 404;
- CORS preflight from `localhost:3000` OK, exactly one `Access-Control-Allow-Origin` on real answers, foreign origin 403;
- monolith container stopped: 503 in the `ErrorResponse` shape with the caller's path; started again: back to 200;
- `seed-demo.sh` (with photo uploads) and the booking flow (`flow-0b.sh`: instant booking CONFIRMED, support case,
  contact copies), all through the gateway;
- chat over `/ws`: STOMP CONNECT with a single-use ticket through the gateway, subscribe, the host posts, the renter
  receives `MESSAGE_SENT`;
- webhooks are routed (payments 400 for an unsigned body, license checks 403 for an unsigned body, both the same as
  calling the monolith directly);
- one trace in Grafana Tempo with spans from `gateway` (6) and `monolith` (5); the monolith's logs in Loki.

Throwaway k3s cluster in Docker (`rancher/k3s`, removed afterwards): from empty volumes, all 7 pods ready; through the
Ingress on one port: login for the three realms, the gateway checks above, `seed-demo.sh`, the booking flow, chat
over `/ws`, 17 Kafka topics. Two fixes came out of it: the probe paths were not public (401), and the bucket route.

Not verified here: the staff console and the main frontend against the gateway (they run against main's stack on
:8080 while main is in use); `docker-compose.apps.yml` on main's project (it needs main's ports 8080/8081; the same
images and settings ran in the side-by-side profile).

## How to run

```bash
./mvnw -DskipTests package jib:dockerBuild
docker compose -f deploy/compose/docker-compose.yml -f deploy/compose/docker-compose.apps.yml up -d     # 8080/8081
docker compose -f deploy/compose/docker-compose.side-by-side.yml --profile apps up -d                   # 8090/8091
```

In the IDE: run the monolith with `SERVER_PORT=8081` and the gateway (`./mvnw -pl gateway spring-boot:run`), or keep
the monolith alone on 8080 as before (rollback).

## Next

Step 3: messaging plumbing (inbound relay and inbox), ShedLock, module switches, the platform's migration template,
HTTP client conventions and the staff action recorder port.
