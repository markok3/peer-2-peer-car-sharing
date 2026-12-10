# Migration step 12, Kubernetes v7: CI/CD with release-please, GitHub Container Registry and the GitOps repository

Follows `migration-step-12-kubernetes-v5-gitops-repository.md` ("later, CI in each code repository builds a versioned
image and commits the new tag here") and v6. Until now every image was built by hand (`jib:dockerBuild`,
`docker build`), tagged `latest`, imported into the k3s node and rolled out with `kubectl rollout restart`; Git never
said which version ran. Marko, 2026-12-10, after agreeing on the design in the project chat: "go ahead implement it
and lets configure also a repo for the docker images".

## Decision

```
code repository (main)                         GitHub Container Registry            GitOps repository
  push ─► CI: commit messages, build             ghcr.io/markok3/carsharing-<name>     environments/local/images.yaml
  push ─► release-please: Release PR             :<version>                            global.imageTags.<name>:
  merge Release PR ─► tags trips-v1.5.0          :<version>-<short sha>  ◄── image ──     <version>-<short sha>
                   ─► image of what changed  ─────────────────────────────────────────►  commit (deploy key)
                                                                                         Argo CD: OutOfSync ─► Sync
```

- **GitHub Actions in each code repository**, two workflows:
  - `ci.yml` on pull requests and pushes to `main`: the commit messages (commitlint) and the build. Backend
    `./mvnw -DskipTests verify` (every module: MapStruct, Lombok, the Modulith structure compile); web app and staff
    console `npm ci`, `npm run lint`, `npm run build` (Next.js type-checks). No tests: the project has none.
  - `release.yml` on pushes to `main` (and by hand): release-please, then the images of what was released, then the
    GitOps commit.
- **Semantic versions from Conventional Commits, release-please in manifest mode.** `feat` is a minor, `fix` and
  `perf` a patch, `!` or a `BREAKING CHANGE:` footer a major; `docs`, `chore`, `refactor`, `build`, `ci`, `style` and
  `test` release nothing. release-please keeps one Release PR per repository open with the next version and changelog
  of each component that has releasable commits; merging it tags them. Nothing is released until Marko merges that PR.
  - **Backend: one component per deployable and per library** (`release-please-config.json`): `gateway`,
    `services/trips`, `services/media`, `services/notifications`, `services/community`, `services/support`,
    `services/catalog`, `services/accounts`, `shared-lib` (kernel and platform) and `contracts` (the event jars). A
    commit belongs to every component whose folder it touches. Tags `trips-v1.5.0`, `shared-lib-v1.2.0`, ...; each
    component has its own `CHANGELOG.md` and `version.txt` (release type `simple`).
  - **Versions are not in the poms.** Every module keeps the parent's `0.0.1-SNAPSHOT`: no jar is published, the
    libraries are built into each image from the same commit, and per-module Maven versions would mean rewriting every
    internal dependency. The version lives in `version.txt` and `.release-please-manifest.json`, and in the image tag.
  - **Web app and staff console: one component each** (release type `node`: `package.json` and `package-lock.json`),
    tags `frontend-v1.4.0`, `staff-v1.1.0`.
  - **Every component starts at 1.0.0** (the app runs end to end). `bootstrap-sha` is each repository's `main` before
    this change, so the first Release PR lists only the commits after it. Older commits aren't Conventional Commits
    and would be ignored anyway.
- **Images only for what was released**, built from the commit release-please tagged:
  - Backend: **Jib, as before** (no Dockerfiles; the coordinator's note said "existing Dockerfiles", but the backend has
    none, Jib is what step 2 chose and what the poms configure). `./mvnw -pl services/trips -am package jib:build` with
    `-Djib.to.image`, `-Djib.to.tags` and `-Djib.container.labels`, so the poms don't change and local
    `jib:dockerBuild` still makes `carsharing/<name>` for Compose. Jib pushes without a Docker daemon.
  - Web app and staff console: their **Dockerfiles** with `docker/build-push-action` (GitHub Actions cache). The web
    app's `NEXT_PUBLIC_*` build arguments come from the repository's Actions **variables** (Maps key, Map ID, Stripe
    publishable key: public values, not secrets); one that is not set keeps the Dockerfile's default.
  - **The JVM memory flags are unchanged:** they are not in the image. The charts set
    `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=<jvm.maxRamPercentage>` (default 60, Media 50), whichever tool built it.
