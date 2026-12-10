# Migration step 12, v9: the app on Google Cloud (GKE)

Status: built on 2026-12-10. Earlier iterations: `migration-step-12-kubernetes-v1.md` ... `-v8-tracing-and-logs.md`.
The Kubernetes setup lives in the gitops repository (`peer-2-peer-car-sharing-gitops`, step 12 v5); this document is
the design and the record of how the cloud cluster was built.

## Goal

The same app that runs on the local k3s cluster, on a real cloud cluster reachable from the internet over HTTPS, without
a domain yet (a `.mk` domain may come later), deployed the same way: Argo CD reading the gitops repository.

## Decisions

| # | Decision | Why |
|---|---|---|
| G1 | **GKE Standard**, one **zonal** cluster `carsharing` in `europe-west1-b`, project `p2p-carsharing-1213` | europe-west1 is the cheapest EU region; one zonal cluster per billing account has its management fee waived (free tier). Autopilot would bill per pod request and hide the nodes we size ourselves. |
| G2 | **2 × e2-standard-4** (4 vCPU, 16 GB each), node autoscaling 2 to 3, 50 GB pd-balanced boot disks, surge upgrades 1 at a time | The app needs ~6.5 GB, monitoring and Argo CD ~1.5 GB more, plus second pods of the busy deployables. The free trial allows 12 vCPUs in all regions, so 3 nodes is the ceiling (2 nodes + 1 surge node during upgrades fits). |
| G3 | Postgres, Kafka, Keycloak and Redis **stay in the cluster** (one pod each, on GKE persistent disks) | The cheapest working start. Cloud SQL, Memorystore and a managed Kafka would each cost about as much as a node. Moving them out is a later step (see "Later"). |
| G4 | **Traefik** (chart 43, Traefik v3.8) instead of ingress-nginx, a LoadBalancer on the reserved **static IP 35.241.232.189** | ingress-nginx was retired upstream in March 2026 (no more security fixes). Traefik is what k3s runs locally, so the charts' Ingresses behave the same. The static IP keeps the nip.io names stable. |
| G5 | Hosts on **nip.io**: `https://carsharing.35-241-232-189.nip.io` (web app, `/api`, `/ws`, Keycloak under `/auth`) and `https://staff.35-241-232-189.nip.io` (staff console) | No domain yet. Keycloak stays under the app's origin (`/auth`) as designed in step 12 v2 (one origin, no CORS, the tokens' issuer is `<appPublicUrl>/auth`), so there is no separate auth host. |
| G6 | **cert-manager** with a Let's Encrypt `ClusterIssuer` (HTTP-01 through Traefik) | Real certificates; renewed by itself. Caveat: nip.io is not on the Public Suffix List, so all its users share Let's Encrypt's 50 certificates a week; if an order is ever refused, the same IP works under `sslip.io`. |
| G7 | **Sealed Secrets** for every Secret, in Git | Marko's choice over the local script: the cluster's state is entirely in Git. `scripts/gcp-seal-secrets.sh` seals from the backend's `.env.local`; only the cluster's controller can decrypt. |
| G8 | Its own **Argo CD** on the cluster, its own root Application (`argocd/root-app-gcp.yaml`) reading the same repository and chart (`argocd/apps` with `values-gcp.yaml` on top) | One repository, two environments (`environments/local`, `environments/gcp`). Auto-sync is on for the cloud (a push is the deploy); prune stays off. |
| G9 | Cluster add-ons as Argo CD Applications too (`extraApplications`: Traefik, cert-manager, Sealed Secrets, the ClusterIssuer, the SealedSecrets) | Nothing on the cluster is installed by hand except Argo CD itself and two bootstrap objects (below). |
| G10 | **2+ pods** with an HPA on CPU for the gateway (2 to 4) and Trips (2 to 3), 2 pods of the web app, topology spread over nodes for every deployable, PodDisruptionBudgets | A node upgrade or loss never takes the way in or booking down. Trips' scheduled jobs already hold ShedLock locks (step 3), so two pods are safe. GKE ships the metrics-server the HPA needs. |
| G11 | **Grafana and Argo CD are not public** (`kubectl port-forward`) | Fewer things on the internet to secure; neither has SSO yet. |
| G12 | **Photos on Cloud Storage** through its S3-compatible XML API with an HMAC key | Media already speaks S3 (AWS SDK v2, path-style, custom endpoint) to S3Mock locally, so only configuration changes. See "Media on Cloud Storage". |
| G13 | **Keycloak image with the login theme** in Artifact Registry (`images/keycloak/Dockerfile`) | Locally the theme jar is a hostPath on the k3s node; a cloud node has no such file. The README's production list already asked for this image. |
| G14 | The **web app image is the same** as locally | Its `NEXT_PUBLIC_*` values (Maps key, Stripe publishable key) don't contain the host; the host-dependent settings (`AUTH_URL`, `KEYCLOAK_URL`) are run-time env from `global.appPublicUrl`. No separate build. |

