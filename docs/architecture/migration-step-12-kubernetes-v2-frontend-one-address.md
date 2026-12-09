# Migration step 12: the web app in the cluster, one address (v2)

Follows `migration-step-12-kubernetes-v1.md`. Marko (2026-12-09): "deploy the frontend into the cluster too, with its
own Helm chart. The Ingress on localhost:8070 then sends /api to the gateway, /auth to Keycloak, and everything else to
the frontend." Then: the map and the payment keys in the cluster, and "extract that thing into a variable" (the
app's address). Branch `feature/k8s-frontend` in this repo, `feature/k8s-image` in the frontend repo.

## What changed

**The web app as an image** (frontend repo): a `Dockerfile` for the standalone Next.js server (Node 22, about 360 MB).
The browser calls the API on its own origin (`NEXT_PUBLIC_API_BASE_URL=/api`); the server calls the gateway directly
(`API_INTERNAL_BASE_URL=http://gateway:8080/api`, read at run time, `src/config/env.ts`). `NEXT_PUBLIC_*` values are
build arguments (Maps key and map id, Stripe's publishable key from the frontend's `.env.local`); secrets are run-time
settings only. Compose and `npm run dev` are unchanged.

**Its chart** `deploy/k8s/frontend` (its own Deployment: a Node server, no shared ConfigMap, TCP probes; the library's
Service and Secret): `KEYCLOAK_URL`, `AUTH_URL` from the app's address, `KEYCLOAK_INTERNAL_URL=http://keycloak:8080/auth`,
`AUTH_TRUST_HOST`, the client secrets and `AUTH_SECRET` as local values. `local-cluster.sh` installs it last
(`FRONTEND=false` leaves it out).

**One address**, the Ingress:

| Path | Goes to |
|---|---|
| `/api/auth/**` | the web app (Auth.js login routes; the longer prefix wins over `/api`) |
| `/api/**`, `/ws` | the gateway |
| `/auth/**` | Keycloak |
| `/<bucket>/**` | S3Mock (locally; its own Ingress) |
| everything else | the web app |

**One value for it, `global.appPublicUrl`** (`values-local.yaml`: `http://localhost:8070`), instead of
`keycloakPublicUrl`, `corsAllowedOrigins` and `s3PublicUrl` set separately. Derived: Keycloak's `KC_HOSTNAME` and every
service's issuer (`<appPublicUrl>/auth`), the login theme's links (`CARSHARING_APP_URL` on Keycloak: Log in, Sign up,
Renter/Host went to localhost:3000 before), the web app's `AUTH_URL`, CORS and the WebSocket origin, the image URLs.
`global.s3PublicUrl` remains only as an override (a CDN). The realm files now say
`${CARSHARING_APP_URL:http://localhost:3000}` for the web client's redirect URI, web origin and logout redirect, which
Keycloak resolves on import (checked with a throwaway Keycloak 26.8), so Compose (`CARSHARING_APP_URL` in its `.env`)
and the cluster follow the same value. A Keycloak that already imported its realms keeps what it has.

**Your keys, never in Git:** `deploy/k8s/local-secrets.sh` reads the repository's `.env.local` and writes
`deploy/k8s/local-secrets/<chart>.yaml` (ignored): Stripe for Trips (`PAYMENTS_GATEWAY`, the secret key, both webhook
secrets, `BALANCES_PAYOUT_COUNTRY`), Twilio for Notifications (texts) and Accounts (phone codes). `local-cluster.sh`
adds each file to its chart. The demo seed runs before them (it needs the fake phone code and the fake card provider).

**Keycloak in the cluster** mounts the login theme jar from the node (`keycloak.themeJarHostPath`, local only; a 2.5 MB
jar doesn't fit a ConfigMap; production builds a Keycloak image with it). **S3Mock** keeps its files on a volume
(like Compose); before, a restart lost every uploaded photo.

## Problems found and fixed

- **The web app's login cookies are big** (Auth.js chunks the session, well over 8 KB) and, on one origin, go with
  every request. Netty in the gateway refused the `/ws` upgrade ("Decoding failed") and S3Mock's Tomcat answered 400
  to every image. The gateway now accepts 64 KB of headers and drops `Cookie` before the services (they read bearer
  tokens only); the bucket has its own Ingress whose Traefik Middleware removes `Cookie` (S3Mock's extra HTTP connector
  ignores Spring's header limit). In production a CDN on its own host serves images and never sees these cookies.
- **The gateway refused every WebSocket from another origin** (`WebsocketRoutingFilter`: "Rejecting WebSocket
  handshake from origin"): Spring Cloud Gateway 5 accepts only same-origin handshakes unless
  `spring.cloud.gateway.server.webflux.websocket.allowed-origins` says otherwise. It now takes `CORS_ALLOWED_ORIGINS`,
  which also covers Compose (the web app on 3000, the gateway on 8080).
- Services started while the address was being changed kept the old issuer until restarted; Keycloak crash-looped on a
  theme jar copied with mode 600. Both were local slips; the from-scratch install below has neither.
- The k3s container hit its 7 GB limit with two Keycloaks during a rollout and stopped answering; it now has 8 GB.
  Docker Desktop still had 10.4 GB in all, with Marko's Compose stack running next to it.

## Verified (from scratch, k3s in Docker)

Namespace deleted and reinstalled with `local-cluster.sh` (realms imported with the placeholders), demo seed through
http://localhost:8070, then the Stripe and Twilio keys: 14 pods ready. In the browser on http://localhost:8070: the
login theme, renter and host login, Renter/Host switch on the login page in place, the home page and the host's cars
with photos, the search map with price pins (Maps key), live chat's WebSocket open, `GET /api/v1/payments/config` says
`stripe`, Accounts and Notifications use Twilio.

## How it looks in production

The same picture with a real domain as `global.appPublicUrl` and TLS (cert-manager) on the Ingress, several replicas
of the web app and the gateway, images from a CDN (`global.s3PublicUrl`), secrets from `existingSecret`, deploys from
CI. The rest of the production list is in v1.
