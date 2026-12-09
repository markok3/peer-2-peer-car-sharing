# Migration step 10: the accounts service (v1, as built)

Plan: `microservices-migration-plan-v1.md`, step 10. Branch `ms/step-10-accounts-service`, merged into `microservices`
and tagged `ms-step-10-accounts-service`.

Renters and Hosts, the most upstream contexts, run in their own service. Every other module already learned about
accounts from their events (contact copies since step 0b), so the step mostly moved the producer. One synchronous
question is left: Hosts asks Balances whether an onboarding host's payout account is ready (D3). The service started on
an empty database: no data was moved (Marko, 2026-12-09).

## What was built

### Out of the platform library

`ILoginAccounts`, `ICurrentPasswordCheck`, `LoginAccountsUnavailableException`, `KeycloakLoginAccounts`,
`KeycloakAdminProperties` and `CurrentPasswordCheckImpl` moved from `shared-lib/platform` into the deployables that use
them (the monolith, for the rollback, and the accounts service), same packages. Only Renters and Hosts change logins.

- The platform's `SecurityConfig` no longer binds `app.security.keycloak.*`; `LoginAccountsConfig` (in the keycloak
  package, next to the adapter) does, so the other services lost the unused `app.security.keycloak.base-url` setting.
- `LoginAccountsUnavailableException` now extends the kernel's `ServiceUnavailableException`, so the platform's
  handler answers 503 with the same friendly text ("We couldn't save this change right now...") and the platform's own
  handler for it is gone. The provider's exception stays the cause (the email-taken check reads its 409); the
  technical detail is `getDetail()` and the exception's `toString()`, for the log.

### Balances answers payout readiness over HTTP (D3)

- In the monolith: `balances.api.controller.InternalPayoutReadinessController`,
  `GET /internal/v1/payout-readiness/{hostId}` → `{hostId, ready}`, from `IPayoutAccountService.isReady` (Balances'
  own payout accounts; a host it never heard of is not ready). Behind the platform's `internalCallsFilterChain` (D13).
- In the service: `hosts.infrastructure.balances` (`PayoutReadinessClient` `@HttpExchange`, `BalancesClientConfig`:
  group `balances`, client-credentials token of `carsharing-accounts`, `HttpPayoutReadiness` bean
  `hostsHttpPayoutReadiness`). Timeouts 500 ms connect, 1 s read; Resilience4j retry (one more try) and circuit
  breaker `balances` (10 calls, at least 5, 50 %, open 30 s). Balances not answering is a
  `ServiceUnavailableException`: activation fails closed with 503 and never assumes a ready account.
- Keycloak: client `carsharing-accounts` in the `services` realm (`scripts/keycloak-services-realm.sh`, realm file).

### The service

- `services/accounts` (artifact `carsharing-accounts`, port 8089, Jib image `carsharing/accounts`), application
  `AccountsServiceApplication`; copies of `renters` and `hosts` and of the login classes above.