## What changed in the gitops repository

- `charts/carsharing-common` 0.5.0, `_scaling.tpl`: `global.topologySpread`, `autoscaling.*` (HPA, replicas left to it),
  a PodDisruptionBudget when more than one pod. Every deployable chart has `templates/scaling.yaml`; the web app and
  staff console use the spread too. All off by default: the local cluster renders as before.
- `charts/carsharing-platform`: `ingress.tls` and `ingress.annotations` (Secret `carsharing-tls`),
  `keycloak.adminExistingSecret`, Kafka's `fsGroup: 1000` (a new cloud disk is root's; Kafka runs as uid 1000) and
  `kafka.logDirSubPath` (`logs` on GKE: a new ext4 disk has `lost+found` at its root, which Kafka refuses as a log
  folder; locally empty, so the k3s volume keeps its data where it is).
- `charts/staff`: the same `ingress.tls` / `ingress.annotations` (Secret `staff-tls`).
- `argocd/apps`: `extraApplications` (an upstream chart with our values file, or a folder of manifests), `values-gcp.yaml`.
- `environments/gcp/`: `values.yaml`, `images.yaml`, `traefik.yaml`, `cert-manager.yaml`, `sealed-secrets.yaml`,
  `argocd.yaml`, `kube-prometheus-stack.yaml`, `cluster-issuers/`, `sealed-secrets/`.
- `images/keycloak/Dockerfile`, `scripts/gcp-seal-secrets.sh`.

## Media on Cloud Storage

Bucket `gs://p2p-carsharing-1213-media` (europe-west1, uniform bucket-level access). The service's configuration:

| Setting | Value |
|---|---|
| `MEDIA_S3_ENDPOINT`, `MEDIA_S3_PUBLIC_ENDPOINT` | `https://storage.googleapis.com` |
| `MEDIA_S3_REGION` | `auto` |
| `MEDIA_S3_PATH_STYLE` | `true` |
| `MEDIA_BUCKET` | `p2p-carsharing-1213-media` |
| `MEDIA_PUBLIC_BASE_URL` | `https://storage.googleapis.com/p2p-carsharing-1213-media` (from `global.s3PublicUrl`) |
| `MEDIA_S3_ACCESS_KEY_ID` / `_SECRET_ACCESS_KEY` | HMAC key of the service account `carsharing-media` (Storage Object Admin on the bucket only), SealedSecret `media-local` |

