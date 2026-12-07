# Support system v3: the staff console as its own frontend app

Follows `support-system-v2-plan-in-app-messaging.md` (kept as it was). Only the staff side of the frontend changes;
the backend module, its API and the renter and host screens are as v2 describes them.

Marko's question (2026-12-07): "maybe we should have a separate frontend application from start?" Yes: the staff
console is its own Next.js app from the start, `../peer-2-peer-car-sharing-staff` (port 3001), instead of the
`/staff` area v2 section 6 planned inside the renter and host app.

## 1. Why

- **Different users, different risk.** Staff see every account. A separate app keeps staff routes, code and cookies
  out of the public bundle, and the console can later sit behind a VPN or an IP allow-list without touching the
  public site.
- **Matches the target shape.** Support is meant to become its own service (split-readiness, `CONVENTIONS.md` section 2).
  Its console is then already a separate deployable; nothing has to be pulled out of the public app later.
- **Own release pace.** Console changes don't redeploy the public site and the other way around.
- **Cheap to start now.** The same stack and design tokens, so components and conventions copy over as they are.
  Splitting an area out of an app later costs more than starting it apart.

Renter and host support stays in the main app (`/support`, `/host/support`): requesters ask for help where they
already are, signed in with their own login. The backend stays one Spring Modulith app; `support` is a module like
the others.

## 2. What changes compared with v2

| v2 section 6 | v3 |
|---|---|
| `/staff/login` route in the main app | `/login` in the staff app (provider `keycloak-staff`, realm `staff`) |
| `/staff`, `/staff/cases/[caseId]`, `/staff/macros` | `/`, `/cases/[caseId]`, `/macros` in the staff app |
| Third provider in the main app's `auth.ts` | The main app keeps two providers (renters, hosts); the staff app has one |
| — | The staff app's own cookie names (`carsharing-staff.*`) and its own `AUTH_SECRET` |

- **Keycloak:** the staff realm's client `carsharing-web` now redirects to `http://localhost:3001` (callback,
  web origin, post-logout URL) in `docker-compose/keycloak/realms/staff-realm.json`. A Keycloak that imported its
  realms earlier is brought up to date by `scripts/keycloak-staff-app.sh` (idempotent, kcadm in the container).
- **Locally** Keycloak's hostname is still `http://localhost:3000/auth` (served through the main app), so the staff
  login needs the main app running. In production Keycloak has its own domain and both apps point at it.
- **Cookies:** browsers don't separate cookies by port, so two Auth.js apps on localhost with default cookie names
  overwrite each other's session. The staff app names its cookies `carsharing-staff.*`.
- **Links:** the urgent-case alert email links to `STAFF_APP_URL` (`app.notifications.staff-app-url`, default
  `http://localhost:3001`) + `/cases/{id}`.
- **The staff login page** (the shared Keycloak theme in the main app's `keycloak-theme/`) says "Answer support cases
  and help renters and hosts." instead of "Verify licenses and manage accounts." (licenses are checked automatically).

## 3. The staff app

Next.js + TypeScript, shadcn/ui, Tailwind v4, Redux Toolkit, React Hook Form + zod, feature folders: the main app's
rules (`../peer-2-peer-car-sharing-staff/CONVENTIONS.md`). Features:

- `auth`: login, token refresh in the proxy, log out through Keycloak; the first login links the agent
  (`PUT /api/v1/admin/support/agents/me`).
- `cases`: queues with the numbers strip (polling every 15 s), the case view with the thread, reply or internal note,
  "then" (pending, solved, open), status, priority, assignee, the requester panel (account and other cases) and the
  trip; opening a case for a renter or host (polling every 5 s in an open case).
- `macros`: saved replies, inserted from the composer; add, edit, retire.

## 4. Before production (in addition to v2 section 7)

- Its own domain for the console (for example `staff.example.com`), ideally behind a VPN or an IP allow-list;
  register its callback, web origin and post-logout URL on the staff realm's client.
- Its own `AUTH_SECRET`.
- Set `STAFF_APP_URL` on the backend.
- v2 section 7 says migrations V120–V121; v2 needed only `V120__support_cases.sql` (V121–V129 stay reserved).