- Database `carsharing_accounts` (user `carsharing_accounts`, init script), Flyway V1 platform template, V2 renters
  baseline, V3 hosts baseline (the monolith's, unedited); new migrations continue at V4 there. There was no old
  `accounts` schema to retire: the step 1 baselines start from a fresh database and never had one.
- Owns `renters,hosts`: it sends the account topics, the compacted contact topics and the 1-day email change topics,
  and creates them with the same settings as the monolith did. It reads only `carsharing.media.images` (hosts' photos).
- Configuration copied from the monolith: `app.security.keycloak.*` (the `carsharing-api-admin` clients), `app.hosts.*`
  (phone codes, Twilio), `app.renters.*` (license check, Veriff). Staff actions go to Support over Kafka (D10).
- One replica: the wrong-password throttle (5 tries in 15 minutes) is still in memory (Redis before `replicas: 2`).
- Gateway route `accounts-api` (`ACCOUNTS_URL`, default `http://localhost:8089`): `/api/v1/renters/**`,
  `/api/v1/hosts/**`, `/api/v1/admin/renters/**`, `/api/v1/admin/hosts/**`, `/api/v1/webhooks/license-checks` and
  `/api/v1/dev/fake-license-checks/**` (the fake page exists only with the `fake` provider).
- Monolith: `renters` and `hosts` switched off; its relay reads the account and contact topics
  (`renter-accounts`, `host-accounts`, `renter-contacts`, `host-contacts`) for Booking, Balances and Damage claims.
- Compose: `accounts` (apps file) and `accounts-ms` (side by side, 8099 → 8089, `carsharing_ms_accounts`, mem limit
  900 MB), `BALANCES_URL` pointing at the monolith.
- Support's `agent-contacts` topic is now also declared compacted in the support service (it owns it since step 7, so
  a new cluster gets it right).

## Deviations from the plan

- **The monolith's consumer group was moved to the end of the account topics before the switch-over.** The monolith
  used to publish those events itself; reading them from the start would replay old ones, and an old
  `RenterTerminated` or `HostTerminated` would end trips again. With the side-by-side monolith stopped:
  `kafka-consumer-groups.sh --group carsharing-monolith --reset-offsets --to-latest --topic <topic> --execute` for the
  four topics. **Recipe rule from now on:** when the monolith starts reading a topic it used to publish, set its group
  to the end first. Step 9 got away without it (Listing's old events only refreshed copies).
- **An onboarding host's account page does not depend on Balances.** Every host response shows what is still missing
  before activation, and for an onboarding host that asked Balances. Failing closed there would have broken the first
  login (`PUT /hosts/me`), reading the account and every onboarding step whenever the monolith was down, and rolled back
  a confirmed phone number. `HostAccountServiceImpl.respond` now shows the payout account as not ready when Balances
  does not answer (logged); only `activate` needs the real answer and answers 503. Same code in the monolith's copy
  (in-process it never throws).

## What was verified (Docker Compose, side by side)

Build: `./mvnw -DskipTests package` and all images. Modulith verification: monolith 16 modules, accounts 12 modules,
no violations.

- Seed script through the gateway: renter and host accounts opened by the first `PUT /renters/me` and `PUT /hosts/me`,
  the license verified automatically, the host onboarded with photo, phone, agreement and payout account to ACTIVE
  (Balances asked over HTTP), cars listed and Booking's calendars filled over Kafka.
- Name change: Keycloak's token, Notifications', Damage claims' and Messaging's copies follow.
- Password change with the current password and back; a wrong current password is a 422 field error.
- Email change by link (smtp4dev): the login moves to the new email, Balances' `PayoutHost` follows, and back.
- Phone number with the fixed code: Notifications' copy has it.
- A new renter (throwaway Keycloak user): account, license check, Booking's renter copy; booked a car and opened a case;
  a supervisor terminated the account with the case header: the trip was cancelled by support
  (`ACCOUNT_RESTRICTED`), the case shows `TERMINATED`, Booking's copy is inactive, both sides got emails, the staff
  audit log in Support has the action.
- Host suspended: the catalog's host copy is inactive and starting a listing answers 403; reinstated: active again.
- D3 outage (a new throwaway host, monolith stopped): `PUT /hosts/me`, `GET /hosts/me` and the phone steps answer 200
  with the payout account shown as missing; activation answers 503 "We can't check your payout account right now";
  after five failed calls the breaker opened and activation answered in under a second. After the monolith came back
  the first half-open call met a cold monolith and re-opened the breaker once (as in step 9); 30 s later the
  activation went through to Balances (422: other items still missing) and the breaker closed.
- End state: no open publications in the services, no consumer lag except the monolith's old audit offsets.

## Open

- Redis for the wrong-password throttle before a second replica.
- The finish (removing Renters and Hosts from the monolith) waits, as for the earlier services.
- Real Veriff and Twilio were not tried (secrets only in `.env.local`); the fake providers were.