Access follows the key layout (`StorageKeys`): the **managed folder `public/`** is readable by `allUsers` (the public
variants, permanent URLs); `uploads/`, `masters/` and `private/` stay private and are reached only through presigned
URLs (SigV4, which Cloud Storage's XML API accepts with HMAC keys). A lifecycle rule deletes `uploads/` after a day.
CORS on the bucket lets the two app origins `PUT` (presigned uploads straight from the browser) and `GET`.

## Secrets

| Secret (namespace carsharing) | Read by | From `.env.local` |
|---|---|---|
| `ghcr-pull` | every pod (registry login) | `GHCR_USERNAME`, `GHCR_PULL_TOKEN` |
| `trips-local` | Trips | `PAYMENTS_GATEWAY`, `BALANCES_PAYOUT_COUNTRY`, `STRIPE_SECRET_KEY`, `GCP_STRIPE_WEBHOOK_SECRET`, `GCP_STRIPE_ACCOUNTS_WEBHOOK_SECRET` |
| `notifications-local`, `accounts-local` | Notifications, Accounts | Twilio keys, as locally |
| `media-local` | Media | `GCP_MEDIA_HMAC_ACCESS_ID`, `GCP_MEDIA_HMAC_SECRET` |
| `frontend-gcp`, `staff-gcp` | the web app, the staff console (`existingSecret`) | `GCP_FRONTEND_AUTH_SECRET`, `GCP_STAFF_AUTH_SECRET` (the Keycloak client secrets are the realm files') |
| `keycloak-admin` | Keycloak (first start) | `GCP_KEYCLOAK_ADMIN_PASSWORD` |

Not sealed, made by hand once: Argo CD's repository deploy key (`argocd/repo-carsharing-gitops`, copied from the local
cluster) and Grafana's generated admin password (`monitoring/grafana-admin`), as on the local cluster.

Known shortcuts (acceptable for a demo, fix before real users): the database passwords and the Keycloak client secrets
are still the development values from the charts and realm files (Postgres is not reachable from outside the cluster;
the client secrets are only usable with Keycloak's own login); Keycloak runs `start-dev`.

## Stripe and Google Maps

- Stripe (test mode): two endpoints for the cloud host, made with the API. Snapshot events to
  `/api/v1/webhooks/payments` (the six events of payments v3, section 5), thin events (v2 event destination) to
  `/api/v1/webhooks/payout-accounts`. Their signing secrets are `GCP_STRIPE_*` in `.env.local`, sealed into `trips-local`.
  Local development keeps `stripe listen`.
- Google Maps: the key (project `gmp-demo-project-587068747`) is restricted by API but not by HTTP referrer, so it works
  on the new host unchanged. Restricting it to the referrers `https://carsharing.35-241-232-189.nip.io/*`,
  `http://localhost:*/*` is recommended.

## How it was built (the order matters)

1. Free trial and billing account (Marko, card), project `p2p-carsharing-1213` linked to it; APIs: Kubernetes Engine,
   Compute Engine, Cloud Storage, Artifact Registry.
2. `gcloud container clusters create carsharing --zone europe-west1-b --release-channel regular --machine-type e2-standard-4
   --num-nodes 2 --enable-autoscaling --min-nodes 2 --max-nodes 3 --disk-type pd-balanced --disk-size 50
   --logging=SYSTEM --monitoring=SYSTEM --max-surge-upgrade 1 --max-unavailable-upgrade 0`; kube context renamed
   `gke-carsharing` (kept out of `current-context`, so a bare `kubectl` never reaches the cloud by accident).
3. `gcloud compute addresses create carsharing-ingress --region europe-west1` (35.241.232.189); Artifact Registry
   repository `carsharing` (europe-west1); the bucket, its CORS, lifecycle, managed folder `public/`, the service
   account `carsharing-media` and its HMAC key; Artifact Registry reader for the nodes' service account.
4. The Keycloak image: `docker build -f images/keycloak/Dockerfile ... && docker push` (tag `26.8-theme1`).
5. Argo CD with Helm (`environments/gcp/argocd.yaml`), the deploy key Secret, namespace `carsharing` with the
   `keycloak-realms` ConfigMap (Keycloak imports it on first start), `monitoring/grafana-admin`, then
   `kubectl apply -f argocd/root-app-gcp.yaml`. Everything else came from Git.
6. Once the Sealed Secrets controller ran: `scripts/gcp-seal-secrets.sh`, commit, push.
7. Fixes found on the way: Traefik chart 43's schema (`service.spec.type`, `ports.web.http.redirections`, `accessLog`),
   Kafka's `fsGroup`, then its log folder (`kafka.logDirSubPath`). Kafka is a StatefulSet with `OnDelete`-like
   behaviour after a failed start: `kubectl delete pod kafka-0` to pick up a changed spec.
8. Stripe's two endpoints (section "Stripe and Google Maps"), sealed into `trips-local`.
9. The demo logins (next section).

## Demo data and logins

The realm files' users come with known passwords, and the cluster is on the internet:

- **Staff:** `admin@example.com`'s password `admin` was replaced through Keycloak's admin API with a generated one,
  kept as `GCP_STAFF_ADMIN_PASSWORD` in `.env.local` (the realm file still says `admin`, which only a fresh import
  would bring back). The master realm's admin has `GCP_KEYCLOAK_ADMIN_PASSWORD`.
- **Renter and host demo accounts** (`bo.renter@example.com`, `ana.host@example.com`) keep their demo passwords: they
  are test-mode accounts with no real money or data.
- **The demo host's onboarding** differs from local: the cloud runs `PHONE_VERIFICATION_PROVIDER=twilio` (the fixed
  code `000000` does not work) and `PAYMENTS_GATEWAY=stripe` (the payout account needs Stripe's test onboarding, done
  by hand in the browser). So `scripts/seed-demo.sh` stops at the phone step. The host's verified phone number was set
  once in `hosts.host_accounts` by SQL (`updated_by = 'SYSTEM:gke-bootstrap'`, the number the local Ana confirmed
  with Twilio); that published no `HostContactDetailsChanged`, so Notifications has no mobile number for her until
  she changes it in Settings. A real host verifies by SMS.

## Cost (europe-west1, on-demand, paid from the $300 / 90 days trial credit)

| Item | Per month |
|---|---|
| 2 × e2-standard-4 (~$0.147/h each) | ~$215 (a third node while the autoscaler wants it: +$107) |
| GKE cluster fee ($0.10/h) | $0 (free tier: one zonal cluster) |
| Persistent disks (2 × 50 GB boot + ~9 GB volumes, pd-balanced) | ~$12 |
| Network load balancer (Traefik's forwarding rule) + the static IP | ~$20 |
| Cloud Storage, Artifact Registry, egress at demo traffic | ~$1 to 5 |
| **Total** | **~$250**: the credit lasts about 5 weeks with the nodes always on |

### Scale to zero when not in use

```bash
# autoscaling off first (with it on, the pending pods would make the autoscaler add nodes straight back), then 0 nodes
# (pods stop; disks, data and the IP stay)
gcloud container clusters update carsharing --zone europe-west1-b --node-pool default-pool --no-enable-autoscaling
gcloud container clusters resize carsharing --zone europe-west1-b --node-pool default-pool --num-nodes 0
# back (about 5 minutes; Argo CD and the app come back by themselves), then autoscaling on again
gcloud container clusters resize carsharing --zone europe-west1-b --node-pool default-pool --num-nodes 2
gcloud container clusters update carsharing --zone europe-west1-b --node-pool default-pool \
  --enable-autoscaling --min-nodes 2 --max-nodes 3
```

At 0 nodes only the disks, the load balancer and the IP cost money: about $1 a day. Deleting the cluster
(`gcloud container clusters delete carsharing --zone europe-west1-b`) stops that too but loses the databases' disks.

## Later

- A domain (`.mk`): `global.appPublicUrl`, `staffPublicUrl`, `ingress.host`, the bucket's CORS, the Stripe endpoints, then
  Keycloak's redirect URIs (realm files are read on first import only: change them in the admin console or re-import).
- CI bumps `environments/gcp/images.yaml` too (today only `environments/local/images.yaml`).
- Managed data: Cloud SQL (Postgres, backups), Memorystore (Redis), Kafka with three brokers (Strimzi) or Managed Kafka.
- Keycloak in production mode (`start`, its own build), real client secrets, rotating database passwords.
- Staff console behind an IP allow-list or IAP; Argo CD and Grafana logins through Keycloak.
- Spot VMs for a cheaper second node pool for stateless pods.
