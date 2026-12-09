# Migration step 12, Kubernetes v4: Argo CD (GitOps) and Prometheus + Grafana

Follows `migration-step-12-kubernetes-v3-staff-console.md` (the staff console in the cluster).
Marko, 2026-12-09: add Argo CD for GitOps and Prometheus + Grafana (kube-prometheus-stack) with dashboards for the
Spring services (Actuator/Micrometer, Resilience4j circuit breakers, the gateway's Redis rate limits, Kafka lag), on
the local k3s cluster, both UIs through the Ingress.

This file is the plan, written before the work; "As built" at the end records what changed on the way.

## 1. Memory first

Measured on Marko's PC (mk3), 2026-12-09, before installing anything:

| Where | Size | In use | Notes |
|---|---|---|---|
| Windows | 31 GB | ~25 GB, 6.4 GB free | no paging to speak of (2 pages/s), commit 40 of 65 GB |
| Docker's WSL VM | 15.5 GB (WSL default: half the RAM, no `.wslconfig`) | 7.2 GB, 7.9 GB available | no memory pressure (PSI 0) |
| k3s container `carsharing-k3s` | **8 GB limit** (`docker run --memory 8g`) | 6.2 GB anonymous + page cache = at the limit | metrics-server is off (`--disable metrics-server`), so `kubectl top` has nothing |

Argo CD (~450 MB) and the monitoring stack (~1 GB) do fit on the PC and in the WSL VM, but **not inside the 8 GB
container**: the JVMs would be OOM-killed. So the container's limit goes to **11 GB** (`docker update --memory 11g
--memory-swap 22g carsharing-k3s`, live, no restart). `.wslconfig` can stay as it is: 11 GB for the cluster plus the
other containers (Postgres, Redis, smtp4dev: ~200 MB) stays under the VM's 15.5 GB. The README's `docker run` gets
`--memory 11g` for the next cluster made from scratch.

Budget, limits as set in the values files:

| Component | Request | Limit |
|---|---|---|
| Prometheus (30 s scrapes, 3 days, 2 GB volume) | 300 Mi | 900 Mi |
| Grafana (with the dashboard sidecar) | 150 Mi | 300 Mi |
| Prometheus operator, kube-state-metrics, node-exporter | 3 × 32-64 Mi | 3 × 128 Mi |
| Kafka exporter | 16 Mi | 64 Mi |
| Argo CD: application controller, repo server, server, Redis | ~350 Mi | ~900 Mi |
| **Together** | **~1 GB** | **~2.4 GB** |

Left out to save memory: Alertmanager, Argo CD's Dex, notifications controller and ApplicationSet controller.

## 2. Metrics from the Spring services

Today the services have Actuator and Micrometer (the OpenTelemetry starter brings `spring-boot-starter-micrometer-metrics`)
but nothing Prometheus can scrape.

- `io.micrometer:micrometer-registry-prometheus` in `shared-lib/platform` (every service) and in `gateway`; the gateway
  also gets `resilience4j-micrometer` (optional in Spring Cloud CircuitBreaker, so its breakers have no metrics without
  it; the services' `resilience4j-spring-boot4` already brings it).
- `management.endpoints.web.exposure.include` gets `prometheus` in each `application.yml`.
- `SecurityConfig` (platform) permits `/actuator/prometheus`. Like `/actuator/circuitbreakers` it is not public: the
  gateway never routes `/actuator`, and the Ingress sends `/actuator` to the web app, so only the cluster network
  reaches it. The gateway already permits everything and decides no roles.
- Latency histograms with a few fixed buckets (`management.metrics.distribution.slo.http.server.requests`: 25 ms to
  10 s), so p95 per route is a Prometheus query without thousands of buckets.
- The gateway's route metrics (`spring.cloud.gateway.server.webflux.metrics.enabled: true`):
  `spring_cloud_gateway_requests_seconds_count{routeId, httpStatusCode}`. A **rate limit hit is a 429** on a route;
  the Redis limiter has no metric of its own, so the dashboard counts 429s per route.
- Common tag `application` = `spring.application.name`, so a panel can group by service outside Kubernetes too.

## 3. Prometheus and Grafana (`kube-prometheus-stack`)

- Chart `prometheus-community/kube-prometheus-stack` (94.x), release `kube-prometheus-stack`, namespace `monitoring`,
  values `deploy/k8s/monitoring/kube-prometheus-stack-values.yaml`. k3s runs the control plane inside one process, so
  the scrapes of etcd, the scheduler, the controller manager and kube-proxy are off (they would only show as down);
  the kubelet and cAdvisor (container memory and CPU, what `kubectl top` would show) stay.
- Prometheus picks up every `ServiceMonitor` in the cluster (`serviceMonitorSelectorNilUsesHelmValues: false`).
- Grafana on **http://grafana.localhost:8070** (Traefik Ingress, same as `staff.localhost`). The admin password is
  generated on first install into the Secret `monitoring/grafana-admin` (never in Git); Prometheus is its data source,
  and the dashboard sidecar loads every ConfigMap labelled `grafana_dashboard: "1"`.
- New chart **`deploy/k8s/carsharing-monitoring`** (ours, in Git, installable by Helm or Argo CD):
  - a `ServiceMonitor` for the gateway and the seven services (`/actuator/prometheus` on port `http`, every 30 s);
  - the Kafka exporter (`danielqsj/kafka-exporter`) against `kafka.carsharing:9092`, with its `ServiceMonitor`:
    `kafka_consumergroup_lag{consumergroup, topic, partition}` is the real consumer lag per group;
  - the dashboards as JSON files (`dashboards/*.json`) in ConfigMaps, folder "Carsharing":
    - **Spring services**: per service (a variable): up, requests per second, 5xx share, p95 latency per route, JVM
      heap used against max, GC pauses, CPU, Hikari connections in use and waiting, container memory against limit;
    - **Gateway**: requests per route and status, 429s per route (rate limits), p95 per route, circuit breaker state
      per route, calls not permitted;
    - **Circuit breakers**: every Resilience4j breaker in every service (state, failure rate, slow calls, not permitted);
    - **Kafka**: consumer lag per group and topic, messages in per topic, the services' listener throughput.

## 4. Argo CD

- Chart `argo/argo-cd` (10.x, Argo CD 3.6), release `argocd`, namespace `argocd`, values
  `deploy/k8s/argocd/argocd-values.yaml`: `server.insecure` (Traefik is the way in, plain HTTP locally like the app),
  Ingress **http://argocd.localhost:8070**. The first admin password is Argo CD's own `argocd-initial-admin-secret`.
- **The repository** is the private `github.com/markok3/peer-2-peer-car-sharing`. Argo CD reads it with a fine-grained
  GitHub token Marko creates (this repository only, *Contents: read-only*) and stores himself as the Secret
  `argocd/repo-carsharing` (label `argocd.argoproj.io/secret-type: repository`). Never in Git.
- **What it manages**: chart `deploy/k8s/argocd/apps` (app of apps) renders one `Application` per release, with the
  same release names as `local-cluster.sh`, so Argo CD takes over the existing resources instead of making new ones:
  `carsharing-platform` (with `keycloak.themeJarHostPath` as a parameter), `trips`, `media`, `notifications`,
  `community`, `support`, `catalog`, `accounts`, `gateway`, `frontend`, `staff`, `carsharing-monitoring` and
  `kube-prometheus-stack` (two sources: the upstream chart and our values file from Git). Each passes
  `deploy/k8s/values-local.yaml` like the script does. The root `Application` `carsharing-apps` points at that chart.
- **Sync is manual to begin with** (`autoSync: false` in the apps chart's values). Argo CD shows every difference
  between Git and the cluster (OutOfSync) and changes nothing until someone presses Sync. Once Git and the cluster
  agree, `autoSync: true` turns on automatic sync with self-heal; prune stays off so a forgotten file never deletes a
  database.
- **Provider keys stay out of Git, also with Argo CD.** Today `local-secrets.sh` writes them to values files Helm adds
  on the command line; Argo CD renders from Git only and would drop them. So each deployable also reads an optional
  Secret **`<name>-local`** last (`envFrom`, `optional: true`, in `carsharing-common`), and `local-secrets.sh --apply`
  writes the same keys into those Secrets with `kubectl`. Helm and Argo CD never own them, so a sync never removes them.

### Argo CD sees only what is pushed

Argo CD reads GitHub, not this PC. Changes are committed and merged locally but never pushed automatically; **a change reaches the cluster
through Argo CD only after Marko pushes `main`**. Until then the new paths (`deploy/k8s/argocd/apps`,
`carsharing-monitoring`, the monitoring values) don't exist on GitHub, and those applications show "path not found".
That is why this step installs everything with Helm from the working copy first, and Argo CD takes over after the push.

### Images are still built here

Argo CD deploys manifests, not code. The images are still `carsharing/<name>:latest`, built locally and imported into
the node (README). A new image with the same tag changes no manifest, so after an import the deployment needs
`kubectl -n carsharing rollout restart deploy/<name>` (or a new `global.imageTag`, which Argo CD would roll out).
Production would push versioned images from CI and let CI bump the tag in Git (Argo CD Image Updater or a PR).

## 5. Files

| Where | What |
|---|---|
| `shared-lib/platform/pom.xml`, `gateway/pom.xml` | Prometheus registry; Resilience4j metrics for the gateway |
| `*/application.yml` (gateway and seven services) | `prometheus` endpoint, SLO buckets, `application` tag; gateway route metrics |
| `SecurityConfig` (platform) | `/actuator/prometheus` permitted (cluster network only) |
| `deploy/k8s/carsharing-common/templates/_deployment.tpl` | optional Secret `<name>-local` |
| `deploy/k8s/local-secrets.sh` | `--apply`: the keys as `<chart>-local` Secrets |
| `deploy/k8s/monitoring/` | kube-prometheus-stack values, `install.sh` |
| `deploy/k8s/carsharing-monitoring/` | ServiceMonitors, Kafka exporter, dashboards |
| `deploy/k8s/argocd/` | Argo CD values, `install.sh`, the apps chart (app of apps) |
| `deploy/k8s/README.md`, `CONVENTIONS.md` | how to run it |

## 6. Not in this step

Alertmanager and alert rules for the app, Loki/Tempo next to Prometheus (Grafana LGTM stays available, off),
Argo CD SSO with Keycloak, Sealed Secrets or External Secrets, image builds from CI.