- **A library release rebuilds its dependents.** release-please can't make a library change release the services
  (no "additional paths" option; its Maven workspace plugin needs a version per pom). So when `shared-lib` or
  `contracts` is released, `.github/scripts/plan-images.sh` finds every deployable whose `pom.xml` depends on one of
  that folder's jars (shared-lib: the seven services, not the gateway; contracts: whoever uses an event jar) and
  rebuilds it **at its own current version** from the release commit. Its tag still changes (`1.5.0-<new sha>`), so
  Argo CD rolls it out. The Release PR is one PR for all components, so every component with releasable changes is
  released in the same commit and a rebuilt service contains no unreleased `feat` or `fix`.
- **Image names and tags (GitHub Container Registry, "the repository for the images"):**
  `ghcr.io/markok3/carsharing-<name>` for `gateway`, `trips`, `media`, `notifications`, `community`, `support`,
  `catalog`, `accounts`, `frontend`, `staff`. Each image gets two tags: `<version>` (moves on a rebuild) and
  `<version>-<short sha>` (never reused). **Git always pins the second one**, so `imagePullPolicy: IfNotPresent` can't
  keep a stale image and a rollback is "put the earlier tag back". No `latest` is pushed. Labels
  `org.opencontainers.image.source` (links the package to its repository on GitHub), `version`, `revision`, `title`.
  - **Packages are private** (a new GHCR package starts private) and are pushed with the workflow's own `GITHUB_TOKEN`
    (`packages: write`); the `source` label connects each package to its repository. No registry password is stored
    anywhere.
