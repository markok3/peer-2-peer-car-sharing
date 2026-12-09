# Migration step 12, Kubernetes v5: the Kubernetes setup in its own GitOps repository

Follows `migration-step-12-kubernetes-v4-argocd-and-monitoring.md` (Argo CD and Prometheus + Grafana, planned while
the charts still lived in `deploy/k8s`). Marko, 2026-12-09, during that work: "take control of my git and separate
them", after asking whether everything Kubernetes should sit in one repository and what the best practice is.

## Decision

The charts, the environments' values and the Argo CD Applications move out of the backend into a fourth repository,
**`peer-2-peer-car-sharing-gitops`** (private, `github.com/markok3/peer-2-peer-car-sharing-gitops`, local checkout
`C:\Users\marko\IdeaProjects\peer-2-peer-car-sharing-gitops`). The three code repositories (backend, web app, staff
console) keep code and image builds only.

Why (the usual Argo CD layout, a "config repository"):

- **A deploy is its own commit.** Changing an image tag or a value doesn't mix with code commits; the gitops history
  reads as a log of what ran in the cluster.
- **Least access.** Argo CD's read-only token sees only the setup, not the source code.
- **One place for every deployable.** The web app's and the staff console's charts were already in the backend; now
  all three apps' charts sit next to each other, with nothing implying they belong to the backend.
- **Environments side by side.** `environments/local/` now; `environments/prod/` later with the same charts.
- **Later, CI** in each code repository builds a versioned image and commits the new tag here; Argo CD rolls it out.

**No Spring Cloud Config Server.** Configuration is Helm values and Secrets in this repository, applied by Argo CD;
a Config Server would be a second place doing the same thing, and one more service to run.

## How it was split

- `git subtree split --prefix=deploy/k8s main` kept the 14 commits that built the charts (step 2 to step 12 v3); the
  new repository starts from them, so `git log` still shows why each chart looks the way it does.
- One commit then laid it out as a config repository:

```
charts/                 carsharing-common (library), carsharing-platform, gateway, trips, media, notifications,
                        community, support, catalog, accounts, frontend, staff, carsharing-monitoring (step 12 v4)
environments/local/     values.yaml (was deploy/k8s/values-local.yaml), kube-prometheus-stack.yaml, argocd.yaml
argocd/                 root-app.yaml (the root Application), apps/ (app of apps: one Application per release)
scripts/                local-cluster.sh, local-secrets.sh, install-monitoring.sh, install-argocd.sh
local-secrets/          your provider keys (ignored by Git)
```

- The scripts find what stays in the backend through `BACKEND_DIR` (default `../peer-2-peer-car-sharing`): the
  Keycloak realm files (`deploy/compose/keycloak/realms`, which Docker Compose uses too) and `.env.local` (provider
  keys). The chart dependencies (`file://../carsharing-common`) didn't change.
- The backend lost `deploy/k8s` (its history stays in the backend's Git history as well); README, CONVENTIONS.md,
  `scripts/keycloak-staff-app.sh` and `.gitignore` point at the new repository. The web app's and the staff console's
  Dockerfiles and READMEs say where their charts are now. Earlier step-12 documents still say `deploy/k8s`: they
  describe how it was then.

## Argo CD with the new repository

Everything planned in v4 applies, with the gitops repository as the source:

- The root Application `carsharing-apps` (`argocd/root-app.yaml`) deploys `argocd/apps` from GitHub `main`; that chart
  makes the Applications `carsharing-platform`, the seven services, `gateway`, `frontend`, `staff`,
  `carsharing-monitoring` and `kube-prometheus-stack` (upstream chart plus `$values` from this repository).
- Read access: a fine-grained GitHub token for this repository only (*Contents: read-only*), stored by Marko as the
  Secret `argocd/repo-carsharing-gitops` (README of the gitops repository, "Argo CD").
- **Argo CD only sees what is pushed.** Changes are committed and merged locally and never pushed automatically. Until Marko pushes the
  gitops repository's `main`, the root Application shows that the repository is empty or unreachable; nothing in the
  cluster changes.
- Sync is manual (`autoSync: false` in `argocd/apps/values.yaml`) until the first sync is clean; then `autoSync: true`.

## Images

Unchanged: `./mvnw -DskipTests package jib:dockerBuild` in the backend, `docker build` in the web app and staff
repositories, then import into the k3s node and `kubectl -n carsharing rollout restart deploy/<name>`. The tag is
`latest`, so Argo CD sees no change in Git; a versioned `global.imageTag` (or per chart `image.tag`) committed here is
the GitOps way, which CI will do in production.
