# Redis: rate limits at the gateway and shared counters (v1)

Marko (2026-12-09): "do we have redis for rate limiting?" then "add redis". Before this the only limits were counters
inside one JVM (wrong passwords in Accounts, card setups and trip payments in Payments' aggregates), and Community's
WebSocket tickets lived in memory, so none of them worked with more than one replica. Branch
`feature/redis-rate-limits` in this repo, `feature/rate-limit-client-address` in the frontend repo.

## What Redis holds

Only short-lived counters that may be lost: token buckets, wrong-password timestamps, 30-second tickets. Nothing
that is business data (that stays in PostgreSQL, the outbox in `event_publication`). So one Redis is enough locally,
with `maxmemory` and `volatile-ttl` (every key we write expires), and losing it costs a few counters.

| Where | Compose | Kubernetes |
|---|---|---|
| Redis 8 | `redis` in `deploy/compose/docker-compose.yml`, port 6379, append-only file on a volume | `redis` Deployment and Service in `carsharing-platform` (`redis.enabled`, no volume) |
| Services read | `REDIS_HOST` / `REDIS_PORT` (default `localhost:6379`) | `REDIS_HOST=redis` in the shared ConfigMap |

The charts now set `enableServiceLinks: false`: Kubernetes otherwise gives every pod `REDIS_PORT=tcp://10.43…:6379`
for the `redis` Service, which Spring reads as our port setting and fails to start (it would bite `KAFKA_PORT` and
the like too).

## 1. Rate limits at the gateway

Spring Cloud Gateway's `RequestRateLimiter` with `RedisRateLimiter` (a token bucket per key in Redis, refilled every
second, so all gateway replicas share it):

- **Who is counted** (`RateLimitConfig.accountOrAddressKeyResolver`): a signed-in caller by the token's issuer and
  `sub` (a renter and a host never share a bucket), anyone else by client address. The address is the
  `X-Forwarded-For` entry the last trusted proxy added (`app.rate-limits.trusted-proxies`, 1: the Ingress), else
  the connection's address. A client can't pick its own address: the Ingress appends the real one and the gateway
  takes that last entry.
- **The web app's server calls** (search pages, server actions) would otherwise all count as the frontend pod's
  address, so every visitor would share one bucket. The frontend now passes the visitor's `X-Forwarded-For` on
  (`serverApi.ts`, `httpClient` `forwardedFor`).
- **Limits** (each route its own buckets; Redis keys are `request_rate_limiter.{<route>.<key>}.*`):

  | Route | Per second | Burst | Why |
  |---|---|---|---|
  | every service's route and `/ws` | 20 (`RATE_LIMIT_DEFAULT_PER_SECOND`) | 60 (`RATE_LIMIT_DEFAULT_BURST`) | everyday use never notices it; a script hammering an endpoint does |
  | `GET /api/v1/listings/search` (`catalog-search`) | 2 | 20 | each search runs a geo query and asks Booking for free dates |
  | `POST /api/v1/media/images` (`media-uploads`) | 1 token, 2 per request | 10 | each announcement hands out up to 20 presigned upload URLs |
  | password and email changes (`accounts-credentials`) | 1 token, 10 per request | 30 | each one checks a password with Keycloak: 3 at once, then one every 10 s |

  The stricter routes are listed first (the first matching route wins) and replace the service's everyday limit
  for those paths. A new expensive endpoint gets its own route the same way.
- **Over the limit:** 429 with `Retry-After` in seconds (`RetryAfterFilter`: the time the bucket needs to refill what
  the request costs; a service's own 429, such as the wrong-password lock, keeps its own `Retry-After`) and the
  limiter's `X-RateLimit-*` headers.
- **Redis down:** the limiter lets requests through (Spring Cloud Gateway fails open; the Redis timeout is 500 ms).
  The services' own limits still apply.

Not limited at the gateway: the login itself, which happens in Keycloak (`/auth`, not through the gateway). Keycloak's
brute-force detection guards it. `/internal/**` never reaches the gateway.

## 2. Wrong passwords (Accounts)

`CurrentPasswordCheckImpl` keeps the same rule (5 wrong passwords in 15 minutes per account, then 429 with
`Retry-After`), now as a sorted set per account in Redis (`accounts:wrong-passwords:<kind>:<id>`, scores = the time of
each wrong password, old ones trimmed, the key expires with the window, deleted after a right password). Every
replica sees the same count and a restart forgets nothing. Without Redis the check goes on without counting (logged):
Keycloak's brute-force protection and the gateway's `accounts-credentials` limit still hold. Accounts may now run more
than one replica.

## 3. Community: tickets in Redis, presence stays

- **WebSocket tickets** (`RedisRealtimeTickets`, was `InMemoryRealtimeTickets`): `SET messaging:realtime-ticket:<ticket>
  <role>:<account> EX 30`, redeemed once with `GETDEL`. A ticket from one replica opens the socket on another. Without
  Redis no ticket is issued (503) and live updates pause; chat over REST goes on.
- **Presence stays in memory** (`InMemoryPresenceTracker`). Presence changes are pushed through the in-memory STOMP
  broker, which reaches only the sessions of its own replica, so presence in Redis is only worth it together with a
  broker relay (D5 part two). Then the tracker moves to Redis with sessions that expire unless refreshed, so a crashed
  replica can't leave accounts online. Until then Community runs one replica.

## Not moved

Payments' limits (5 card setups and 10 trip payments per renter per hour) are business rules counted from stored
rows in the `PaymentProfile` aggregate, not in memory; they already hold across replicas.

## Running it

- Compose: `docker compose -f deploy/compose/docker-compose.yml up -d redis` (once, for a stack started before this).
- Kubernetes: `carsharing-platform` installs Redis; production sets `redis.enabled: false` and points
  `config.REDIS_HOST` at a managed Redis. The load balancer in front of the Ingress must keep the client's address
  (`externalTrafficPolicy: Local` or the PROXY protocol), or every visitor shares one address; a NetworkPolicy lets
  only the Ingress and the web app reach the gateway, because the gateway trusts the last `X-Forwarded-For` entry.