- **The GitOps commit.** After every image of a run is pushed (never before: Git must not name an image the registry
  doesn't have), `.github/scripts/bump-gitops.sh` checks out the GitOps repository, sets
  `global.imageTags.<name>` in `environments/local/images.yaml` with `yq` (one commit per run, for example
  `chore(images): deploy trips 1.5.0-3f2a9c1, media 1.2.0-3f2a9c1 to local`) and pushes. Three repositories may push at
  once: a rejected push rebases and tries again (5 times).
  - **Write access to the GitOps repository only: a deploy key with write access** on that repository (separate from
    Argo CD's read-only one), its private half the Actions secret `GITOPS_DEPLOY_KEY` in the three code repositories.
    A deploy key opens one repository and no other, belongs to no person and doesn't expire. A fine-grained token
    scoped to the one repository would work too, but it belongs to Marko's account and expires.
  - Argo CD's `autoSync` stays `false` for now: a new tag shows as OutOfSync with the diff and goes out when Marko
    presses Sync. Turning `autoSync: true` on makes it continuous deployment.
- **The cluster pulls from GHCR.** The charts' `image.repository` is the GHCR name; the tag comes from
  `global.imageTags.<name>` (helper `carsharing.image` in the library chart, 0.3.0), else `global.imageTag` (`latest`,
  an image imported by hand). `global.imagePullSecrets: [ghcr-pull]` puts the login on every deployable's pod. The
  Secret `ghcr-pull` is made by `scripts/local-secrets.sh --apply` from `GHCR_USERNAME` and `GHCR_PULL_TOKEN` in the
  backend's `.env.local`, the same way as the Stripe and Twilio keys: kubectl only, never Helm, Argo CD or Git. The
  token is a classic GitHub token with only `read:packages` (GHCR doesn't take fine-grained tokens for pulls).
  Argo CD's Applications read `environments/local/images.yaml` after `values.yaml` (`argocd/apps` `imageValues`), and
  so does `scripts/local-cluster.sh`.
- **Commitlint** (`commitlint.config.mjs` in each code repository, `@commitlint/config-conventional`): checked in CI
  on pull requests and pushes. Local merges (`Merge: ...`) are ignored; sentence case and long bodies are allowed. No
  git hook: Marko commits from IntelliJ and follows CONVENTIONS.md, so CI is the check.

## Why

- **release-please over semantic-release:** the Release PR is a checkpoint Marko merges when he wants a release (and
  reads the changelog first), instead of every push to `main` releasing. Manifest mode is made for monorepos: one
  version and changelog per service in one repository.
- **Build in the release run, not on the tag:** tags pushed with `GITHUB_TOKEN` start no workflow (GitHub's rule against
  loops), so a `push: tags` workflow would never run. Building in the same run from release-please's outputs needs no
  personal token.
- **GHCR over Docker Hub or a self-hosted registry:** it is in the same GitHub account, private packages are free for
  this size, the workflow logs in with its own token, and the packages show next to their repositories.
- **Deploy key over a personal token:** least access (one repository, write only there), and nothing to renew.

## Using it

- Commit with Conventional Commits; scope is the component when it helps: `feat(trips): extra km charges`,
  `fix(shared-lib): audit user on system jobs`, `feat: host dashboard` (web app). A change that should not release is
  `chore`, `docs`, `refactor`, `build` or `ci`.
- Push `main` (Marko pushes; threads never push). CI runs; release-please opens or updates "chore: release main".
- Merge the Release PR on GitHub. The run tags the components, pushes the images and commits the tags to the GitOps
  repository. `git pull` afterwards in the code repository (the Release PR changed `CHANGELOG.md` and the versions) and
  in the GitOps repository (CI committed to it) before the next push.
- Argo CD shows the deployables OutOfSync; press Sync (or turn on `autoSync`).
- **First images** (before any release) and **a change no component owns** (the parent `pom.xml`, `.mvn`): run the
  backend's Release workflow by hand ("Run workflow", deployables `all` or names), and each frontend's. It builds the
  current versions from `main` and commits their tags.
- **Roll back:** put an earlier tag back into `environments/local/images.yaml` and push (the registry keeps every tag).

## Files

| Repository | Files |
|---|---|
| backend | `.github/workflows/ci.yml`, `release.yml`, `.github/scripts/plan-images.sh`, `bump-gitops.sh`, `release-please-config.json`, `.release-please-manifest.json`, `version.txt` in each component, `commitlint.config.mjs`, CONVENTIONS.md section 32 |
| web app, staff console | `.github/workflows/ci.yml`, `release.yml`, `.github/scripts/bump-gitops.sh`, `release-please-config.json`, `.release-please-manifest.json`, `commitlint.config.mjs`, `package.json` 1.0.0, CONVENTIONS.md "Commits and releases" |
| GitOps | `environments/local/images.yaml` (CI writes it), `values.yaml` (`imagePullSecrets`), charts' `image.repository`, `carsharing-common` 0.3.0 (`_image.tpl`), `argocd/apps` (`imageValues`), `scripts/local-cluster.sh`, `scripts/local-secrets.sh` (`ghcr-pull`), README |

## Set up once on GitHub (Marko)

1. Each code repository, Settings → Actions → General → Workflow permissions: tick "Allow GitHub Actions to create
   and approve pull requests" (release-please opens the Release PR; the workflows ask for the rest themselves).
2. A deploy key with write access on the GitOps repository, its private half the secret `GITOPS_DEPLOY_KEY` in the
   three code repositories.
3. The web app's Actions variables `NEXT_PUBLIC_GOOGLE_MAPS_API_KEY`, `NEXT_PUBLIC_GOOGLE_MAPS_MAP_ID`,
   `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY` (and optionally `NEXT_PUBLIC_SAME_DAY_BOOKING`, `NEXT_PUBLIC_SAME_DAY_RETURN`,
   `NEXT_PUBLIC_ROADSIDE_PHONE`).
4. A classic token with only `read:packages` in the backend's `.env.local` (`GHCR_USERNAME`, `GHCR_PULL_TOKEN`), then
   `scripts/local-secrets.sh --apply` in the GitOps repository.
5. Push the four repositories, run each Release workflow by hand once (first images), Sync in Argo CD.

## Not built yet

- Production: `environments/prod/` gets its own `images.yaml`; promotion from local to prod would copy tags between
  the two files (a PR in the GitOps repository).
- Image signing (cosign) and scanning (Trivy), SBOMs.
- A preview environment per pull request.
- GitHub Actions minutes: private repositories have a monthly allowance (2,000 minutes on the free plan); a full
  backend build is a few minutes, images only run on releases.
