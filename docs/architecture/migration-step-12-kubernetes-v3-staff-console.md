# Migration step 12, Kubernetes v3: the staff console in the cluster

Follows `migration-step-12-kubernetes-v2-frontend-one-address.md` (the web app in the cluster on one address).
Marko, 2026-12-09: give the staff console its own chart so the cluster runs everything; the three repositories
(backend, web app, staff console) stay separate.

## What was built

| Where | What |
|---|---|
| staff repo `Dockerfile`, `.dockerignore` | image `carsharing/staff`: Next.js standalone server on 3001, nothing about the cluster built in |
| staff repo `src/lib/api/httpClient.ts` | the API address is a run-time setting, `API_INTERNAL_BASE_URL` (every call runs on the server); `NEXT_PUBLIC_API_BASE_URL` stays the fallback for `next dev` |
| staff repo `next.config.ts` | `output: "standalone"` when `NEXT_OUTPUT=standalone` (the image build only) |
| `deploy/k8s/staff` | Deployment, Service, Secret (dev `AUTH_SECRET`, `KEYCLOAK_STAFF_CLIENT_SECRET`), Ingress on the host of `global.staffPublicUrl` |
| `deploy/k8s/values-local.yaml` | `global.staffPublicUrl: http://staff.localhost:8070` |
| `carsharing-platform` | Keycloak gets `CARSHARING_STAFF_APP_URL`, the shared ConfigMap `STAFF_APP_URL` (links in Notifications' emails) |
| `staff-realm.json` | the client `carsharing-web` redirects to `${CARSHARING_STAFF_APP_URL:http://localhost:3001}` (Compose unchanged) |
| `scripts/keycloak-staff-app.sh` | `KEYCLOAK_EXEC` so it also updates the cluster's Keycloak, which imported the realm before |
| `deploy/k8s/local-cluster.sh` | installs the chart after the web app (`STAFF=false` leaves it out) |

## Why its own host, not a path

- **Cookies.** Auth.js keeps its session in cookies per host. Under `/staff` on the web app's address the two apps
  would share a cookie jar; the console already names its cookies `carsharing-staff`, but a separate host keeps them
  apart by construction, the same as production.
- **Locking it down.** Production puts the console on `staff.<domain>` behind an IP allow-list or VPN (support v3). That
  is a property of its own Ingress, which a path on the shared Ingress can't have.
- **No change to the app.** A path would need Next.js `basePath`, built into the image and every link.

The host rule is more specific than the platform Ingress's path rules on any host, so every path on
`staff.localhost` (its own `/api/auth` included) reaches the console. The browser never calls the API from the
console: server actions call the gateway inside the cluster, so no CORS change was needed.

`*.localhost` resolves to this machine in Chrome, Edge and Firefox. Safari needs `127.0.0.1 staff.localhost` in
`/etc/hosts`.

## Checked (local k3s, 2026-12-09)

- `http://staff.localhost:8070` redirects to the staff login (the login theme, `<appPublicUrl>/auth/realms/staff`),
  `admin@example.com` / `admin` comes back logged in; Cases (stats), Accounts (search) and Cars load from the gateway;
  logging out ends at the login again.

## Found on the way

- `helm upgrade carsharing-platform` without `--set keycloak.themeJarHostPath=...` restarts Keycloak without the login
  theme (the value was given on the command line, not in a values file). The README and CONVENTIONS.md now say so; moving
  it into `values-local.yaml` would tie that file to the k3s node's path, so it stays a flag.
- The 8 GB node runs close to full (about 6.4 GB). Several JVMs restarting at once push the load past what the probes
  allow, and the kubelet restarts more of them; they settle after a few minutes. More memory for the node, or
  `local-cluster.sh` one service at a time, avoids the cascade.

## Not done

- Production values (`values-prod.yaml`), the allow-list on the staff Ingress, TLS.
