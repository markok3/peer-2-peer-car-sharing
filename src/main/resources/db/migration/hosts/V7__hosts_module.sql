-- Host accounts leave the old accounts module for their own module and schema, and gain contractor onboarding.
-- The table moves with its rows; its Envers history (audit.host_accounts_aud) keeps its name.
-- From now on a host's id is the Keycloak user id (sub) of the realm "hosts". Rows created before Keycloak keep
-- their old random ids, so nobody can log in as them; they stay as history (no hard deletes).
CREATE SCHEMA IF NOT EXISTS hosts;

ALTER TABLE accounts.host_accounts SET SCHEMA hosts;

-- Keycloak keeps emails unique per realm and the name/email are copied from it on every login.
ALTER TABLE hosts.host_accounts DROP CONSTRAINT host_accounts_email_key;

-- Contractor onboarding: payout account and accepted agreement (all NULL until the host provides them).
ALTER TABLE hosts.host_accounts
    ADD COLUMN payout_iban           VARCHAR(34),
    ADD COLUMN payout_account_holder VARCHAR(200),
    ADD COLUMN agreement_version     VARCHAR(20),
    ADD COLUMN agreement_accepted_on DATE;

ALTER TABLE audit.host_accounts_aud
    ADD COLUMN payout_iban           VARCHAR(34),
    ADD COLUMN payout_account_holder VARCHAR(200),
    ADD COLUMN agreement_version     VARCHAR(20),
    ADD COLUMN agreement_accepted_on DATE;

-- Statuses are now ONBOARDING | ACTIVE | SUSPENDED (by staff) | CLOSED (by the host); the old DEACTIVATED meant closed.
UPDATE hosts.host_accounts SET status = 'CLOSED' WHERE status = 'DEACTIVATED';
UPDATE audit.host_accounts_aud SET status = 'CLOSED' WHERE status = 'DEACTIVATED';

-- Both tables have left; the empty accounts schema goes (fails, and so stops the migration, if anything is left).
DROP SCHEMA accounts;
