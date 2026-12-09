# Migration step 1, as built: monorepo, shared libraries and a fresh Flyway baseline (v1)

Date: 9 December 2026. Branch `ms/step-1-monorepo`, merged into `microservices`, tag `ms-step-1-monorepo`.
Plan: `microservices-migration-plan-v1.md`, step 1. Before it: `migration-step-0b-contact-copies-v1.md`.

The goal of the step: the same application in a build layout that can hold more deployables. Nothing changes at
runtime: the same 16 Modulith modules, the same endpoints, the same 17 Kafka topics.

## What changed and why

**1. One parent, three Maven modules.** The root `pom.xml` is now `carsharing-parent` (packaging `pom`): Spring Boot
4.2.0 as its parent, the Modulith and AWS BOMs, the versions of everything Boot does not manage (MapStruct, springdoc,
Thumbnailator, TwelveMonkeys, webp-imageio, Stripe), and the plugin configuration (annotation processors in the order
Lombok, binding, MapStruct; `spring-boot-maven-plugin`). Its modules:

| Module | Artifact | What |
|---|---|---|
| `shared-lib/kernel` | `carsharing-kernel` | `com.carsharing.shared.domain`: base classes, value objects, domain exceptions, `Guard`. Depends on JPA, Spring Data JPA, Envers, Lombok only. |
| `shared-lib/platform` | `carsharing-platform` | the rest of `com.carsharing.shared`: security, auditing, staff audit log, error handler, mapping and OpenAPI config, the Kafka externalization. |
| `monolith` | `carsharing-monolith` | everything else, the only deployable for now. |

**2. History follows the code.** Every file moved with `git mv` and the move is its own commit, separate from any
content change, so `git log --follow` shows the full history (for example 26 commits for
`monolith/src/main/java/com/carsharing/booking/domain/model/Booking.java`). Package names did not change (plan rule 9):
the shared kernel is split over two jars but is still one package tree, and `package-info.java`
(`@ApplicationModule(type = OPEN)`) went to the platform jar, so Modulith still sees one open `shared` module.

**3. `docker-compose/` became `deploy/compose/`.** The Keycloak theme jar mount went one level up
(`../../../peer-2-peer-car-sharing-frontend/...`); README, CONVENTIONS.md, `scripts/*.sh`, `.gitignore`, the Postgres
init script and the side-by-side file follow the new path. The Compose project names (`car-sharing`,
`car-sharing-ms`) did not change, so the containers that are running now are the same ones `deploy/compose` describes.

**4. Running it.** `./mvnw -pl monolith -am spring-boot:run` builds the two libraries and runs the monolith. The
parent sets `spring-boot.run.skip=true` and the monolith sets it back to false; without that, `-am` would try to run
the libraries too and fail with "Unable to find a suitable main class". `./mvnw -DskipTests package` builds
everything. `.env.local` is imported from both `monolith/` (the working directory of `spring-boot:run` and of the
IntelliJ run configuration) and the repository root (where it was), so nobody has to move their secrets file.
IntelliJ: reimport the Maven project, then set the run configuration's module to `carsharing-monolith` and its working
directory to `monolith/`.

**5. A fresh Flyway baseline (Marko, 2026-12-09: "you can start with a fresh db and remove the migration scripts").**
The 92 migrations V1..V167 are replaced by 15 files:

| File | What |
|---|---|
| `shared/V1__platform_baseline.sql` | `audit` (Envers `revisions`, append-only `staff_actions` and its trigger), `public.event_publication` |
| `renters/V2__renters_baseline.sql` ... `media/V15__media_baseline.sql` | one per module schema, in the dependency order renters, hosts, listing, booking, inspections, payments, balances, favourites, messaging, reviews, support, claims, notifications, media |

Each file is that schema exactly as the old migrations built it, written by `pg_dump --schema-only` from a database
that had run all of them (step 0b's `carsharing_ms`), with pg_dump's settings and comment lines removed and a short
header. One file per schema is what the extraction recipe needs: when a module moves to its service, its baseline
file goes with it as is, next to the service's own `V1__platform`. Support's three starting macros are the only data
kept (an `INSERT` at the end of its baseline). The backfills that read other modules' schemas (V52, V160, V161) are
gone: they had nothing to fill on a fresh database, and they would break the "no service reads another's database"
rule anyway. New migrations start at V16. `out-of-order` stays on, for parallel branches.

## Deviations from the plan, and why

- **Flyway squash:** not in the plan (it said "data migration: none"). Added because Marko chose a fresh database for
  the microservices branch. `main` and its database keep the old migrations untouched.
- **Jib, ShedLock, Resilience4j and Spring Cloud** are not in the parent yet. Each is added to `dependencyManagement`
  or `pluginManagement` in the step that first uses it (Jib and Spring Cloud Gateway in step 2, ShedLock and
  Resilience4j in step 3), so the parent never manages something nothing uses.
- **No `contracts/` or `services/` folders yet:** they appear with their first module (step 4).
- Explanatory `--` comments of the old migrations are not in the baselines (pg_dump does not keep them). They stay in
  Git history; the CONVENTIONS.md sections and the per-feature docs describe the columns.

## How it was verified

- `./mvnw -DskipTests package`: all three modules build.
- Spring Modulith `detectViolations()` (the throwaway runner, classes from all three `target/classes`): 16 modules,
  0 violations, the same dependency list as step 0b.
- The app starts from Maven (`-pl monolith -am spring-boot:run`) on :8091 against a new empty database
  `carsharing_ms_s1`: Flyway applied the 15 baselines and Hibernate's `ddl-auto: validate` accepted them.
- Schema compare: `pg_dump --schema-only` of `carsharing_ms` (old migrations) and `carsharing_ms_s1` (baselines),
  without Flyway's own table: identical except for how PostgreSQL deparses 26 `CHECK (x = ANY (ARRAY[...]))`
  constraints and two partial indexes (the casts are written in another place; same meaning).
- `scripts/seed-demo.sh http://localhost:8091` and the step 0b booking flow passed: a confirmed booking, the support
  case, every contact copy (Notifications, Messaging, Reviews, Claims, Support) followed the host's name change, the
  emails went out (smtp4dev :5090), and the outbox has 0 incomplete publications of 241.
- Kafka (:9192): the same 17 `carsharing.*` topics, all receiving messages again.
- `git log --follow` shows the full history of moved files (`Booking.java`: 26 commits; `Money.java`: 5).

## Rollback

`git revert -m 1 <merge commit>` on `microservices`, or check out tag `ms-step-0b-contact-copies`. A database created
with the baselines is not compatible with the old migrations (Flyway would see unknown versions): create a fresh
database again, as for this step.
