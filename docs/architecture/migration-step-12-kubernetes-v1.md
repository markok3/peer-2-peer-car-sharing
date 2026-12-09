# Migration step 12: every service on Kubernetes (v1, as built: local cluster)

Plan: `microservices-migration-plan-v1.md`, step 12. Branch `ms/step-12-kubernetes`, merged into `microservices` and
tagged `ms-step-12-kubernetes`.

Marko moved the Kubernetes work to the end of the migration (2026-12-09). The plan's step 12 is "production hardening"
(Strimzi, CloudNativePG, NetworkPolicies, HPA, dashboards, 1–2 weeks). This first iteration does the part a laptop can
check: a Helm chart for every deployable, installed from scratch on a local k3s cluster, with the demo seed and the
end-to-end flows through the cluster's Ingress. The production pieces are written down below as the next iteration
(Marko was asked; the local setup was the recommended first part, because every production piece builds on the charts).

## What was built (`deploy/k8s`)

- **Trips instead of the monolith:** `git mv deploy/k8s/monolith deploy/k8s/trips`, image `carsharing/trips`,
  database `carsharing` (the monolith's), one replica.
- **A chart per service:** `media` (8082), `notifications` (8083, no gateway route; the Service serves the probes),
  `community` (8084, one replica and `Recreate`: presence, tickets and the STOMP broker are in memory), `support`
  (8086, `LISTING_URL` → catalog), `catalog` (8088, `BOOKING_URL` → trips), `accounts` (8089, `BALANCES_URL` → trips,
  one replica and `Recreate`: the wrong-password throttle is in memory). All use the library chart.
- **A Secret per deployable** (`carsharing-common/templates/_secret.tpl`): `.Values.secrets` renders `<name>-secrets`
  (database user and password, `SERVICE_CLIENT_SECRET` of the realm `services`, the Keycloak admin client secrets for
  Accounts, provider keys), read after the platform's shared Secret; `existingSecret` points at one made outside Helm
  for production. The platform's shared Secret no longer carries a database user, which every service would have
  inherited.
- **One database and user per service (D7)** in the local Postgres: `postgres.databases` in the platform chart, created
  on the first start of an empty volume (the init script is now a Secret, since it holds passwords).
- **Gateway:** `TRIPS_URL`, `MEDIA_URL`, `COMMUNITY_URL`, `SUPPORT_URL`, `CATALOG_URL`, `ACCOUNTS_URL` by Service name.
- **Probes and rollouts:** startup probes allow 10 minutes (`failureThreshold: 120` × 5 s) and
  `progressDeadlineSeconds: 900`; `local-cluster.sh` installs the services one at a time with `--wait`.
- `local-cluster.sh` is POSIX `sh`, so it also runs inside a k3s node (which has `kubectl` but no `bash`).
- Chart versions 0.2.0 (`carsharing-common`, `carsharing-platform`, `gateway` and the new ones).

## Deviations from the plan

- **Production hardening is not built.** Strimzi (three brokers, replication 3, `min.insync.replicas` 2, TLS, SCRAM,
  ACLs, `KafkaTopic` resources and services that stop creating topics, 14 days retention), CloudNativePG with backups
  and a restore drill, Sealed or External Secrets, HPA for gateway, media and catalog, PodDisruptionBudgets, resource
  tuning, NetworkPolicies (only the Ingress reaches the gateway; `/internal` only from its callers), Grafana dashboards
  (consumer lag, outbox backlog, p95 per route, circuit-breaker states), Keycloak through an operator with the login
  theme, TLS. They need a real cluster to be worth checking; a laptop cannot hold three brokers next to eight JVMs.
  This is the next iteration (`migration-step-12-kubernetes-v2-...`).
- **Plan step 11's `helm install` from scratch** is done here.

## What was verified (k3s in Docker, from scratch)

Charts: `helm lint` for all ten charts and `kubeconform -strict` on the rendered manifests (37 resources, all valid).

Cluster: `rancher/k3s:v1.34.1-k3s1` in Docker (7 GB limit, Traefik Ingress on http://localhost:8070), images imported
with `ctr`, `local-cluster.sh` run inside the node. The side-by-side Compose stack was stopped to make room; main's
stack was not touched.

- First try: all seven services started at once and none got past its startup probe (200 s then): the node was at
  about 9 CPUs with a busy host, and the JVMs needed four minutes just to begin starting. Killed by the probe, they
  started again, and so on. Hence the 10-minute startup probes and the one-at-a-time install; on the second install each
  service was ready one to three minutes after the previous one and none restarted.
- All 13 pods ready (8 deployables, Postgres, Kafka, Keycloak, S3Mock, smtp4dev), no restarts.
- `scripts/seed-demo.sh http://localhost:8070 http://localhost:8070/auth`: accounts opened and onboarded (payout
  readiness asked of Trips over `/internal` with a `services` realm token), cars listed with photos through the Ingress
  to S3Mock.
- A whole trip through the Ingress: search with dates, card, hold, booking, check-in and check-out with eight photos
  each, chat with a photo, both reviews published.
- Support: a host's case about a car (Support asks the catalog over `/internal`), the renter's case about the trip,
  an agent's reply, the supervisor's audit log.
- Notifications sent 15 emails to the cluster's smtp4dev (welcomes, booking, trip, review and support emails).
- Gateway: an unknown path 404, `/internal` 404, a forged token 401.
- End state: no open event publications in any of the seven databases, no consumer lag, 36 Kafka topics.

Not run on the cluster: the account flow (it reads the side-by-side databases and mailbox directly; it passed on
Compose in step 11 with the same images).

## How to run

`deploy/k8s/README.md`. For monitoring Marko asked for k9s: installed with Homebrew, kubeconfig context
`carsharing-k3s` (namespace `carsharing`) in `~/.kube/config`.
