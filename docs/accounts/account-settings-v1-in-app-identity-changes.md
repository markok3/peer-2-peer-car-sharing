# Account settings v1: name, email and password changed in the app

Status: built (renters and hosts). Keep later iterations as new `-v2-...` files.

## 1. Why

Until now, Settings sent people to Keycloak to change their name or password (application-initiated actions,
`kc_action=UPDATE_PROFILE` / `UPDATE_PASSWORD`), and the email could not be changed at all. That worked, but it left
the app for a page that looks and behaves differently, came back through a full login round-trip, and gave no way to
change the email. Marko asked for the forms to live in the app's own Settings tabs, like every other setting.

Keycloak stays the identity store: it still keeps the credentials, issues the tokens, owns two-step verification
(that one is still Keycloak's own form) and enforces the password policy. What changes is who talks to it: the
browser only talks to our API, and the API changes the login through Keycloak's Admin REST API.

## 2. Keycloak's role

| Concern | Where |
|---|---|
| Credentials, tokens, sessions, password policy, two-step | Keycloak |
| Whether a change is allowed (account open, not the same email, pending change still valid) | the aggregate (`RenterAccount`, `HostAccount`) |
| Talking to Keycloak | `shared.security.ILoginAccounts`, implemented by `shared.infrastructure.security.keycloak.KeycloakLoginAccounts` |
| Checking the current password, counting wrong attempts | `shared.security.ICurrentPasswordCheck` (`CurrentPasswordCheckImpl`) |
| Emails | Notifications, from the modules' events |

- **Admin client.** Each of the `renters` and `hosts` realms has a confidential client `carsharing-api-admin`
  (service account with `realm-management` `manage-users`, `view-users`, `query-users`; no browser flow). Its
  client-credentials token is cached until 30 s before it expires. Secrets come from
  `app.security.keycloak.client-secrets.<realm>` (env `KEYCLOAK_RENTERS_API_ADMIN_SECRET`,
  `KEYCLOAK_HOSTS_API_ADMIN_SECRET`); the dev defaults are only for local Docker.
- **Audience.** Keycloak 26 refuses Admin API calls whose token lacks the admin audience ("Expected audience not
  available in the token", 401). The client therefore gets the realm's `kc-admin-api` client scope as a default scope.
- **Checking a password** is a password grant with the admin client, through a realm flow
  `direct grant - password only` (username + password, no OTP step), bound only to that client
  (`authenticationFlowBindingOverrides.direct_grant`). The session it opens is logged out at once. Users' own login
  is unchanged: the browser flow still asks for the second step.
- **Setup.** The realm files contain all of it, but they are imported only on Keycloak's first start, so
  `scripts/keycloak-admin-clients.sh` applies the same to a running Keycloak (via `kcadm` in its container). It is
  idempotent; run it once per Keycloak database.
- **Password policy** (both realms): `length(10) and maxLength(128) and notUsername and notEmail`. The API turns
  Keycloak's 400 on reset-password into a `newPassword` field error. Existing (demo) users keep their passwords until
  they change them; the policy only applies to new ones.

## 3. Flows

Every endpoint exists for renters (`/api/v1/renters/me/...`) and hosts (`/api/v1/hosts/me/...`); each module has its
own copy of the code (no shared "account" type).

Order in every service: the aggregate checks and records the change in memory first, then Keycloak is changed, then
the aggregate is saved (which publishes its events). If Keycloak fails, the transaction rolls back and nothing was
saved (503 "We couldn't save this change right now"). If saving fails after Keycloak succeeded (very unlikely: a
version conflict), the login has the new value and the account the old one; the next `PUT /me` after login copies
name and email from the token again.

### Name: `PUT /me/name`
`changeName(PersonName)` on the aggregate, then the Keycloak user's first and last name. The frontend renews its
session (NextAuth `unstable_update`) so the header shows the new name without logging in again.

### Email: request, confirm, cancel
1. `POST /me/email-change` `{newEmail, currentPassword}`
   - the current password is checked (section 4);
   - `requestEmailChange(newEmail, token, now)`: refused when it is the current email (`newEmail` field error);
   - refused when another account of the same kind already uses it (`ILoginAccounts.isEmailTaken`);
   - the account keeps a `PendingEmailChange` (new email, SHA-256 hex of the token, expires in 24 h). A new request
     replaces the old one, so an older link stops working;
   - `…EmailChangeRequested` (id, new email, raw token, old email, expiry) makes Notifications send the link to the new
     address (`EMAIL_CHANGE_VERIFY`) and a notice to the old one (`EMAIL_CHANGE_REQUESTED_NOTICE`).
2. `POST /me/email-change/confirmation` `{token}` (the link opens `/account/email-confirmation?token=` or
   `/host/settings/email-confirmation?token=`, logged in on that side)
   - `emailConfirmedBy(token, now)` compares hashes in constant time and checks the expiry;
   - Keycloak: email, username (the email is the username) and `emailVerified = true`; a 409 there (taken in the
     meantime) becomes a `newEmail` field error;
   - `confirmEmailChange()` switches the email and clears the pending change; `…EmailChanged` sends
     `EMAIL_CHANGED_NOTICE` to the old address. A link works once.
3. `POST /me/email-change/cancellation` clears the pending change.

`GET /me` returns `pendingEmail` and `pendingEmailExpiresAt` so Settings can show "waiting for confirmation".

### Password: `PUT /me/password` `{currentPassword, newPassword}`
Current password checked, `passwordChanged()` on the aggregate (records `…PasswordChanged`, account must be open),
Keycloak reset-password (not temporary), then every other Keycloak session of the user is deleted, except the
caller's (the token's `sid`). A failure to sign out other sessions is logged, not thrown: the password is already
changed. Answers 204; Notifications sends `PASSWORD_CHANGED`.

## 4. Current password and brute force

`ICurrentPasswordCheck.confirm(kind, id, email, password)`:
- a wrong password is 422 with `fieldErrors.currentPassword`;
- after 5 wrong passwords within 15 minutes per account (sliding window) the API answers 429 with `Retry-After` and
  does not ask Keycloak at all, for the email change too;
- kept in memory: per instance, lost on restart. Enough for one instance; with several, move it to a shared store
  (or rely on Keycloak's brute-force detection on the admin client's flow).

## 5. Trade-offs

- **The raw token sits in `public.event_publication`** (in the serialized `…EmailChangeRequested`) until the email
  went out and the publication was completed. Whoever can read that table could confirm a pending change during its
  24 hours. Accepted: the same database already holds the hash and everything else of the account, completed
  publications can be purged, and the token cannot be recomputed from the hash. The alternative (Notifications asking
  the account module for a token) would put a secret behind a query port.
- **Two writes, no distributed transaction** (Keycloak, then our table), see section 3. Kept simple on purpose.
- **The service account can manage all users of its realm.** Its secret is a production secret; the scope is limited
  to the realm (renters cannot touch hosts and the other way around), and the client has no browser flow.
- **Emails are not deduplicated**, like every notification: a redelivered publication sends the link again (same token).

## 6. Not built

- Two-step verification in the app (stays Keycloak's own form).
- Changing the email without access to the old address (support case).
- A "this wasn't me" link in the notices; for now they point to Settings.
- Staff accounts (no self-service).
